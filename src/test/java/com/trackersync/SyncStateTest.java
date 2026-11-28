package com.trackersync;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class SyncStateTest
{
	private static final String CODE = "ts_a";
	private static final String ACCOUNT = "1";
	private static final long T0 = 1_000_000_000L;
	private static final long SECOND = 1_000L;
	private static final long MINUTE = 60 * SECOND;

	private final SyncState state = new SyncState();

	private boolean should(String fingerprint, long now)
	{
		return state.shouldSend(CODE, ACCOUNT, fingerprint, now);
	}

	private void send(String fingerprint, long now)
	{
		assertTrue(should(fingerprint, now));
		state.started();
		state.succeeded(fingerprint, now);
	}

	@Test
	public void theFirstPostGoesOutAtOnce()
	{
		assertTrue(should("a", T0));
	}

	@Test
	public void onlyOnePostIsOutAtATime()
	{
		state.started();
		assertFalse(should("a", T0));
	}

	@Test
	public void nothingIsSentWhileNothingChanges()
	{
		send("a", T0);
		assertFalse(should("a", T0 + 5 * MINUTE));
		assertFalse(should("a", T0 + 15 * MINUTE - 1));
	}

	@Test
	public void aChangeGoesOutAfterAMinute()
	{
		send("a", T0);
		assertFalse(should("b", T0 + 59 * SECOND));
		assertTrue(should("b", T0 + MINUTE));
	}

	@Test
	public void itChecksInEveryFifteenMinutes()
	{
		send("a", T0);
		assertTrue(should("a", T0 + 15 * MINUTE));
	}

	@Test
	public void aRefusedCodeStopsUntilTheCodeChanges()
	{
		state.started();
		state.refused(CODE);
		assertFalse(should("a", T0 + 60 * MINUTE));
		assertTrue(state.shouldSend("ts_b", ACCOUNT, "a", T0));
	}

	@Test
	public void aCodeForAnotherCharacterStopsOnlyThatCharacter()
	{
		state.started();
		state.wrongAccount(CODE, ACCOUNT);
		assertFalse(should("a", T0 + 60 * MINUTE));
		assertTrue(state.shouldSend(CODE, "2", "a", T0));
	}

	@Test
	public void failuresWaitLongerEachTimeUpToHalfAnHour()
	{
		long now = T0;
		long[] waits = {1, 2, 4, 8, 16, 30, 30};
		for (long minutes : waits)
		{
			state.started();
			state.failed(now);
			assertFalse(should("a", now + minutes * MINUTE - 1));
			assertTrue(should("a", now + minutes * MINUTE));
			now += minutes * MINUTE;
		}

		// A success clears the wait
		state.started();
		state.succeeded("a", now);
		state.started();
		state.failed(now + 20 * MINUTE);
		assertTrue(should("b", now + 21 * MINUTE));
	}

	@Test
	public void tooSoonWaitsAMinute()
	{
		state.started();
		state.tooSoon(T0);
		assertFalse(should("a", T0 + MINUTE - 1));
		assertTrue(should("a", T0 + MINUTE));
	}

	@Test
	public void resetForgetsEverything()
	{
		send("a", T0);
		state.started();
		state.refused(CODE);
		state.reset();
		assertTrue(should("a", T0 + 1));
	}
}
