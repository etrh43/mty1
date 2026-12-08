package dev.golfgti.combat;

/**
 * What a plate carrier and a ballistic helmet do to a shot, as plain numbers: the share of its harm that still comes through
 * where the armour covers, and what stopping the rest costs the armour. Limbs are never covered.
 */
public final class Ballistic {
	/** Where the worn models hang on the body, in model units: the vest's cell from the neck, the helmet's from the chin. */
	public static final float WORN_BODY = -6f, WORN_HEAD = 4f;

	private Ballistic() {
	}

	/** The share of a shot's harm that reaches the body in that zone, 1 where nothing covers it. */
	public static float through(Melee.Zone zone, Shotgun.Shell shell, boolean vest, boolean helmet) {
		if (zone == Melee.Zone.TORSO && vest) {
			// A plate stops shot and a pistol bullet outright; what is felt is the blow. A slug is not stopped so much as spread.
			return switch (shell) {
				case BUCKSHOT, SAWN -> 0.2f;
				case NINE -> 0.25f;
				case MAGNUM -> 0.3f;
				// A rifle bullet is what a plate is for, and it only just is
				case FIVE_FIVE_SIX -> 0.45f;
				case SLUG, SEVEN_SIX_TWO -> 0.5f;
				case THREE_OH_EIGHT -> 0.65f;
			};
		}
		if (zone == Melee.Zone.HEAD && helmet) {
			// A helmet is a shell against fragments: it turns a pellet, slows a bullet and does little for a slug
			return switch (shell) {
				case BUCKSHOT, SAWN -> 0.35f;
				case NINE -> 0.45f;
				case MAGNUM -> 0.5f;
				case FIVE_FIVE_SIX, SEVEN_SIX_TWO -> 0.7f;
				case SLUG -> 0.75f;
				case THREE_OH_EIGHT -> 0.9f;
			};
		}
		return 1f;
	}

	/** The wear on the armour for the harm it kept off: one point for every four, and never none. */
	public static int wear(float stopped) {
		return stopped <= 0f ? 0 : Math.max(1, Math.round(stopped / 4f));
	}
}
