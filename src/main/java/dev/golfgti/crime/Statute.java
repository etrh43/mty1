package dev.golfgti.crime;

/**
 * The rules the bank's guards and the village police go by, as plain numbers: how wanted an act makes a player and how that
 * fades, what a lawman can perceive, the parts of a bank as seen from its safe, where the guards stand and walk, how much
 * force answers what, who gives in to a gun pointed at them, how well a lawman shoots and what an arrest costs.
 */
public final class Statute {
	/** The most wanted anyone gets. */
	public static final int MOST = 100;
	/** From this much on a player is wanted and is stopped by force; from this much, shot at. */
	public static final int WANTED = 20, DANGEROUS = 60;

	/** How far a lawman sees in front of him, hears round him, and the half-angle of what he has in view, in degrees. */
	public static final double SIGHT = 22.0, HEARING = 3.5, VIEW = 65.0;

	public enum Offence {
		/** In the bank's staff side after being told to leave, or armed after being told to put it away. */
		DEFIANCE(22),
		/** In the strongroom. */
		TRESPASS(30),
		/** A gun pointed at a lawman. */
		MENACE(60),
		/** A shot fired where the law hears it. */
		GUNFIRE(15),
		/** A lawman struck by hand or with something held. */
		ASSAULT(45),
		/** A lawman shot or blown up. */
		SHOOTING(75),
		/** A lawman killed. */
		KILLING(100);

		public final int heat;

		Offence(int heat) {
			this.heat = heat;
		}
	}

	/** What the player holds, as the law sees it. */
	public enum Arms {
		NONE, BLADE, GUN, EXPLOSIVE
	}

	/** The parts of a bank. */
	public enum Zone {
		OUTSIDE, HALL, STAFF, VAULT
	}

	/** What a lawman does about a player. */
	public enum Force {
		/** Nothing: goes on with the round. */
		NONE,
		/** Keeps an eye on them. */
		WATCH,
		/** Tells them to stop it, and waits. */
		ORDER,
		/** The baton, until they give up or go down. */
		BATON,
		/** The sidearm. */
		FIREARM
	}

	private Statute() {
	}

	// ---------------------------------------------------------------- how wanted

	/** 0 nobody, 1 a suspect, 2 wanted, 3 armed and dangerous. */
	public static int level(int heat) {
		return heat >= DANGEROUS ? 3 : heat >= WANTED ? 2 : heat > 0 ? 1 : 0;
	}

	/** The heat a crime seen by the law adds, by its weight among the village's own ({@link Fear.Act}). */
	public static int heat(Fear.Act act) {
		return switch (act) {
			case COMMAND -> 6;
			case VANDALISM -> 8;
			case DISPLAY -> 12;
			case BEATING -> 16;
			case WOUNDING -> 32;
			case TORTURE -> 40;
			case ROBBERY -> 45;
			case KIDNAP -> 50;
			case ARSON -> 60;
			case KILLING -> 70;
		};
	}

	public static int add(int heat, int more) {
		return Math.max(0, Math.min(MOST, heat + more));
	}

	/** What a second out of the law's sight takes off: a suspect is soon forgotten, a killer is looked for a long while. */
	public static int cooled(int heat, long second) {
		return switch (level(heat)) {
			case 0 -> 0;
			case 1 -> Math.max(0, heat - 2);
			case 2 -> heat - 1;
			default -> second % 2 == 0 ? heat - 1 : heat;
		};
	}

	// ---------------------------------------------------------------- what is perceived

	/**
	 * Whether a lawman notices someone: in front of him and in sight to {@link #SIGHT}, or close enough to be heard behind
	 * him. Sneaking halves both, the dark takes a third off the sight, and one who is already looking for them sees all round.
	 *
	 * @param angle degrees between where his head is turned and where they are
	 */
	public static boolean perceives(double distance, double angle, boolean lineOfSight, boolean sneaking, boolean dark, boolean alert) {
		double hears = HEARING * (sneaking ? 0.5 : 1.0);
		if (distance <= hears) {
			return true;
		}
		if (!lineOfSight) {
			return false;
		}
		double sees = SIGHT * (sneaking ? 0.5 : 1.0) * (dark ? 0.67 : 1.0);
		return distance <= sees && (alert || Math.abs(angle) <= VIEW);
	}

	// ---------------------------------------------------------------- the bank

	/**
	 * The part of a bank a place is in, from steps counted from its safe: {@code ahead} the way the safe faces, {@code aside}
	 * to its right, {@code up} above its floor. The strongroom is the row before the safe and its doorway; the staff side the
	 * two rows behind the counter and the counter's own row; the hall what is before that, to the street wall.
	 */
	public static Zone zone(int ahead, int aside, int up) {
		if (up < -1 || up > 3 || Math.abs(aside) > 4 || ahead < 1 || ahead > 11) {
			return Zone.OUTSIDE;
		}
		if (ahead == 1) {
			return Math.abs(aside) <= 2 ? Zone.VAULT : Zone.OUTSIDE;
		}
		if (ahead == 2) {
			return aside == 0 ? Zone.VAULT : Zone.OUTSIDE;
		}
		return ahead <= 5 ? Zone.STAFF : Zone.HALL;
	}

