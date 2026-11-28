package com.trackersync;

import javax.annotation.Nullable;

/**
 * What RuneLite's Time Tracking plugin has saved for the logged-in character, by its own key names.
 * Tracker Sync only ever reads these values.
 */
@FunctionalInterface
public interface SavedState
{
	@Nullable
	String get(String key);
}
