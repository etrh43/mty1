package dev.golfgti.village;

/** A woman alone at home who is watched, free of the game: how likely she is to notice in a second, and what she makes of it. */
public final class Peeking {
	/** How far off she can be watched from, and how near another must be for her not to be alone. */
	public static final double SIGHT = 14.0, COMPANY = 6.0;

	public enum Taken { WELCOME, CAUGHT }

	private Peeking() {
	}

	/** The chance in a hundred that she notices in a second: crouched and far off it is small, upright and near it is not. */
	public static int noticeChance(double distance, boolean sneaking) {
		if (distance > SIGHT) {
			return 0;
		}
		if (sneaking) {
			return distance > 4.0 ? 2 : 12;
		}
		return distance > 6.0 ? 10 : 35;
	}

	/** A lover or a partner is welcome to look; anyone else is a peeping Tom. */
	public static Taken taken(int level, boolean partner) {
		return partner || level >= Bond.LOVER ? Taken.WELCOME : Taken.CAUGHT;
	}

	/** Whether one looking along a direction has a point before them: within about forty degrees of it. */
	public static boolean facing(double lookX, double lookY, double lookZ, double toX, double toY, double toZ) {
		double length = Math.sqrt(toX * toX + toY * toY + toZ * toZ);
		if (length < 1.0e-6) {
			return true;
		}
		return (lookX * toX + lookY * toY + lookZ * toZ) / length > 0.76;
	}
}