	/** The doorway of the strongroom, where its iron door hangs. */
	public static int[] vaultDoor() {
		return new int[] {2, 0};
	}

	/** Where a guard stands square before that door to bar the way. */
	public static int[] barring() {
		return new int[] {3, 0};
	}

	/** Where someone put out of the bank's back rooms finds themselves: in the hall, by the street door. */
	public static int[] putOut() {
		return new int[] {9, 0};
	}

	/**
	 * A guard's round: the places he stands at in turn, as {ahead, aside}. The first guard keeps the strongroom door, now to
	 * one side of it and now to the other; the second walks the hall.
	 */
	public static int[][] round(int slot) {
		return slot == 1 ? new int[][] {{3, 1}, {3, -1}} : new int[][] {{9, 2}, {7, 3}, {7, -3}, {9, -2}};
	}

	// ---------------------------------------------------------------- force

	/**
	 * The force that answers a player. A weapon in hand makes everything one step graver: a suspect with a gun out is given
	 * an order at gunpoint, a wanted one is shot at.
	 *
	 * @param heat how wanted they are
	 * @param arms what they hold
	 * @param zone where in a bank they are, for a guard of that bank; {@link Zone#OUTSIDE} otherwise
	 * @param guard a bank's guard, who minds the bank and not the street
	 */
	public static Force force(int heat, Arms arms, Zone zone, boolean guard) {
		int level = level(heat);
		if (level >= 3) {
			return Force.FIREARM;
		}
		if (level == 2) {
			return arms == Arms.GUN || arms == Arms.EXPLOSIVE ? Force.FIREARM : Force.BATON;
		}
		if (zone == Zone.VAULT) {
			return Force.BATON;
		}
		if (zone == Zone.STAFF) {
			return Force.ORDER;
		}
		if (arms != Arms.NONE && (!guard || zone == Zone.HALL)) {
			return Force.ORDER;
		}
		return level == 1 ? Force.WATCH : Force.NONE;
	}

	/** How long an order stands before it is defiance, in ticks: shorter for one who was told only lately. */
	public static int patience(boolean toldLately, Arms arms) {
		int ticks = arms == Arms.GUN || arms == Arms.EXPLOSIVE ? 80 : 120;
		return toldLately ? ticks / 2 : ticks;
	}

	/**
	 * Whether a lawman with a gun pointed at him gives in. One with his own drawn, or with another of the law by who sees
	 * it, never does; a guard is paid less to be brave than a constable.
	 *
	 * @param courage 0 to 99, his own and always the same
	 */
	public static boolean yields(int courage, boolean guard, boolean drawn, boolean backed) {
		if (drawn || backed) {
			return false;
		}
		return courage < (guard ? 70 : 35);
	}

	/** Ticks a man with his hands up bears not being covered before he goes for the alarm. */
	public static final int NERVE = 70;

	// ---------------------------------------------------------------- shooting and arrest

	/** The chance in a hundred that a lawman's shot strikes: less with every block, at one who runs, in the dark, and when he is hurt. */
	public static int hitChance(double distance, boolean running, boolean dark, boolean hurt) {
		double chance = 78 - distance * 3.2 - (running ? 18 : 0) - (dark ? 10 : 0) - (hurt ? 12 : 0);
		return (int) Math.max(12, Math.min(80, Math.round(chance)));
	}

	/** Where a shot that strikes lands, for a throw of 0 to 99. */
	public static dev.golfgti.combat.Melee.Zone struck(int roll) {
		return roll < 8 ? dev.golfgti.combat.Melee.Zone.HEAD : roll < 66 ? dev.golfgti.combat.Melee.Zone.TORSO
				: roll < 83 ? dev.golfgti.combat.Melee.Zone.ARM : dev.golfgti.combat.Melee.Zone.LEG;
	}

	/** The harm of a baton that lands: never so much that less than three hearts are left. */
	public static float baton(float health, float blow) {
		return Math.max(0f, Math.min(blow, health - 6f));
	}

	/** One beaten down to three hearts is taken whether they give up or not. */
	public static boolean subdued(float health) {
		return health <= 6f;
	}

	/** The fine at an arrest, in emeralds. */
	public static int fine(int heat) {
		return heat <= 0 ? 0 : 3 + heat * 2 / 5;
	}

	/** What is still held against one who could not pay all of it: enough to be watched, never enough to be hunted. */
	public static int owing(int fine, int paid) {
		return paid >= fine ? 0 : Math.min(WANTED - 1, (fine - paid) / 2 + 1);
	}

	/** A lawman's courage, 0 to 99, from the bits of his id. */
	public static int courage(long bits) {
		long h = bits * 0x9E3779B97F4A7C15L;
		return (int) Math.floorMod(h >>> 33, 100L);
	}
}
