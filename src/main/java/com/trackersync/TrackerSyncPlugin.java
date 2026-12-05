package com.trackersync;

import com.google.inject.Provides;
import com.trackersync.farming.FarmingTimers;
import com.trackersync.hunter.BirdHouseTimers;
import com.trackersync.unlocks.UnlockReader;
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
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.api.events.ScriptCallbackEvent;
import net.runelite.api.gameval.DBTableID;
import net.runelite.api.gameval.InterfaceID;
import net.runelite.api.widgets.Widget;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.RuneScapeProfileType;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.events.ConfigChanged;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.plugins.timetracking.TimeTrackingConfig;
import net.runelite.client.util.Text;

/**
 * Sends the logged-in player's own timers, and which emotes and music tracks they have unlocked, to their tracker page.
 *
 * It only reads: what RuneLite's Time Tracking plugin has saved, what the player's own emote and music
 * tabs show when they open them, the account hash and the player's own name. It never sends input to the game, adds menu entries, draws anything or
 * looks at other players.
 */
@Slf4j
@PluginDescriptor(
	name = "Tracker Sync",
	description = "Sends your own farming, bird house and farming contract timers, emotes and music unlocks to your tracker page",
	tags = {"farming", "birdhouse", "timers", "emotes", "music", "tracker", "sync"}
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

	@Inject
	private UnlockReader unlockReader;

	private final SyncState syncState = new SyncState();

	private volatile int ticks;

	@Override
	protected void startUp()
	{
		ticks = 0;
		syncState.reset();
		unlockReader.reset();
	}

	@Override
	protected void shutDown()
	{
		syncState.reset();
		unlockReader.reset();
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
	public void onGameStateChanged(GameStateChanged event)
	{
		// What one character has unlocked is never sent for another
		if (event.getGameState() == GameState.LOGIN_SCREEN || event.getGameState() == GameState.HOPPING)
		{
			unlockReader.reset();
		}
	}

	/**
	 * The music tab's own script reports each track as it lists it. Only read here, never changed.
	 */
	@Subscribe
	public void onScriptCallbackEvent(ScriptCallbackEvent event)
	{
		if (!UnlockReader.MUSIC_TRACK_EVENT.equals(event.getEventName()) || !config.sendUnlocks())
		{
			return;
		}

		int[] stack = client.getIntStack();
		int size = client.getIntStackSize();
		if (size < 2)
		{
			return;
		}
		boolean unlocked = stack[size - 1] != 0;
		Object[] name = client.getDBTableField(stack[size - 2], DBTableID.Music.COL_DISPLAYNAME, 0);
		if (name != null && name.length > 0 && name[0] instanceof String)
		{
			unlockReader.music((String) name[0], unlocked);
		}
	}

	@Subscribe
	public void onGameTick(GameTick tick)
	{
		if (config.sendUnlocks())
		{
			readEmoteTab();
		}

		if (++ticks < CHECK_EVERY_TICKS)
		{
			return;
		}
		ticks = 0;

		if (!config.sendTimers() && !config.sendUnlocks())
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

		List<String> kinds = new ArrayList<>();
		List<SyncTimer> timers = new ArrayList<>();
		if (config.sendTimers())
		{
			readTimers(unixNow, kinds, timers);
		}

		List<SyncUnlock> unlocks = config.sendUnlocks() && !unlockReader.isEmpty() ? unlockReader.snapshot() : null;

		if (kinds.isEmpty() && unlocks == null)
		{
			return null;
		}

		return kinds.isEmpty()
			? new SyncPost(Long.toString(accountHash), playerName(), null, null, unlocks)
			: new SyncPost(Long.toString(accountHash), playerName(), kinds, timers, unlocks);
	}

	/**
	 * The emote tab, when it is open: each emote's sprite says which one it is and whether it is locked.
	 */
	private void readEmoteTab()
	{
		Widget contents = client.getWidget(InterfaceID.Emote.CONTENTS);
		if (contents == null || contents.isHidden())
		{
			return;
		}
		Widget[] emotes = contents.getDynamicChildren();
		if (emotes == null)
		{
			return;
		}
		for (Widget emote : emotes)
		{
			if (emote != null)
			{
				unlockReader.emote(emote.getSpriteId(), emote.getName());
			}
		}
	}

	private void readTimers(long unixNow, List<String> kinds, List<SyncTimer> timers)
	{
		SavedState saved = key -> configManager.getRSProfileConfiguration(TimeTrackingConfig.CONFIG_GROUP, key);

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
