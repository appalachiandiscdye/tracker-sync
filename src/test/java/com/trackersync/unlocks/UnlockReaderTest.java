package com.trackersync.unlocks;

import com.trackersync.SyncUnlock;
import java.util.Arrays;
import java.util.List;
import net.runelite.api.gameval.SpriteID;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class UnlockReaderTest
{
	@Test
	public void emotesAreNamedAndLockedBySprite()
	{
		UnlockReader reader = new UnlockReader();
		reader.emote(SpriteID.Emotes.GOBLIN_BOW, "whatever the widget says");
		reader.emote(SpriteID.EmotesLocked.SKILLCAPE, null);
		reader.emote(SpriteID.Emotes.CRAB_DANCE, null);

		assertEquals(Arrays.asList(
			new SyncUnlock("emote", "Crab dance", true),
			new SyncUnlock("emote", "Goblin Bow", true),
			new SyncUnlock("emote", "Skill Cape", false)), reader.snapshot());
	}

	@Test
	public void anEmoteWithoutAKnownSpriteUsesTheWidgetName()
	{
		UnlockReader reader = new UnlockReader();
		reader.emote(SpriteID.Emotes.YES + 100_000, "<col=ff981f>Flex</col>");
		reader.emote(SpriteID.EmotesLocked._39, "<col=ff981f>Party</col>");
		reader.emote(-1, "Nothing");
		reader.emote(SpriteID.Emotes.YES + 100_001, "");

		assertEquals(Arrays.asList(
			new SyncUnlock("emote", "Flex", true),
			new SyncUnlock("emote", "Party", false)), reader.snapshot());
	}

	@Test
	public void musicKeepsTheLatestStateAndComesAfterEmotes()
	{
		UnlockReader reader = new UnlockReader();
		reader.music("Arrival", false);
		reader.music("Arrival", true);
		reader.music("Adventure", false);
		reader.emote(SpriteID.Emotes.LEAN, null);

		List<SyncUnlock> all = reader.snapshot();
		assertEquals(3, all.size());
		assertEquals(new SyncUnlock("emote", "Lean", true), all.get(0));
		assertEquals(new SyncUnlock("music", "Adventure", false), all.get(1));
		assertEquals(new SyncUnlock("music", "Arrival", true), all.get(2));
	}

	@Test
	public void resetForgetsEverything()
	{
		UnlockReader reader = new UnlockReader();
		reader.music("Arrival", true);
		reader.reset();
		assertTrue(reader.isEmpty());
	}

	@Test
	public void namesAreCleaned()
	{
		assertEquals("Sea Shanty 2", UnlockReader.clean("<col=00ff00>Sea Shanty 2</col> "));
		assertNull(UnlockReader.clean(null));
		assertNull(UnlockReader.clean("   "));
		assertNull(UnlockReader.clean("bad\u0007name"));
	}
}
