package com.trackersync;

import java.util.List;
import javax.annotation.Nullable;
import lombok.Value;

/**
 * The body of one post to the tracker. The field names are the JSON names the tracker expects.
 * A part that is null is left out of the post.
 */
@Value
class SyncPost
{
	int v = 1;
	String account;
	@Nullable
	String rsn;
	@Nullable
	List<String> timerKinds;
	@Nullable
	List<SyncTimer> timers;
	@Nullable
	List<SyncUnlock> unlocks;

	SyncPost(String account, @Nullable String rsn, @Nullable List<String> timerKinds, @Nullable List<SyncTimer> timers,
		@Nullable List<SyncUnlock> unlocks)
	{
		this.account = account;
		this.rsn = rsn;
		this.timerKinds = timerKinds;
		this.timers = timers;
		this.unlocks = unlocks;
	}

	SyncPost(String account, @Nullable String rsn, List<String> timerKinds, List<SyncTimer> timers)
	{
		this(account, rsn, timerKinds, timers, null);
	}

	/**
	 * Changes only when something worth sending changes: who it is for, what a timer says, or an unlock.
	 */
	String fingerprint()
	{
		StringBuilder sb = new StringBuilder(account).append('|').append(timerKinds);
		if (timers != null)
		{
			for (SyncTimer timer : timers)
			{
				sb.append('|').append(timer.fingerprint());
			}
		}
		if (unlocks != null)
		{
			sb.append("|u");
			for (SyncUnlock unlock : unlocks)
			{
				sb.append('|').append(unlock.fingerprint());
			}
		}
		return sb.toString();
	}
}
