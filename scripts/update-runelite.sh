#!/bin/sh
# Copies the parts of RuneLite's Time Tracking plugin that Tracker Sync needs to read
# its saved patch and bird house states. RuneLite keeps these classes package-private,
# so they cannot be used from the client directly.
#
# Usage: scripts/update-runelite.sh /path/to/a/runelite/checkout
#
# Only the package line of each file is changed. Do not edit the copied files by hand;
# run this again after a RuneLite update that adds patches or crops.
set -eu

src="${1:?give the path to a RuneLite checkout}/runelite-client/src/main/java/net/runelite/client/plugins/timetracking"
here="$(cd "$(dirname "$0")/.." && pwd)"
dst="$here/src/main/java/com/trackersync"

copy() {
	# $1 = sub-package, the rest = class names
	sub="$1"
	shift
	for name in "$@"; do
		sed "s/^package net\.runelite\.client\.plugins\.timetracking\.$sub;/package com.trackersync.$sub;/" \
			"$src/$sub/$name.java" > "$dst/$sub/$name.java"
	done
}

copy farming Autoweed CropState FarmingPatch FarmingRegion FarmingWorld PatchImplementation PatchPrediction PatchState Produce
copy hunter BirdHouse BirdHouseSpace BirdHouseState

git -C "$1" rev-parse HEAD > "$here/scripts/runelite-commit.txt"
echo "Copied from RuneLite $(cat "$here/scripts/runelite-commit.txt")"
