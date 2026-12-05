package com.trackersync.unlocks;

import com.trackersync.SyncUnlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import javax.annotation.Nullable;
import javax.inject.Singleton;
import net.runelite.client.util.Text;

/**
 * Keeps the emotes and music tracks the game has shown this session, from the player's own emote and
 * music tabs. It only ever reads what those tabs already show; nothing here changes them.
 */
@Singleton
public class UnlockReader
{
	/**
	 * The callback RuneLite's copy of the music tab script fires once per track, with the track's
	 * database row and whether it is unlocked on top of the int stack.
	 */
	public static final String MUSIC_TRACK_EVENT = "musicTrackFilter";

	private static final int MAX_NAME = 80;

	private final Map<String, Boolean> emotes = new TreeMap<>();
	private final Map<String, Boolean> music = new TreeMap<>();

	public synchronized void music(@Nullable String rawName, boolean unlocked)
	{
		String name = clean(rawName);
		if (name != null)
		{
			music.put(name, unlocked);
		}
	}

	/**
	 * One emote from the emote tab: its sprite says which emote it is and whether it is locked.
	 * The widget's own name is used for emotes whose sprite isn't known by name.
	 */
	public synchronized void emote(int spriteId, @Nullable String widgetName)
	{
		String name = EmoteSprites.NAMES.get(spriteId);
		if (name == null)
		{
			name = clean(widgetName);
		}
		if (name != null && spriteId > 0)
		{
			emotes.put(name, !EmoteSprites.LOCKED.contains(spriteId));
		}
	}

	public synchronized boolean isEmpty()
	{
		return emotes.isEmpty() && music.isEmpty();
	}

	/**
	 * Everything seen so far, emotes first, each list in name order.
	 */
	public synchronized List<SyncUnlock> snapshot()
	{
		List<SyncUnlock> out = new ArrayList<>(emotes.size() + music.size());
		emotes.forEach((n, u) -> out.add(new SyncUnlock(SyncUnlock.EMOTE, n, u)));
		music.forEach((n, u) -> out.add(new SyncUnlock(SyncUnlock.MUSIC, n, u)));
		return out;
	}

	public synchronized void reset()
	{
		emotes.clear();
		music.clear();
	}

	@Nullable
	static String clean(@Nullable String raw)
	{
		if (raw == null)
		{
			return null;
		}
		String name = Text.removeTags(raw).replace(' ', ' ').trim();
		if (name.isEmpty() || name.length() > MAX_NAME)
		{
			return null;
		}
		for (int i = 0; i < name.length(); i++)
		{
			if (Character.isISOControl(name.charAt(i)))
			{
				return null;
			}
		}
		return name;
	}
}
