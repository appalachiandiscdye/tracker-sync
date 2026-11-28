/*
 * Copyright (c) 2018 Abex
 * Copyright (c) 2018, Daniel Teo <https://github.com/takuyakanbr>
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions are met:
 *
 * 1. Redistributions of source code must retain the above copyright notice, this
 *    list of conditions and the following disclaimer.
 * 2. Redistributions in binary form must reproduce the above copyright notice,
 *    this list of conditions and the following disclaimer in the documentation
 *    and/or other materials provided with the distribution.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND
 * ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE IMPLIED
 * WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE ARE
 * DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE LIABLE FOR
 * ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR CONSEQUENTIAL DAMAGES
 * (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF SUBSTITUTE GOODS OR SERVICES;
 * LOSS OF USE, DATA, OR PROFITS; OR BUSINESS INTERRUPTION) HOWEVER CAUSED AND
 * ON ANY THEORY OF LIABILITY, WHETHER IN CONTRACT, STRICT LIABILITY, OR TORT
 * (INCLUDING NEGLIGENCE OR OTHERWISE) ARISING IN ANY WAY OUT OF THE USE OF THIS
 * SOFTWARE, EVEN IF ADVISED OF THE POSSIBILITY OF SUCH DAMAGE.
 */
package com.trackersync.hunter;

import com.trackersync.SavedState;
import com.trackersync.SyncTimer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.plugins.timetracking.TimeTrackingConfig;

/**
 * Turns the bird house states saved by RuneLite's Time Tracking plugin into timers.
 * The reading of a saved value follows RuneLite's BirdHouseTracker.
 */
@Singleton
public class BirdHouseTimers
{
	public static final String KIND = "birdhouse";

	// average time taken to harvest 10 birds, in seconds
	static final int BIRD_HOUSE_DURATION = (int) Duration.ofMinutes(50).getSeconds();

	@Inject
	BirdHouseTimers()
	{
	}

	public List<SyncTimer> read(SavedState saved)
	{
		List<SyncTimer> timers = new ArrayList<>();

		for (BirdHouseSpace space : BirdHouseSpace.values())
		{
			String storedValue = saved.get(TimeTrackingConfig.BIRD_HOUSE + "." + space.getVarp());
			if (storedValue == null)
			{
				continue;
			}

			String[] parts = storedValue.split(":");
			if (parts.length != 2)
			{
				continue;
			}

			int varp;
			long timestamp;
			try
			{
				varp = Integer.parseInt(parts[0]);
				timestamp = Long.parseLong(parts[1]);
			}
			catch (NumberFormatException e)
			{
				continue;
			}

			if (timestamp <= 0)
			{
				continue;
			}

			String state;
			long readyAt = 0;
			switch (BirdHouseState.fromVarpValue(varp))
			{
				case SEEDED:
					state = "growing";
					readyAt = timestamp + BIRD_HOUSE_DURATION;
					break;
				case BUILT:
					state = "unseeded";
					break;
				case EMPTY:
					state = "empty";
					break;
				default:
					continue;
			}

			BirdHouse birdHouse = BirdHouse.fromVarpValue(varp);
			String label = birdHouse == null ? space.getName() : space.getName() + ": " + birdHouse.getName();
			String key = space.name().toLowerCase(Locale.ROOT).replace('_', '-');
			timers.add(SyncTimer.of(KIND, key, KIND, label, state, readyAt, timestamp));
		}

		return timers;
	}
}
