package dev.golfgti.village;

/**
 * What a partner says in a scene, free of the game: which of the moods a moment is, and which line of it. The lines
 * themselves are in the language files, {@code message.golfgti.talk_<mood>_<n>}.
 */
public final class Talk {
	public enum Mood { WARM, LIKES, PLAIN, CLOSE, AFTER, LEADS, TOY, RUSHED }

	/** The lines of each mood, and the ticks between two of them. */
	public static final int LINES = 3, EVERY = 180;

	private Talk() {
	}

	/**
	 * The mood of a moment. Lying together after comes first, then the build to the end; a rush is spoken of before
	 * anything else of the act; then who leads, a toy, and whether the act is one they like.
	 */
	public static Mood mood(boolean resting, boolean building, boolean foreplay, boolean rushed, boolean leads, boolean toy, boolean liked) {
		if (resting) {
			return Mood.AFTER;
		}
		if (building) {
			return Mood.CLOSE;
		}
		if (foreplay) {
			return Mood.WARM;
		}
		if (rushed) {
			return Mood.RUSHED;
		}
		if (leads) {
			return Mood.LEADS;
		}
		if (toy) {
			return Mood.TOY;
		}
		return liked ? Mood.LIKES : Mood.PLAIN;
	}

	/** Whether this tick of a scene is one to speak on: not at once, and then at an even pace. */
	public static boolean due(int age) {
		return age % EVERY == EVERY / 2;
	}

	/** The line to say: the next of the mood's each time, starting where the character's own bits put it. */
	public static String key(Mood mood, int bits, int said) {
		return "message.golfgti.talk_" + mood.name().toLowerCase(java.util.Locale.ROOT) + "_" + Math.floorMod(bits + said, LINES);
	}
}
