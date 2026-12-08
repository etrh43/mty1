package dev.golfgti.village;

/**
 * What comes before an act, free of the game: a kiss, undressing each other, a massage. Each character needs more or
 * less of it, the same every time, and one asked for an act too soon says so once and takes it badly if pressed.
 */
public final class Foreplay {
	/** The positions of the menu that are foreplay. */
	public static final int KISS = 30, CARESS = 31, MASSAGE = 32;
	public static final int FIRST_POSITION = KISS, KINDS = 3;

	/** How much of it a character wants: two in ten none, five some, three a good deal. */
	public static final int EAGER = 0, WARM = 1, SLOW = 2;

	public enum Answer { FINE, ASKS, RUSHED }

	private Foreplay() {
	}

	public static boolean isPosition(int position) {
		return position >= FIRST_POSITION && position < FIRST_POSITION + KINDS;
	}

	private static int roll(int bits) {
		int h = (bits ^ 0x51ED270B) * 0x9E3779B1;
		h ^= h >>> 15;
		h *= 0x85EBCA6B;
		h ^= h >>> 13;
		return (h >>> 8 & 0xFFFF) % 10;
	}

	public static int nature(int bits) {
		int roll = roll(bits);
		return roll < 2 ? EAGER : roll < 7 ? WARM : SLOW;
	}

	/** The ticks of foreplay a character of this nature wants before an act. */
	public static int needs(int nature) {
		return nature == EAGER ? 0 : nature == WARM ? 200 : 400;
	}

	/** The acts that want it first: mouth and body. A hand is foreplay itself, and the water acts are no matter of warmth. */
	public static boolean wanted(int position) {
		return position >= 0 && position <= 5;
	}

	/** Asked for an act with this much of it behind them: fine, or they ask for more the first time, and are rushed the second. */
	public static Answer answer(int nature, int warmth, int askedBefore) {
		if (warmth >= needs(nature)) {
			return Answer.FINE;
		}
		return askedBefore == 0 ? Answer.ASKS : Answer.RUSHED;
	}

	/** What a second of each does for a player's arousal, over what any scene does. */
	public static int gain(int position) {
		return position == KISS ? 1 : 2;
	}
}
