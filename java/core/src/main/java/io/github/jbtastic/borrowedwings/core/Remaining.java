package io.github.jbtastic.borrowedwings.core;

/** Remaining flight time calculation. */
public final class Remaining {
	/** Vanilla: 4.0 exhaustion = 1 saturation or hunger point. */
	private static final double EXHAUSTION_PER_POINT = 4.0;

	private Remaining() {
	}

	/** Exhaustion that can still be used up before reaching the floor. */
	public static double hungerAvailable(int food, float saturation, float exhaustion, int floor) {
		if (food <= floor) {
			return 0.0;
		}
		double available = EXHAUSTION_PER_POINT * ((double) saturation + food - floor) - exhaustion;
		return Math.max(0.0, available);
	}

	/** Estimated remaining flight time in seconds. */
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
