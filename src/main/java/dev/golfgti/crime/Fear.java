package dev.golfgti.crime;

/**
 * What a village makes of a player who does violence in front of it: a score of 0 to 100 that grows with what is seen
 * and, slowly, fades. How villagers behave follows from the level and, for each, its own courage.
 */
public final class Fear {
	public enum Act {
		BEATING(3), WOUNDING(5), KILLING(9), KIDNAP(9), ARSON(10), VANDALISM(2), TORTURE(5), DISPLAY(4),
		/** Villagers ordered about out of fear. */
		COMMAND(2),
		/** The bank robbed: its safe picked, emptied or blown. */
		ROBBERY(6);

		public final int weight;

		Act(int weight) {
			this.weight = weight;
		}
	}

	/** A score and when it was last brought up to date, and when the village last turned on the player. */
	public record Standing(int score, long at, long mobbedAt) {
		public static final Standing NONE = new Standing(0, 0, -1_000_000);

		/** The score as it is now, after the fading since it was set. */
		public int now(long time) {
			return decayed(this.score, time - this.at);
		}

		public Standing with(int newScore, long time) {
			return new Standing(Math.max(0, Math.min(MAX, newScore)), time, this.mobbedAt);
		}

		public Standing mobbed(long time) {
			return new Standing(this.score, this.at, time);
		}
	}

	public static final int MAX = 100;
	public static final long DAY = 24000;
	/** Points lost a day. */
	public static final int FADE = 3;
	private static final int[] LEVELS = {12, 32, 58, 82};
	/** From this score a village can turn on a player. */
	public static final int MOB_FROM = 70;
	/** From this score a shopkeeper pays without being asked twice. */
	public static final int OBEDIENT = 55;

	private Fear() {
	}

	/** 0 (nothing), 1 (wary), 2 (afraid), 3 (terrified), 4 (dread). */
	public static int level(int score) {
		int level = 0;
		for (int threshold : LEVELS) {
			if (score >= threshold) {
				level++;
			}
		}
		return level;
	}

	/** What an act is worth when so many saw it: nothing unseen, and more, up to double, the more eyes. */
	public static int gain(Act act, int witnesses) {
		if (witnesses <= 0) {
			return 0;
		}
		return act.weight + act.weight * Math.min(witnesses, 6) / 6;
	}

	public static int decayed(int score, long ticks) {
		return Math.max(0, score - (int) (Math.max(0, ticks) / DAY) * FADE);
	}

	/** Who keeps out of the player's way: the less courage, the sooner. */
	public static boolean avoids(int score, int courage) {
		int level = level(score);
		return level >= 2 && courage < (level - 1) * 30 + 10;
	}

	/** Who will not talk. */
	public static boolean silent(int score, int courage) {
		int level = level(score);
		return level >= 3 && courage < (level - 2) * 45;
	}

	/** Gossip points of good will that fear buys a player from a trader. */
	public static int discount(int score) {
		return Math.max(0, level(score) - 2) * 15;
	}

	public static boolean obedient(int score) {
		return score >= OBEDIENT;
	}

	/**
	 * Whether a village turns on the player, rolled from 0 to 99: the higher the fear the likelier, and a day at least
	 * from the last time.
	 */
	public static boolean mobs(int score, int roll, long sinceLastMob, int bonus) {
		if (score < MOB_FROM || sinceLastMob < DAY) {
			return false;
		}
		return roll < (int) ((score - MOB_FROM + 1) * 1.5f) + bonus;
	}

	/** How many of those who can fight come. */
	public static int mobSize(int score) {
		return 2 + Math.max(0, score - MOB_FROM) / 8;
	}

	/** A villager far too frightened to stay near the player flees instead of avoiding. */
	public static boolean flees(int score, int courage) {
		return score >= 90 && courage < 35;
	}

	/** The chance in a hundred that a witness calls the guards, less where the player's work is on show. */
	public static int guardChance(int score, int displayStrength) {
		return Math.max(5, 30 + score / 4 - displayStrength * 12);
	}
}
