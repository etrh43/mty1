package dev.golfgti.crime;

import java.util.Random;

/**
 * The lock of the bank's safe and what is in it, as plain numbers. The lock has six pins that bind in an order of its own: the
 * one that binds next sets when it is pressed, any other lets every pin fall back, and now and then costs the pick.
 */
public final class Lockwork {
	public static final int PINS = 6;
	/** The attachment on a clerk that says which post is theirs, as it is written into the bank's template. */
	public static final String STAFF_ID = "golfgti:bank_staff";
	/** In a hundred, how often a wrong pin snaps the pick. */
	public static final int SNAPS = 34;
	/** The fewest emeralds in a safe and how many more there may be. */
	public static final int LEAST = 40, SPREAD = 33;
	/** In a hundred, how much of it is left to pick up when the safe has been blown. */
	public static final int SURVIVES = 60;

	public enum Outcome {
		/** The pin has set. */
		SET,
		/** Not the pin that binds: all of them drop. */
		WRONG,
		/** The last pin has set and the bolt is free. */
		OPEN,
		/** No such pin, or one that is set already: nothing happens. */
		STALE
	}

	private Lockwork() {
	}

	/** The order in which the pins bind, the same for the same seed. */
	public static int[] order(long seed) {
		int[] order = new int[PINS];
		for (int i = 0; i < PINS; i++) {
			order[i] = i;
		}
		Random random = new Random(seed);
		for (int i = PINS - 1; i > 0; i--) {
			int j = random.nextInt(i + 1);
			int held = order[i];
			order[i] = order[j];
			order[j] = held;
		}
		return order;
	}

	/** What pressing a pin does when {@code set} pins are set already. */
	public static Outcome press(int[] order, int set, int pin) {
		if (pin < 0 || pin >= PINS || set < 0 || set >= PINS) {
			return Outcome.STALE;
		}
		for (int i = 0; i < set; i++) {
			if (order[i] == pin) {
				return Outcome.STALE;
			}
		}
		if (order[set] != pin) {
			return Outcome.WRONG;
		}
		return set + 1 == PINS ? Outcome.OPEN : Outcome.SET;
	}

	/** The pins that are set, a bit each. */
	public static int mask(int[] order, int set) {
		int mask = 0;
		for (int i = 0; i < set && i < PINS; i++) {
			mask |= 1 << order[i];
		}
		return mask;
	}

	/** Whether a wrong pin costs the pick, for a throw of 0 to 99. */
	public static boolean snaps(int roll) {
		return roll < SNAPS;
	}

	/** The emeralds to be had for a throw of 0 or more: all of them from a safe opened, what the blast left from one blown. */
	public static int loot(int roll, boolean blown) {
		int whole = LEAST + Math.floorMod(roll, SPREAD);
		return blown ? whole * SURVIVES / 100 : whole;
	}

	/**
	 * Where a clerk stands for a safe, as steps from its middle: {@code ahead} the way the safe faces and {@code aside} to its
	 * right. The first clerk stands to one side of the door in the counter and the second to the other.
	 */
	public static int[] post(int slot) {
		return new int[] {4, slot == 1 ? -2 : 2};
	}
}
