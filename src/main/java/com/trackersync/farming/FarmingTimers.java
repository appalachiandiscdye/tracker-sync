/*
 * Copyright (c) 2018 Abex
 * Copyright (c) 2019, Koekkruimels <https://github.com/koekkruimels>
 * Copyright (c) 2020, melky <https://github.com/melkypie>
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
package com.trackersync.farming;

import com.trackersync.SavedState;
import com.trackersync.SyncTimer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import javax.annotation.Nullable;
import javax.inject.Inject;
import javax.inject.Singleton;
import net.runelite.client.plugins.timetracking.TimeTrackingConfig;

/**
 * Turns the patch states saved by RuneLite's Time Tracking plugin into timers.
 *
 * The prediction is RuneLite's own, from FarmingTracker.predictPatch and
 * FarmingContractManager.handleContractState, changed only to read through {@link SavedState}
 * and to take the current time as an argument. It assumes a standard world, where a farming
 * tick is five minutes; the plugin does not send from any other kind of world.
 */
@Singleton
public class FarmingTimers
{
	public static final String KIND = "farming";
	public static final String CONTRACT_KIND = "contract";

	private static final String CONFIG_KEY_CONTRACT = "contract";

	private final FarmingWorld farmingWorld;

	@Inject
	FarmingTimers(FarmingWorld farmingWorld)
	{
		this.farmingWorld = farmingWorld;
	}

	/**
	 * A timer for every patch Time Tracking has seen, in the order of its panel.
	 */
	public List<SyncTimer> patches(SavedState saved, long unixNow)
	{
		List<SyncTimer> timers = new ArrayList<>();

		for (Set<FarmingPatch> patches : farmingWorld.getTabs().values())
		{
			for (FarmingPatch patch : patches)
			{
				PatchPrediction prediction = predictPatch(patch, saved, unixNow);
				if (prediction == null)
				{
					continue;
				}

				timers.add(toTimer(patch, prediction, storedTime(saved, patch)));
			}
		}

		return timers;
	}

	private static SyncTimer toTimer(FarmingPatch patch, PatchPrediction prediction, long seenAt)
	{
		Produce produce = prediction.getProduce();
		String state;
		long readyAt = 0;

		if (produce == Produce.WEEDS)
		{
			state = "empty";
		}
		else
		{
			switch (prediction.getCropState())
			{
				case HARVESTABLE:
					state = "ready";
					break;
				case GROWING:
					// The tracker counts a growing patch as ready once this time has passed
					state = "growing";
					readyAt = prediction.getDoneEstimate();
					break;
				case DISEASED:
					state = "diseased";
					break;
				case DEAD:
					state = "dead";
					break;
				case FILLING:
					state = "filling";
					break;
				default:
					state = "empty";
					break;
			}
		}

		String label = patch.getRegion().getName();
		if (!patch.getName().isEmpty())
		{
			label += " (" + patch.getName() + ")";
		}
		if (!state.equals("empty"))
		{
			label += ": " + produce.getName();
		}

		return SyncTimer.of(KIND, patch.configKey(), group(patch.getImplementation()), label, state, readyAt, seenAt);
	}

	/**
	 * How the tracker groups a patch: herb, tree, fruit-tree, allotment and so on.
	 */
	static String group(PatchImplementation implementation)
	{
		if (implementation == PatchImplementation.BIG_COMPOST)
		{
			return "compost";
		}
		return implementation.name().toLowerCase(Locale.ROOT).replace('_', '-');
	}

	/**
	 * The farming contract, or null when Time Tracking has none saved.
	 */
	@Nullable
	public SyncTimer contract(SavedState saved, long unixNow)
	{
		Produce contract = storedContract(saved);
		if (contract == null || contract.getPatchImplementation() == null)
		{
			return null;
		}

		PatchImplementation patchImplementation = contract.getPatchImplementation();

		String summary = "unknown";
		boolean hasEmptyPatch = false;
		boolean hasDiseasedPatch = false;
		boolean hasDeadPatch = false;
		long completionTime = Long.MAX_VALUE;
		long seenAt = 0;
		for (FarmingPatch patch : farmingWorld.getFarmingGuildRegion().getPatches())
		{
			if (patch.getImplementation() != patchImplementation)
			{
				continue;
			}

			PatchPrediction prediction = predictPatch(patch, saved, unixNow);
			if (prediction == null)
			{
				continue;
			}

			seenAt = Math.max(seenAt, storedTime(saved, patch));

			Produce produce = prediction.getProduce();
			CropState state = prediction.getCropState();
			if (completionTime == Long.MAX_VALUE)
			{
				if (produce == null || produce == Produce.WEEDS)
				{
					// Don't report the empty state if there's a dead or diseased one
					if (!(hasDiseasedPatch || hasDeadPatch))
					{
						summary = "empty";
					}
					hasEmptyPatch = true;
					continue;
				}

				if ((patchImplementation.isHealthCheckRequired() && state == CropState.HARVESTABLE)
					&& !(hasEmptyPatch || hasDiseasedPatch || hasDeadPatch))
				{
					summary = "occupied";
					// Don't let this run into the "Completed" section!
					continue;
				}
			}

			// Herbs always turn into ANYHERB when dead, so let them through.
			if (produce != contract && produce != Produce.ANYHERB)
			{
				if (!(hasEmptyPatch || hasDiseasedPatch || hasDeadPatch) && completionTime == Long.MAX_VALUE)
				{
					summary = "occupied";
				}
			}
			else
			{
				// Ignore if crop is dead but there's another one in progress (either normal or diseased)
				if (state == CropState.DEAD && (hasDiseasedPatch || completionTime != Long.MAX_VALUE))
				{
					continue;
				}

				// Ignore if crop is diseased but there's another patch in progress
				if (state == CropState.DISEASED && completionTime != Long.MAX_VALUE)
				{
					continue;
				}

				if (state == CropState.DISEASED)
				{
					hasDiseasedPatch = true;
					summary = "diseased";
				}
				else if (state == CropState.DEAD)
				{
					hasDeadPatch = true;
					summary = "dead";
				}
				else
				{
					long estimatedTime = Math.min(prediction.getDoneEstimate(), completionTime);
					if (estimatedTime <= unixNow)
					{
						summary = "ready";
						completionTime = 0;
						break;
					}
					else
					{
						summary = "growing";
						completionTime = estimatedTime;
					}
				}
			}
		}

		long readyAt = summary.equals("growing") ? completionTime : 0;
		return SyncTimer.of(CONTRACT_KIND, CONFIG_KEY_CONTRACT, CONTRACT_KIND, "Farming contract: " + contract.getName(),
			summary, readyAt, seenAt > 0 ? seenAt : unixNow);
	}

