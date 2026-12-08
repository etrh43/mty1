package dev.golfgti.village;

/**
 * Toys and who leads, free of the game: the positions of the menu that are theirs, how a character takes each, the
 * same every time, and which acts can be turned round.
 */
public final class Toybox {
	/** The positions of the menu: who leads, a toy on them as an act of its own, a toy beside another act, a plug. */
	public static final int REVERSE = 33, TOY_ON = 34, TOY_ALONG = 35, PLUG = 36;
	public static final int FIRST_POSITION = REVERSE, KINDS = 4;

	/** The toy in use in a scene. */
	public static final int NONE = 0, VIBRATOR = 1, WAND = 2;

	/** What is worn, as bits. */
	public static final int STRAP = 1, PLUGGED = 2;

	/** What a character is asked to take: a toy used on them, a plug, the lead. */
	public static final int USED = 0, WORN = 1, LEADING = 2;

	private Toybox() {
	}

	public static boolean isPosition(int position) {
		return position >= FIRST_POSITION && position < FIRST_POSITION + KINDS;
	}

	private static int roll(int bits, int what) {
		int h = (bits * 29 + 0x6A09E667 + what * 0x3C6EF372) * 0x9E3779B1;
		h ^= h >>> 15;
		h *= 0x85EBCA6B;
		h ^= h >>> 13;
		return (h >>> 8 & 0xFFFF) % 10;
	}

	/** A toy is liked by four in ten and refused by two, a plug by two and five, the lead by three and three. */
	public static int taste(int bits, int what) {
		int roll = roll(bits, what);
		int likes = what == USED ? 4 : what == WORN ? 2 : 3;
		int mild = what == USED ? 8 : what == WORN ? 5 : 7;
		return roll < likes ? Taste.LIKES : roll < mild ? Taste.NEUTRAL : Taste.REFUSES;
	}

	/** The acts in which the two may change places: mouth, from behind, astride and lying under. */
	public static boolean reversible(int position) {
		return position == 0 || position == 2 || position == 3 || position == 4;
	}

	/** A woman who leads wears a strap-on; a man needs none. */
	public static boolean needsStrap(boolean leaderFemale) {
		return leaderFemale;
	}
}
