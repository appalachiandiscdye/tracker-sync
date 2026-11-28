package com.trackersync.farming;

import com.trackersync.SyncTimer;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import net.runelite.client.plugins.timetracking.Tab;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class FarmingTimersTest
{
	// The tracker's own checks, from its docs/PLUGIN-API.md
	private static final Pattern KEY = Pattern.compile("[a-z0-9._-]{1,64}");
	private static final Pattern GROUP = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

	// 28 November 2026, 15:00:00 UTC, which is on a 20 minute boundary
	private static final long SEEN = 1795878000L;
	private static final long NOW = SEEN + 90;

	private final FarmingWorld world = new FarmingWorld();
	private final FarmingTimers timers = new FarmingTimers(world);
	private final Map<String, String> saved = new HashMap<>();

	private FarmingPatch patch(Tab tab, PatchImplementation implementation)
	{
		for (FarmingPatch patch : world.getTabs().get(tab))
		{
			if (patch.getImplementation() == implementation)
			{
				return patch;
			}
		}
		throw new AssertionError("no " + implementation + " patch");
	}

	private FarmingPatch guildPatch(PatchImplementation implementation)
	{
		for (FarmingPatch patch : world.getFarmingGuildRegion().getPatches())
		{
			if (patch.getImplementation() == implementation)
			{
				return patch;
			}
		}
		throw new AssertionError("no " + implementation + " patch in the guild");
	}

	private static int value(PatchImplementation implementation, Produce produce, CropState cropState, int stage)
	{
		for (int value = 0; value < 256; value++)
		{
			PatchState state = implementation.forVarbitValue(value);
			if (state != null && state.getProduce() == produce && state.getCropState() == cropState && state.getStage() == stage)
			{
				return value;
			}
		}
		throw new AssertionError("no value for " + produce + " " + cropState + " " + stage);
	}

	private void see(FarmingPatch patch, Produce produce, CropState cropState, int stage, long when)
	{
		saved.put(patch.configKey(), value(patch.getImplementation(), produce, cropState, stage) + ":" + when);
	}

	private SyncTimer only()
	{
		List<SyncTimer> out = timers.patches(saved::get, NOW);
		assertEquals(1, out.size());
		return out.get(0);
	}

	@Test
	public void nothingSavedMeansNoTimers()
	{
		assertTrue(timers.patches(saved::get, NOW).isEmpty());
		assertNull(timers.contract(saved::get, NOW));
	}

	@Test
	public void aGrowingHerbIsDoneFourTicksOn()
	{
		FarmingPatch herb = patch(Tab.HERB, PatchImplementation.HERB);
		see(herb, Produce.RANARR, CropState.GROWING, 0, SEEN + 30);

		SyncTimer timer = only();
		assertEquals("farming", timer.getKind());
		assertEquals(herb.configKey(), timer.getKey());
		assertEquals("herb", timer.getGroup());
		assertEquals("growing", timer.getState());
		assertTrue(timer.getLabel(), timer.getLabel().endsWith(": Ranarr"));
		// Ranarr: 5 stages, 20 minutes each, counted from the tick before it was seen
		assertEquals(Instant.ofEpochSecond(SEEN + 4 * 20 * 60).toString(), timer.getReadyAt());
		assertEquals(Instant.ofEpochSecond(SEEN + 30).toString(), timer.getSeenAt());
	}

	@Test
	public void theSavedTickOffsetMovesTheDoneTime()
	{
		FarmingPatch herb = patch(Tab.HERB, PatchImplementation.HERB);
		see(herb, Produce.RANARR, CropState.GROWING, 2, SEEN + 30);
		saved.put("farmTickOffsetPrecision", "20");
		saved.put("farmTickOffset", "7");

		// Ticks now fall 7 minutes before each 20 minute boundary, and two stages are left
		assertEquals(Instant.ofEpochSecond(SEEN - 7 * 60 + 2 * 20 * 60).toString(), only().getReadyAt());
	}

	@Test
	public void statesAreNamedForTheTracker()
	{
		FarmingPatch herb = patch(Tab.HERB, PatchImplementation.HERB);

		see(herb, Produce.RANARR, CropState.HARVESTABLE, 0, SEEN);
		assertEquals("ready", only().getState());
		assertNull(only().getReadyAt());

		see(herb, Produce.RANARR, CropState.DISEASED, 1, SEEN);
		assertEquals("diseased", only().getState());
		assertNull(only().getReadyAt());

		see(herb, Produce.ANYHERB, CropState.DEAD, 1, SEEN);
		assertEquals("dead", only().getState());

		see(herb, Produce.WEEDS, CropState.GROWING, 0, SEEN);
		assertEquals("empty", only().getState());
		assertNull(only().getReadyAt());
		assertFalse(only().getLabel().contains(":"));
	}

	@Test
	public void valuesThatCannotBeReadAreLeftOut()
	{
		FarmingPatch herb = patch(Tab.HERB, PatchImplementation.HERB);

		saved.put(herb.configKey(), "nonsense");
		assertTrue(timers.patches(saved::get, NOW).isEmpty());

		saved.put(herb.configKey(), "32:0");
		assertTrue(timers.patches(saved::get, NOW).isEmpty());

		saved.put(herb.configKey(), "32:later");
		assertTrue(timers.patches(saved::get, NOW).isEmpty());
	}

	@Test
	public void everyPatchMakesATimerTheTrackerAccepts()
	{
		int patches = 0;
		for (Set<FarmingPatch> tab : world.getTabs().values())
		{
			for (FarmingPatch patch : tab)
			{
				for (int value = 0; value < 256; value++)
				{
					if (patch.getImplementation().forVarbitValue(value) != null)
					{
						saved.put(patch.configKey(), value + ":" + SEEN);
						break;
					}
				}
				patches++;
			}
		}

		List<SyncTimer> out = timers.patches(saved::get, NOW);
		assertEquals(patches, out.size());
		assertTrue("the tracker takes at most 400 timers", out.size() < 350);
		for (SyncTimer timer : out)
		{
			assertTrue(timer.getKey(), KEY.matcher(timer.getKey()).matches());
			assertTrue(timer.getGroup(), GROUP.matcher(timer.getGroup()).matches());
			assertFalse(timer.getLabel().trim().isEmpty());
			assertTrue(timer.getLabel().length() <= 80);
			assertTrue(timer.getState().length() <= 24);
		}
		assertEquals(out.size(), out.stream().map(SyncTimer::getKey).distinct().count());
	}

	@Test
	public void groupsUseTheTrackersNames()
	{
		assertEquals("herb", FarmingTimers.group(PatchImplementation.HERB));
		assertEquals("tree", FarmingTimers.group(PatchImplementation.TREE));
		assertEquals("fruit-tree", FarmingTimers.group(PatchImplementation.FRUIT_TREE));
		assertEquals("compost", FarmingTimers.group(PatchImplementation.COMPOST));
		assertEquals("compost", FarmingTimers.group(PatchImplementation.BIG_COMPOST));
	}

	@Test
	public void theContractFollowsItsGuildPatch()
	{
		FarmingPatch herb = guildPatch(PatchImplementation.HERB);
		saved.put("contract", Integer.toString(Produce.RANARR.getItemID()));

		// The guild patch has never been seen
		SyncTimer contract = timers.contract(saved::get, NOW);
		assertNotNull(contract);
		assertEquals("contract", contract.getKind());
		assertEquals("contract", contract.getKey());
		assertEquals("contract", contract.getGroup());
		assertEquals("Farming contract: Ranarr", contract.getLabel());
		assertEquals("unknown", contract.getState());

		see(herb, Produce.WEEDS, CropState.GROWING, 0, SEEN);
		assertEquals("empty", timers.contract(saved::get, NOW).getState());

		see(herb, Produce.GUAM, CropState.GROWING, 0, SEEN);
		assertEquals("occupied", timers.contract(saved::get, NOW).getState());

		see(herb, Produce.RANARR, CropState.GROWING, 0, SEEN);
		contract = timers.contract(saved::get, NOW);
		assertEquals("growing", contract.getState());
		assertEquals(Instant.ofEpochSecond(SEEN + 4 * 20 * 60).toString(), contract.getReadyAt());
		assertEquals(Instant.ofEpochSecond(SEEN).toString(), contract.getSeenAt());

		see(herb, Produce.RANARR, CropState.DISEASED, 1, SEEN);
		assertEquals("diseased", timers.contract(saved::get, NOW).getState());

		see(herb, Produce.RANARR, CropState.HARVESTABLE, 0, SEEN);
		contract = timers.contract(saved::get, NOW);
		assertEquals("ready", contract.getState());
		assertNull(contract.getReadyAt());
	}

	@Test
	public void aGrownContractCropIsReady()
	{
		FarmingPatch herb = guildPatch(PatchImplementation.HERB);
		saved.put("contract", Integer.toString(Produce.RANARR.getItemID()));
		see(herb, Produce.RANARR, CropState.GROWING, 0, SEEN);

		assertEquals("ready", timers.contract(saved::get, SEEN + 4 * 20 * 60 + 1).getState());
	}

	@Test
	public void aContractThatCannotBeReadIsLeftOut()
	{
		saved.put("contract", "ranarr");
		assertNull(timers.contract(saved::get, NOW));

		saved.put("contract", "-5");
		assertNull(timers.contract(saved::get, NOW));
	}
}
