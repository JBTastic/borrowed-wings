package io.github.jbtastic.borrowedwings.core;

/** Restflugzeit-Berechnung. */
public final class Remaining {
	/** Vanilla: 4,0 Erschoepfung = 1 Saettigungs- bzw. Hungerpunkt. */
	private static final double EXHAUSTION_PER_POINT = 4.0;

	private Remaining() {
	}

	/** Erschoepfung, die bis zur Untergrenze noch verbraucht werden kann. */
	public static double hungerAvailable(int food, float saturation, float exhaustion, int floor) {
		if (food <= floor) {
			return 0.0;
		}
		double available = EXHAUSTION_PER_POINT * ((double) saturation + food - floor) - exhaustion;
		return Math.max(0.0, available);
	}

	/** Geschaetzte Restflugzeit in Sekunden. */
	public static double seconds(ResourceMode mode, double xpAvailable, double hungerAvailable, double xpRate,
			double hungerRate) {
		double xp = time(xpAvailable, xpRate);
		double hunger = time(hungerAvailable, hungerRate);
		return switch (mode) {
			case XP -> xp;
			case HUNGER -> hunger;
			case XP_THEN_HUNGER, HUNGER_THEN_XP -> xp + hunger;
			case BOTH -> Math.min(xp, hunger);
		};
	}

	private static double time(double available, double ratePerSecond) {
		if (available <= 0) {
			return 0.0;
		}
		if (ratePerSecond <= 0) {
			return Double.POSITIVE_INFINITY;
		}
		return available / ratePerSecond;
	}
}
