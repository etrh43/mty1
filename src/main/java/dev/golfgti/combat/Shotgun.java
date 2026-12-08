package dev.golfgti.combat;

/**
 * What a pump-action 12-bore is, apart from the game: what its shells throw and how that loses its speed, and the
 * order in which its action has to be worked. A shell is fired only from a cocked gun; the slide then has to be
 * hauled back and run forward, which throws the empty out, lifts the next shell from the tube and cocks it again.
 * The tube is filled one shell at a time from its mouth, so the last one in is the first one up.
 */
public final class Shotgun {
	/** Shells in the tube under the barrel; a fifth lies in the chamber. */
	public static final int TUBE = 4;
	/** The slide back and forward again, in ticks. */
	public static final int RACK_TICKS = 9;
	/** One shell thumbed into the tube. */
	public static final int LOAD_TICKS = 11;
	/** After a shot the gun is still coming down: the slide cannot be worked sooner. */
	public static final int RECOIL_TICKS = 4;
	private static final double GRAVITY = 9.81;

	public enum Shell {
		/** Nine 8.4 mm balls of 3.5 g at 400 m/s, spreading about 3 cm for each metre they go. */
		BUCKSHOT('b', 9, 400.0, 140.0, 3.4f, 0.48f, 70.0, true),
		/** One 28 g slug at 480 m/s: it goes where the bead is and keeps its weight far longer. */
		SLUG('s', 1, 480.0, 290.0, 30f, 0.1f, 150.0, true),
		/** Not a shell: the {@link Revolver}'s .357 cartridge, one 10 g bullet at 440 m/s. It goes through a limb and breaks it, but takes nothing off. */
		MAGNUM('m', 1, 440.0, 210.0, 13f, 0.22f, 120.0, false),
		/** The 9 mm pistol cartridge of the {@link Firearm}s: an 8 g bullet at 360 m/s, three of which a magnum does in two. */
		NINE('9', 1, 360.0, 150.0, 7.5f, 0.3f, 90.0, false),
		/** 5.56 mm: 4 g at 900 m/s. Light and very fast: flat out to where a pistol has long fallen short. */
		FIVE_FIVE_SIX('5', 1, 900.0, 330.0, 11f, 0.13f, 260.0, false),
		/** 7.62 mm short: 8 g at 715 m/s. Slower than the 5.56 and harder where it lands. */
		SEVEN_SIX_TWO('7', 1, 715.0, 300.0, 14f, 0.2f, 240.0, false),
		/** .308: 11 g at 820 m/s from a long barrel. It goes where the cross-hairs are and does what a slug does. */
		THREE_OH_EIGHT('3', 1, 820.0, 620.0, 32f, 0.03f, 400.0, true),
		/** The buckshot shell from two sawn barrels: slower, and scattered three times as wide. */
		SAWN('w', 9, 340.0, 110.0, 3.2f, 1.5f, 40.0, true);

		public final char code;
		public final int pellets;
		/** Speed at the muzzle, metres a second. */
		public final double speed;
		/** The distance over which the air takes the speed down by a factor of e. */
		public final double carry;
		/** The harm of one pellet at the muzzle. */
		public final float harm;
		/** How far a pellet strays from the middle of the pattern, degrees (one standard deviation, each way). */
		public final float spread;
		/** Past this it has not enough left to matter. */
		public final double range;
		/** Whether enough of it in one limb takes the limb off, or a head: a single pistol bullet does neither. */
		public final boolean tears;

		Shell(char code, int pellets, double speed, double carry, float harm, float spread, double range, boolean tears) {
			this.code = code;
			this.pellets = pellets;
			this.speed = speed;
			this.carry = carry;
			this.harm = harm;
			this.spread = spread;
			this.range = range;
			this.tears = tears;
		}

		public static Shell of(char code) {
			for (Shell shell : values()) {
				if (shell.code == code) {
					return shell;
				}
			}
			return null;
		}

		/** Speed after this many metres. */
		public double speedAt(double distance) {
			return this.speed * Math.exp(-Math.max(0.0, distance) / this.carry);
		}