	@Nullable
	private static Produce storedContract(SavedState saved)
	{
		String stored = saved.get(CONFIG_KEY_CONTRACT);
		if (stored == null)
		{
			return null;
		}

		try
		{
			return Produce.getByItemID(Integer.parseInt(stored));
		}
		catch (NumberFormatException ignored)
		{
			return null;
		}
	}

	/**
	 * When Time Tracking last wrote this patch down, in unix seconds, or 0.
	 */
	private static long storedTime(SavedState saved, FarmingPatch patch)
	{
		String storedValue = saved.get(patch.configKey());
		if (storedValue == null)
		{
			return 0;
		}

		String[] parts = storedValue.split(":");
		if (parts.length != 2)
		{
			return 0;
		}

		try
		{
			return Long.parseLong(parts[1]);
		}
		catch (NumberFormatException e)
		{
			return 0;
		}
	}

	@Nullable
	PatchPrediction predictPatch(FarmingPatch patch, SavedState saved, long unixNow)
	{
		boolean autoweed = Integer.toString(Autoweed.ON.ordinal())
			.equals(saved.get(TimeTrackingConfig.AUTOWEED));

		String key = patch.configKey();
		String storedValue = saved.get(key);

		if (storedValue == null)
		{
			return null;
		}

		long unixTime = 0;
		int value = 0;
		{
			String[] parts = storedValue.split(":");
			if (parts.length == 2)
			{
				try
				{
					value = Integer.parseInt(parts[0]);
					unixTime = Long.parseLong(parts[1]);
				}
				catch (NumberFormatException e)
				{
				}
			}
		}

		if (unixTime <= 0)
		{
			return null;
		}

		PatchState state = patch.getImplementation().forVarbitValue(value);

		if (state == null)
		{
			return null;
		}

		int stage = state.getStage();
		int stages = state.getStages();
		int tickrate = state.getTickRate();

		if (autoweed && state.getProduce() == Produce.WEEDS)
		{
			stage = 0;
			stages = 1;
			tickrate = 0;
		}

		long doneEstimate = 0;
		if (tickrate > 0)
		{
			long tickNow = getTickTime(tickrate, 0, unixNow, saved);
			long tickTime = getTickTime(tickrate, 0, unixTime, saved);
			int delta = (int) (tickNow - tickTime) / (tickrate * 60);

			doneEstimate = getTickTime(tickrate, stages - 1 - stage, tickTime, saved);

			stage += delta;
			if (stage >= stages)
			{
				stage = stages - 1;
			}
		}

		return new PatchPrediction(
			state.getProduce(),
			state.getCropState(),
			doneEstimate,
			stage,
			stages
		);
	}

	long getTickTime(int tickRate, int ticks, long requestedTime, SavedState saved)
	{
		Integer offsetPrecisionMins = savedInt(saved, TimeTrackingConfig.FARM_TICK_OFFSET_PRECISION);
		Integer offsetTimeMins = savedInt(saved, TimeTrackingConfig.FARM_TICK_OFFSET);

		//All offsets are negative but are stored as positive
		long calculatedOffsetTime = 0L;
		if (offsetPrecisionMins != null && offsetTimeMins != null && (offsetPrecisionMins >= tickRate || offsetPrecisionMins >= 40))
		{
			calculatedOffsetTime = (offsetTimeMins % tickRate) * 60;
		}

		//Calculate "now" as +offset seconds in the future so we calculate the correct ticks
		long unixNow = requestedTime + calculatedOffsetTime;

		//The time that the tick requested will happen
		long timeOfCurrentTick = (unixNow - (unixNow % (tickRate * 60)));
		long timeOfGoalTick = timeOfCurrentTick + (ticks * tickRate * 60);

		//Move ourselves back to real time
		return timeOfGoalTick - calculatedOffsetTime;
	}

	@Nullable
	private static Integer savedInt(SavedState saved, String key)
	{
		String stored = saved.get(key);
		if (stored == null)
		{
			return null;
		}

		try
		{
			return Integer.parseInt(stored);
		}
		catch (NumberFormatException e)
		{
			return null;
		}
	}
}
