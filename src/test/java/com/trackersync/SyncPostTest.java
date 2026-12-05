package com.trackersync;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.Collections;
import okhttp3.OkHttpClient;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class SyncPostTest
{
	private static final long SEEN = 1795878000L;

	private final Gson gson = new Gson();
	private final SyncClient client = new SyncClient(new OkHttpClient(), gson);

	private static SyncTimer herb(long readyAt, long seenAt)
	{
		return SyncTimer.of("farming", "12083.4774", "herb", "Falador: Ranarr", "growing", readyAt, seenAt);
	}

	@Test
	public void thePostIsTheJsonTheTrackerExpects()
	{
		SyncTimer empty = SyncTimer.of("birdhouse", "meadow-north", "birdhouse", "Mushroom Meadow (North)", "empty", 0, SEEN);
		SyncPost post = new SyncPost("1234567890123", "Brick Frogg", Arrays.asList("farming", "birdhouse"),
			Arrays.asList(herb(SEEN + 4800, SEEN), empty));

		JsonObject json = gson.fromJson(client.toJson(post), JsonObject.class);
		assertEquals(1, json.get("v").getAsInt());
		assertEquals("1234567890123", json.get("account").getAsString());
		assertEquals("Brick Frogg", json.get("rsn").getAsString());
		assertEquals(2, json.getAsJsonArray("timerKinds").size());
		assertEquals("farming", json.getAsJsonArray("timerKinds").get(0).getAsString());

		JsonArray timers = json.getAsJsonArray("timers");
		assertEquals(2, timers.size());
		JsonObject first = timers.get(0).getAsJsonObject();
		assertEquals(7, first.entrySet().size());
		assertEquals("farming", first.get("kind").getAsString());
		assertEquals("12083.4774", first.get("key").getAsString());
		assertEquals("herb", first.get("group").getAsString());
		assertEquals("Falador: Ranarr", first.get("label").getAsString());
		assertEquals("growing", first.get("state").getAsString());
		assertEquals("2026-11-28T16:20:00Z", first.get("readyAt").getAsString());
		assertEquals("2026-11-28T15:00:00Z", first.get("seenAt").getAsString());

		// Nothing growing: no ready time at all
		assertFalse(timers.get(1).getAsJsonObject().has("readyAt"));
	}

	@Test
	public void aNameThatIsNotKnownIsLeftOut()
	{
		SyncPost post = new SyncPost("1", null, Collections.singletonList("farming"), Collections.singletonList(herb(0, SEEN)));
		assertFalse(gson.fromJson(client.toJson(post), JsonObject.class).has("rsn"));
	}

	@Test
	public void theFingerprintIgnoresWhenItWasSeen()
	{
		SyncPost a = new SyncPost("1", "A", Collections.singletonList("farming"), Collections.singletonList(herb(SEEN + 4800, SEEN)));
		SyncPost later = new SyncPost("1", "A", Collections.singletonList("farming"), Collections.singletonList(herb(SEEN + 4800, SEEN + 300)));
		SyncPost changed = new SyncPost("1", "A", Collections.singletonList("farming"), Collections.singletonList(herb(SEEN + 6000, SEEN)));
		SyncPost other = new SyncPost("2", "A", Collections.singletonList("farming"), Collections.singletonList(herb(SEEN + 4800, SEEN)));

		assertEquals(a.fingerprint(), later.fingerprint());
		assertNotEquals(a.fingerprint(), changed.fingerprint());
		assertNotEquals(a.fingerprint(), other.fingerprint());
	}

	@Test
	public void aLongLabelIsCutToWhatTheTrackerTakes()
	{
		StringBuilder label = new StringBuilder();
		for (int i = 0; i < 100; i++)
		{
			label.append('x');
		}
		assertTrue(SyncTimer.of("farming", "k", "herb", label.toString(), "empty", 0, SEEN).getLabel().length() == 80);
	}

	@Test
	public void unlocksGoInThePostAndChangeTheFingerprint()
	{
		SyncPost onlyUnlocks = new SyncPost("1", "A", null, null,
			Arrays.asList(new SyncUnlock("emote", "Flex", true), new SyncUnlock("music", "Arrival", false)));
		JsonObject json = gson.fromJson(client.toJson(onlyUnlocks), JsonObject.class);
		assertFalse(json.has("timers"));
		assertFalse(json.has("timerKinds"));
		JsonArray unlocks = json.getAsJsonArray("unlocks");
		assertEquals(2, unlocks.size());
		JsonObject first = unlocks.get(0).getAsJsonObject();
		assertEquals(3, first.entrySet().size());
		assertEquals("emote", first.get("kind").getAsString());
		assertEquals("Flex", first.get("name").getAsString());
		assertTrue(first.get("unlocked").getAsBoolean());

		SyncPost changed = new SyncPost("1", "A", null, null,
			Arrays.asList(new SyncUnlock("emote", "Flex", true), new SyncUnlock("music", "Arrival", true)));
		assertNotEquals(onlyUnlocks.fingerprint(), changed.fingerprint());

		// A timers-only post has no unlocks field at all
		SyncPost timersOnly = new SyncPost("1", "A", Collections.singletonList("farming"), Collections.singletonList(herb(0, SEEN)));
		assertFalse(gson.fromJson(client.toJson(timersOnly), JsonObject.class).has("unlocks"));
	}

	@Test
	public void itOnlyEverSendsToTheTracker()
	{
		assertTrue(SyncClient.ENDPOINT.isHttps());
		assertEquals("rcdrfsucyrzeslsqzmga.supabase.co", SyncClient.ENDPOINT.host());
		assertEquals("/functions/v1/osrs-plugin", SyncClient.ENDPOINT.encodedPath());
	}
}
