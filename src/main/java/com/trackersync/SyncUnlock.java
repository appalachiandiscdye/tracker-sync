package com.trackersync;

import lombok.Value;

/**
 * One emote or music track as the game's own tab shows it. The field names are the JSON names the tracker expects.
 */
@Value
public class SyncUnlock
{
	public static final String EMOTE = "emote";
	public static final String MUSIC = "music";

	String kind;
	String name;
	boolean unlocked;

	String fingerprint()
	{
		return kind + '/' + name + '/' + (unlocked ? 1 : 0);
	}
}
