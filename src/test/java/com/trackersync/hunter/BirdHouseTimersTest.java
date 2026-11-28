package com.trackersync.hunter;

import com.trackersync.SyncTimer;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class BirdHouseTimersTest
{
	private static final long SEEN = 1795878000L;

	private final BirdHouseTimers timers = new BirdHouseTimers();
	private final Map<String, String> saved = new HashMap<>();

	private static String key(BirdHouseSpace space)
	{
		return "birdhouse." + space.getVarp();
	}

	private static int seeded(BirdHouse birdHouse)
	{
		return birdHouse.ordinal() * 3 + 3;
	}

	@Test
	public void nothingSavedMeansNoTimers()
	{
		assertTrue(timers.read(saved::get).isEmpty());
	}

	@Test
	public void aSeededHouseIsReadyFiftyMinutesOn()
	{
		saved.put(key(BirdHouseSpace.MEADOW_NORTH), seeded(BirdHouse.YEW) + ":" + SEEN);

		List<SyncTimer> out = timers.read(saved::get);
		assertEquals(1, out.size());
		SyncTimer timer = out.get(0);
		assertEquals("birdhouse", timer.getKind());
		assertEquals("meadow-north", timer.getKey());
		assertEquals("birdhouse", timer.getGroup());
		assertEquals("Mushroom Meadow (North): Yew Bird House", timer.getLabel());
		assertEquals("growing", timer.getState());
		assertEquals(Instant.ofEpochSecond(SEEN + 50 * 60).toString(), timer.getReadyAt());
		assertEquals(Instant.ofEpochSecond(SEEN).toString(), timer.getSeenAt());
	}

	@Test
	public void housesWithoutSeedsAndEmptySpacesHaveNoTime()
	{
		saved.put(key(BirdHouseSpace.VALLEY_NORTH), (seeded(BirdHouse.OAK) - 1) + ":" + SEEN);
		saved.put(key(BirdHouseSpace.VALLEY_SOUTH), "0:" + SEEN);

		List<SyncTimer> out = timers.read(saved::get);
		assertEquals(2, out.size());
		assertEquals("valley-north", out.get(0).getKey());
		assertEquals("unseeded", out.get(0).getState());
		assertNull(out.get(0).getReadyAt());
		assertEquals("valley-south", out.get(1).getKey());
		assertEquals("empty", out.get(1).getState());
		assertEquals("Verdant Valley (Southwest)", out.get(1).getLabel());
	}

	@Test
	public void valuesThatCannotBeReadAreLeftOut()
	{
		saved.put(key(BirdHouseSpace.MEADOW_NORTH), "nonsense");
		saved.put(key(BirdHouseSpace.MEADOW_SOUTH), "999:" + SEEN);
		saved.put(key(BirdHouseSpace.VALLEY_NORTH), "3:0");

		assertTrue(timers.read(saved::get).isEmpty());
	}
}
