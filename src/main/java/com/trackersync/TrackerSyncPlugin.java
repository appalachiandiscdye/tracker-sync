package com.trackersync;

import com.google.inject.Provides;
import com.trackersync.farming.FarmingTimers;
import com.trackersync.hunter.BirdHouseTimers;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import javax.inject.Inject;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.Player;
import net.runelite.api.events.GameTick;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.RuneScapeProfileType;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.timetracking.TimeTrackingConfig;
import net.runelite.client.util.Text;

/**
 * Sends the logged-in player's own timers to their tracker page.
 *
 * It only reads: what RuneLite's Time Tracking plugin has saved, the account hash and the
 * player's own name. It never sends input to the game, adds menu entries, draws anything or
 * looks at other players.
 */
@Slf4j
@PluginDescriptor(
	name = "Tracker Sync",
	description = "Sends your own farming, bird house and farming contract timers to your tracker page",
	tags = {"farming", "birdhouse", "timers", "tracker", "sync"}
)
public class TrackerSyncPlugin extends Plugin
{
	// 25 game ticks is 15 seconds
	private static final int CHECK_EVERY_TICKS = 25;

	private static final Pattern LINK_CODE = Pattern.compile("ts_[0-9a-f]{64}");
	private static final Pattern RSN = Pattern.compile("[A-Za-z0-9 _-]{1,12}");

	@Inject
	private Client client;

	@Inject
	private ConfigManager configManager;

	@Inject
	private TrackerSyncConfig config;

	@Inject
	private FarmingTimers farmingTimers;

	@Inject
	private BirdHouseTimers birdHouseTimers;

	@Inject
	private SyncClient syncClient;

	private final SyncState syncState = new SyncState();

	private volatile int ticks;

	@Override
	protected void startUp()
	{
		ticks = 0;
		syncState.reset();
	}

	@Override
	protected void shutDown()
	{
		syncState.reset();
	}

	@Provides
	TrackerSyncConfig provideConfig(ConfigManager configManager)
	{
		return configManager.getConfig(TrackerSyncConfig.class);
	}

	@Subscribe
	public void onConfigChanged(ConfigChanged event)
	{
		if (TrackerSyncConfig.GROUP.equals(event.getGroup()))
		{
			// A new code or switch starts from a clean slate, and sends on the next check
			syncState.reset();
			ticks = CHECK_EVERY_TICKS;
		}
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		if (++ticks < CHECK_EVERY_TICKS)
		{
			return;
		}
		ticks = 0;

		if (!config.sendTimers())
		{
			return;
		}

		String code = config.linkCode().trim();
		if (!LINK_CODE.matcher(code).matches())
		{
			return;
		}

		SyncPost post = buildPost(Instant.now().getEpochSecond());
		if (post == null)
		{
			return;
		}

		if (syncState.shouldSend(code, post.getAccount(), post.fingerprint(), System.currentTimeMillis()))
		{
			syncClient.send(code, post, syncState);
		}
	}

	/**
	 * Everything to send for the logged-in character, or null when there is nothing to send.
	 */
	@Nullable
	private SyncPost buildPost(long unixNow)
	{
		if (client.getGameState() != GameState.LOGGED_IN)
		{
			return null;
		}

		long accountHash = client.getAccountHash();
		// Seasonal, deadman and beta worlds keep their own farming state, which is not the tracker's
		if (accountHash == -1 || RuneScapeProfileType.getCurrent(client) != RuneScapeProfileType.STANDARD
			|| configManager.getRSProfileKey() == null)
		{
			return null;
		}

		SavedState saved = key -> configManager.getRSProfileConfiguration(TimeTrackingConfig.CONFIG_GROUP, key);

		List<String> kinds = new ArrayList<>();
		List<SyncTimer> timers = new ArrayList<>();

		// A kind with nothing saved is left out, so an empty RuneLite profile never clears the tracker
		List<SyncTimer> patches = farmingTimers.patches(saved, unixNow);
		if (!patches.isEmpty())
		{
			kinds.add(FarmingTimers.KIND);
			timers.addAll(patches);

			// No saved contract means there is none, once the patches are known
			kinds.add(FarmingTimers.CONTRACT_KIND);
			SyncTimer contract = farmingTimers.contract(saved, unixNow);
			if (contract != null)
			{
				timers.add(contract);
			}
		}

		List<SyncTimer> birdHouses = birdHouseTimers.read(saved);
		if (!birdHouses.isEmpty())
		{
			kinds.add(BirdHouseTimers.KIND);
			timers.addAll(birdHouses);
		}

		if (kinds.isEmpty())
		{
			return null;
		}

		return new SyncPost(Long.toString(accountHash), playerName(), kinds, timers);
	}

	/**
	 * The player's own name, used by the tracker as a label only.
	 */
	@Nullable
	private String playerName()
	{
		Player player = client.getLocalPlayer();
		if (player == null || player.getName() == null)
		{
			return null;
		}

		String name = Text.sanitize(player.getName());
		return RSN.matcher(name).matches() ? name : null;
	}
}
