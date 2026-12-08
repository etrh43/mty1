package dev.golfgti.combat;

/**
 * The guns that are fed from a magazine or loaded round by round, apart from the game: what each is, how fast it
 * fires, what it holds and how it is filled. What its bullet does is in {@link Shotgun.Shell}; the pump gun and the
 * revolver have actions of their own ({@link Shotgun}, {@link Revolver}).
 */
public final class Firearm {
	/** A round thumbed in, for the guns that are loaded one at a time. */
	public static final int SINGLE_TICKS = 9;
	/** A dry snap is not repeated sooner, however the trigger is held. */
	public static final int DRY_TICKS = 6;
	/** The shots of one burst after which a gun wanders no more than it does already. */
	public static final int BLOOM_SHOTS = 5;

	public enum Kind {
		/** A 9 mm service pistol: fifteen rounds, one for each pull, in one hand. */
		PISTOL("pistol", Shotgun.Shell.NINE, 15, 3, false, 34, false, false, 1f, 0.35f, 1.5f, 0.75, 1200, true),
		/** A 9 mm submachine gun: thirty rounds, ten a second while the trigger is held. */
		SMG("smg", Shotgun.Shell.NINE, 30, 2, true, 44, false, false, 1f, 0.55f, 0.8f, 0.95, 2400, false),
		/** A 5.56 mm carbine: thirty rounds, automatic, flat and quick. */
		CARBINE("carbine", Shotgun.Shell.FIVE_FIVE_SIX, 30, 2, true, 48, false, false, 1f, 0.4f, 1.0f, 1.2, 2600, false),
		/** A 7.62 mm assault rifle: thirty rounds, automatic, heavier in the hand and in what it does. */
		ASSAULT_RIFLE("assault_rifle", Shotgun.Shell.SEVEN_SIX_TWO, 30, 2, true, 52, false, false, 1f, 0.6f, 1.4f, 1.2, 3000, false),
		/** A .308 bolt-action rifle under a telescope: five rounds, the bolt worked after each. */
		SNIPER_RIFLE("sniper_rifle", Shotgun.Shell.THREE_OH_EIGHT, 5, 24, false, SINGLE_TICKS, true, true, 0.16f, 0f, 4.0f, 1.45, 600, false),
		/** A double-barrelled 12-bore cut down at both ends: two shells of buckshot, thrown wide. */
		SAWN_OFF("sawn_off_shotgun", Shotgun.Shell.SAWN, 2, 5, false, SINGLE_TICKS, true, false, 1f, 0f, 4.4f, 0.7, 500, true);

		public final String id;
		public final Shotgun.Shell shell;
		/** Rounds it holds. */
		public final int capacity;
		/** Ticks from one shot to the next. */
		public final int interval;
		/** Whether it goes on firing while the trigger is held. */
		public final boolean auto;
		/** Ticks to change the magazine, or to thumb one round in. */
		public final int reload;
		/** Loaded one round at a time, not by the magazine. */
		public final boolean single;
		/** A bolt to be worked after each shot. */
		public final boolean bolt;
		/** What is left of the field of view at its telescope: 1 for none. */
		public final float zoom;
		/** Degrees more that it wanders for each shot of a burst. */
		public final float loose;
		/** Degrees the muzzle is thrown up by a shot. */
		public final float rise;
		/** How far in front of the eye the muzzle is. */
		public final double barrel;
		public final int durability;
		/** Held in one hand, as the revolver is. */
		public final boolean oneHand;

		Kind(String id, Shotgun.Shell shell, int capacity, int interval, boolean auto, int reload, boolean single, boolean bolt, float zoom, float loose, float rise,
				double barrel, int durability, boolean oneHand) {
			this.id = id;
			this.shell = shell;
			this.capacity = capacity;
			this.interval = interval;
			this.auto = auto;
			this.reload = reload;
			this.single = single;
			this.bolt = bolt;
			this.zoom = zoom;
			this.loose = loose;
			this.rise = rise;
			this.barrel = barrel;
			this.durability = durability;
			this.oneHand = oneHand;
		}

		public boolean scoped() {
			return this.zoom < 1f;
		}
	}

	private Firearm() {
	}

	/** Which shot of a burst this is, from nought: one that follows the last as fast as the gun allows, or nearly. */
	public static int burst(Kind kind, int before, long sinceLast) {
		return sinceLast <= kind.interval + 2 ? Math.min(before + 1, BLOOM_SHOTS) : 0;
	}

	/** Degrees more that the gun wanders on this shot of a burst. */
	public static float bloom(Kind kind, int burst) {
		return kind.loose * Math.min(Math.max(burst, 0), BLOOM_SHOTS);
	}

	/** How many rounds go in at one filling: all that it lacks and are there, or one for the guns loaded singly. */
	public static int taken(Kind kind, int rounds, int carried) {
		int room = Math.max(0, kind.capacity - rounds);
		return Math.min(kind.single ? Math.min(room, 1) : room, Math.max(0, carried));
	}

	/** Whether the bolt of a bolt-action is open this many ticks after its shot: back, and home again before the next. */
	public static boolean boltOpen(Kind kind, float sinceFired) {
		return kind.bolt && sinceFired >= 5f && sinceFired < 16f;
	}
}
