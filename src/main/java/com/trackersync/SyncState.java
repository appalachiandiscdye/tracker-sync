package com.trackersync;

/**
 * Decides when a post may go out, so the tracker is never sent more than it needs.
 *
 * A post goes out when something changed, at most once a minute, and otherwise once every
 * fifteen minutes as a check-in. A refused link code stops everything until the code changes.
 */
class SyncState
{
	static final long MIN_GAP_MS = 60_000L;
	static final long CHECK_IN_MS = 15 * 60_000L;
	static final long MAX_BACKOFF_MS = 30 * 60_000L;

	private String sentFingerprint;
	private long lastSentMs;
	private boolean hasSent;
	private long retryAtMs;
	private int failures;
	private boolean inFlight;
	// A link code the tracker refused outright
	private String refusedCode;
	// A link code that belongs to another character, with the character it refused
	private String wrongAccountCode;
	private String wrongAccount;

	synchronized boolean shouldSend(String code, String account, String fingerprint, long nowMs)
	{
		if (inFlight || nowMs < retryAtMs)
		{
			return false;
		}

		if (code.equals(refusedCode) || (code.equals(wrongAccountCode) && account.equals(wrongAccount)))
		{
			return false;
		}

		if (!hasSent)
		{
			return true;
		}

		long since = nowMs - lastSentMs;
		if (since < MIN_GAP_MS)
		{
			return false;
		}

		return !fingerprint.equals(sentFingerprint) || since >= CHECK_IN_MS;
	}

	synchronized void started()
	{
		inFlight = true;
	}

	synchronized void succeeded(String fingerprint, long nowMs)
	{
		inFlight = false;
		hasSent = true;
		sentFingerprint = fingerprint;
		lastSentMs = nowMs;
		failures = 0;
		retryAtMs = 0;
	}

	/**
	 * The tracker does not know this code, or it was unlinked.
	 */
	synchronized void refused(String code)
	{
		inFlight = false;
		refusedCode = code;
	}

	/**
	 * The code is linked to a different character than the one logged in.
	 */
	synchronized void wrongAccount(String code, String account)
	{
		inFlight = false;
		wrongAccountCode = code;
		wrongAccount = account;
	}

	/**
	 * The tracker asked for a pause.
	 */
	synchronized void tooSoon(long nowMs)
	{
		inFlight = false;
		retryAtMs = nowMs + MIN_GAP_MS;
	}

	/**
	 * Anything else: no connection, or an answer that was not expected. Waits longer each time.
	 */
	synchronized void failed(long nowMs)
	{
		inFlight = false;
		long wait = MIN_GAP_MS << Math.min(failures, 5);
		failures++;
		retryAtMs = nowMs + Math.min(wait, MAX_BACKOFF_MS);
	}

	synchronized void reset()
	{
		sentFingerprint = null;
		hasSent = false;
		lastSentMs = 0;
		retryAtMs = 0;
		failures = 0;
		refusedCode = null;
		wrongAccountCode = null;
		wrongAccount = null;
	}
}
