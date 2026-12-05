package com.trackersync;

import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup(TrackerSyncConfig.GROUP)
public interface TrackerSyncConfig extends Config
{
	String GROUP = "trackersync";

	@ConfigItem(
		keyName = "linkCode",
		name = "Link code",
		description = "The code from your tracker page: Account, RuneLite link, Link RuneLite. Nothing is sent without it.",
		secret = true,
		position = 1
	)
	default String linkCode()
	{
		return "";
	}

	@ConfigItem(
		keyName = "sendTimers",
		name = "Send timers",
		description = "Send your own farming patch, bird house and farming contract timers to your tracker page."
			+ " They are read from the Time Tracking plugin, which needs to be switched on.",
		warning = "This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers",
		position = 2
	)
	default boolean sendTimers()
	{
		return false;
	}

	@ConfigItem(
		keyName = "sendUnlocks",
		name = "Send emotes and music",
		description = "Send which emotes and music tracks you have unlocked to your tracker page."
			+ " They are read when you open the emote tab and the music tab. The tracker keeps only its owner's.",
		warning = "This feature submits your IP address to a 3rd-party server not controlled or verified by RuneLite developers",
		position = 3
	)
	default boolean sendUnlocks()
	{
		return false;
	}
}
