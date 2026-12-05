package com.trackersync.unlocks;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.runelite.api.gameval.SpriteID;

/**
 * Which emote a sprite in the emote tab stands for, and whether that sprite is the locked (greyed out) one.
 * Names are spelled as on the OSRS Wiki's Emotes page, which is how the tracker names them.
 */
final class EmoteSprites
{
	/**
	 * Every locked emote sprite the game has.
	 */
	static final Set<Integer> LOCKED = new HashSet<>();

	/**
	 * Sprite, locked or not, to the emote's name.
	 */
	static final Map<Integer, String> NAMES = new HashMap<>();

	private EmoteSprites()
	{
	}

	private static void emote(String name, int unlocked, int locked)
	{
		NAMES.put(unlocked, name);
		NAMES.put(locked, name);
	}

	static
	{
		int[] locked = {
			SpriteID.EmotesLocked._0, SpriteID.EmotesLocked._1, SpriteID.EmotesLocked._2, SpriteID.EmotesLocked._3,
			SpriteID.EmotesLocked._4, SpriteID.EmotesLocked._5, SpriteID.EmotesLocked._6, SpriteID.EmotesLocked._7,
			SpriteID.EmotesLocked._8, SpriteID.EmotesLocked._9, SpriteID.EmotesLocked._10, SpriteID.EmotesLocked._11,
			SpriteID.EmotesLocked._12, SpriteID.EmotesLocked._13, SpriteID.EmotesLocked._14, SpriteID.EmotesLocked._15,
			SpriteID.EmotesLocked._16, SpriteID.EmotesLocked._17, SpriteID.EmotesLocked._18, SpriteID.EmotesLocked._19,
			SpriteID.EmotesLocked._20, SpriteID.EmotesLocked._21, SpriteID.EmotesLocked._22, SpriteID.EmotesLocked._23,
			SpriteID.EmotesLocked._24, SpriteID.EmotesLocked._25, SpriteID.EmotesLocked._26, SpriteID.EmotesLocked._27,
			SpriteID.EmotesLocked._28, SpriteID.EmotesLocked._29, SpriteID.EmotesLocked._30, SpriteID.EmotesLocked._31,
			SpriteID.EmotesLocked._32, SpriteID.EmotesLocked._33, SpriteID.EmotesLocked._34, SpriteID.EmotesLocked._35,
			SpriteID.EmotesLocked._36, SpriteID.EmotesLocked._37, SpriteID.EmotesLocked._38, SpriteID.EmotesLocked._39,
		};
		for (int sprite : locked)
		{
			LOCKED.add(sprite);
		}

		emote("Shrug", SpriteID.Emotes.SHRUG, SpriteID.EmotesLocked.SHRUG);
		emote("Blow Kiss", SpriteID.Emotes.BLOW_KISS, SpriteID.EmotesLocked.BLOW_KISS);
		emote("Glass Box", SpriteID.Emotes.GLASS_BOX, SpriteID.EmotesLocked.GLASS_BOX);
		emote("Climb Rope", SpriteID.Emotes.CLIMB_ROPE, SpriteID.EmotesLocked.CLIMB_ROPE);
		emote("Lean", SpriteID.Emotes.LEAN, SpriteID.EmotesLocked.LEAN);
		emote("Glass Wall", SpriteID.Emotes.GLASS_WALL, SpriteID.EmotesLocked.GLASS_WALL);
		emote("Goblin Bow", SpriteID.Emotes.GOBLIN_BOW, SpriteID.EmotesLocked.GOBLIN_BOW);
		emote("Goblin Salute", SpriteID.Emotes.GOBLIN_SALUTE, SpriteID.EmotesLocked.GOBLIN_SALUTE);
		emote("Scared", SpriteID.Emotes.SCARED, SpriteID.EmotesLocked.SCARED);
		emote("Slap Head", SpriteID.Emotes.SLAP_HEAD, SpriteID.EmotesLocked.SLAP_HEAD);
		emote("Stamp", SpriteID.Emotes.STAMP, SpriteID.EmotesLocked.STAMP);
		emote("Flap", SpriteID.Emotes.FLAP, SpriteID.EmotesLocked.FLAP);
		emote("Idea", SpriteID.Emotes.IDEA, SpriteID.EmotesLocked.IDEA);
		emote("Zombie Walk", SpriteID.Emotes.ZOMBIE_WALK, SpriteID.EmotesLocked.ZOMBIE_WALK);
		emote("Zombie Dance", SpriteID.Emotes.ZOMBIE_DANCE, SpriteID.EmotesLocked.ZOMBIE_DANCE);
		emote("Rabbit Hop", SpriteID.Emotes.RABBIT_HOP, SpriteID.EmotesLocked.RABBIT_HOP);
		emote("Skill Cape", SpriteID.Emotes.SKILLCAPE, SpriteID.EmotesLocked.SKILLCAPE);
		emote("Zombie Hand", SpriteID.Emotes.ZOMBIE_HAND, SpriteID.EmotesLocked.ZOMBIE_HAND);
		emote("Air Guitar", SpriteID.Emotes.AIR_GUITAR, SpriteID.EmotesLocked.AIR_GUITAR);
		emote("Jog", SpriteID.Emotes.JOG, SpriteID.EmotesLocked.JOG);
		emote("Sit up", SpriteID.Emotes.SIT_UP, SpriteID.EmotesLocked.SIT_UP);
		emote("Star jump", SpriteID.Emotes.STAR_JUMP, SpriteID.EmotesLocked.STAR_JUMP);
		emote("Push up", SpriteID.Emotes.PUSH_UP, SpriteID.EmotesLocked.PUSH_UP);
		emote("Hypermobile Drinker", SpriteID.Emotes.HYPERMOBILE_DRINKER, SpriteID.EmotesLocked.HYPERMOBILE_DRINKER);
		emote("Uri transform", SpriteID.Emotes.URI_TRANSFORM, SpriteID.EmotesLocked.URI_TRANSFORM);
		emote("Smooth dance", SpriteID.Emotes.SMOOTH_DANCE, SpriteID.EmotesLocked.SMOOTH_DANCE);
		emote("Crazy dance", SpriteID.Emotes.CRAZY_DANCE, SpriteID.EmotesLocked.CRAZY_DANCE);
		emote("Premier Shield", SpriteID.Emotes.PREMIER_SHIELD, SpriteID.EmotesLocked.PREMIER_SHIELD);
		emote("Fortis Salute", SpriteID.Emotes.FORTIS_SALUTE, SpriteID.EmotesLocked.FORTIS_SALUTE);
		NAMES.put(SpriteID.Emotes.CRAB_DANCE, "Crab dance");
	}
}
