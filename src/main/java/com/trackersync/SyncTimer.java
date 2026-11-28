package com.trackersync;

import java.time.Instant;
import javax.annotation.Nullable;
import lombok.Value;

/**
 * One timer as the tracker receives it. The field names are the JSON names the tracker expects.
 */
@Value
public class SyncTimer
{
	private static final int MAX_LABEL = 80;

	String kind;
	String key;
	String group;
	String label;
	String state;
	@Nullable
	String readyAt;
	String seenAt;

	/**
	 * @param readyAtUnix when it will be ready, in unix seconds, or 0 when nothing is growing or it is not known
	 * @param seenAtUnix when the game last showed this state, in unix seconds
	 */
	public static SyncTimer of(String kind, String key, String group, String label, String state, long readyAtUnix, long seenAtUnix)
	{
		return new SyncTimer(
			kind,
			key,
			group,
			label.length() > MAX_LABEL ? label.substring(0, MAX_LABEL) : label,
			state,
			readyAtUnix > 0 ? Instant.ofEpochSecond(readyAtUnix).toString() : null,
			Instant.ofEpochSecond(seenAtUnix).toString());
	}

	/**
	 * Everything except when it was seen. Two timers with the same fingerprint say the same thing.
	 */
	String fingerprint()
	{
		return kind + '/' + key + '/' + group + '/' + label + '/' + state + '/' + readyAt;
	}
}