		/** What one pellet does after this many metres: as its energy, the square of its speed. */
		public float harmAt(double distance) {
			double share = speedAt(distance) / this.speed;
			return (float) (this.harm * share * share);
		}

		/** Seconds to cover this many metres. */
		public double flightTime(double distance) {
			return this.carry / this.speed * (Math.exp(Math.max(0.0, distance) / this.carry) - 1.0);
		}

		/** How far below the line of the bore it is by then. */
		public double dropAt(double distance) {
			double t = flightTime(distance);
			return 0.5 * GRAVITY * t * t;
		}

		/** What this much harm from one shot of it leaves of a limb: see {@link Shotgun#limb}. */
		public Limb limb(float harm) {
			Limb fate = Shotgun.limb(harm);
			return !this.tears && (fate == Limb.OFF || fate == Limb.SHATTERED) ? Limb.BROKEN : fate;
		}
	}

	/** What the trigger finger gets. */
	public enum Pull {
		FIRE, CLICK, RACK
	}

	/**
	 * The gun as it lies: the shells in the tube, the next one up first; what is in the chamber (0 for nothing) and
	 * whether that has been fired; and whether the hammer is back.
	 */
	public record State(String tube, char chamber, boolean spent, boolean cocked) {
		public static final State EMPTY = new State("", (char) 0, false, false);

		public boolean live() {
			return this.chamber != 0 && !this.spent;
		}

		/**
		 * The one button does what the hands would: a cocked gun is fired, or snaps on an empty chamber; one that
		 * is not has its slide worked.
		 */
		public Pull pull() {
			return !this.cocked ? Pull.RACK : live() ? Pull.FIRE : Pull.CLICK;
		}

		public State fired() {
			return new State(this.tube, this.chamber, true, false);
		}

		public State clicked() {
			return new State(this.tube, this.chamber, this.spent, false);
		}

		/** Throws out what is in the chamber, lifts the next shell and cocks. */
		public State racked() {
			if (this.tube.isEmpty()) {
				return new State("", (char) 0, false, true);
			}
			return new State(this.tube.substring(1), this.tube.charAt(0), false, true);
		}

		public boolean full() {
			return this.tube.length() >= TUBE;
		}

		public State loaded(Shell shell) {
			return full() ? this : new State(shell.code + this.tube, this.chamber, this.spent, this.cocked);
		}

		public int rounds() {
			return this.tube.length() + (live() ? 1 : 0);
		}
	}

	private Shotgun() {
	}

	/** What one shot's worth of harm in one limb leaves of it. */
	public enum Limb {
		WHOLE, HIT, BROKEN, OFF, SHATTERED
	}

	/** Harm in one part, from one shot, that lays it open: the wound is one that shows from across a field. */
	public static final float OPENS = 4.5f;

	/**
	 * A limb is not much to put in the way of a load of shot. One ball goes into it; the bone does not stand up to
	 * what is left of two at a distance; two at close quarters take it off; and three, or a slug, leave nothing to
	 * pick up.
	 */
	public static Limb limb(float harm) {
		if (harm <= 0f) {
			return Limb.WHOLE;
		}
		return harm >= 6.5f ? Limb.SHATTERED : harm >= OPENS ? Limb.OFF : harm >= 3.4f ? Limb.BROKEN : Limb.HIT;
	}

	/** Whether a head that took this much of the shot that killed is still there. */
	public static boolean bursts(float head) {
		return head >= 9f;
	}

	/** Where the fore-end is, 0 forward to 1 right back, this far (0 to 1) through the working of the slide. */
	public static float slide(float through) {
		if (through <= 0f || through >= 1f) {
			return 0f;
		}
		if (through < 0.42f) {
			return through / 0.42f;
		}
		return through < 0.55f ? 1f : (1f - through) / 0.45f;
	}

	/** How much of the kick is left this many ticks after the shot: up at once, then settling. */
	public static float kick(float ticks) {
		if (ticks < 0f || ticks > 14f) {
			return 0f;
		}
		return (float) ((1.0 - Math.exp(-ticks * 2.5)) * Math.exp(-ticks / 2.6));
	}
}
