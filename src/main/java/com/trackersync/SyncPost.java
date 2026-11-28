package com.trackersync;

import java.util.List;
import javax.annotation.Nullable;
import lombok.Value;

/**
 * The body of one post to the tracker. The field names are the JSON names the tracker expects.
 */
@Value
class SyncPost
{
	int v = 1;
	String account;
	@Nullable
	String rsn;
	List<String> timerKinds;
	List<SyncTimer> timers;

	/**
	 * Changes only when something worth sending changes: who it is for, or what a timer says.
	 */
	String fingerprint()
	{
		StringBuilder sb = new StringBuilder(account).append('|').append(timerKinds);
		for (SyncTimer timer : timers)
		{
			sb.append('|').append(timer.fingerprint());
		}
		return sb.toString();
	}
}
