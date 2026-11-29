package io.github.jbtastic.borrowedwings.core;

/** Entscheidet, welche Ressource belastet wird und ob gestartet werden darf. */
public final class Resources {
	private static final Charge EMPTY = new Charge(0, 0, true);

	private Resources() {
	}

	/** Was in diesem Schritt abgebucht wird. */
	public static Charge plan(ResourceMode mode, long xpPoints, int foodLevel, ResourceLimits limits,
			double xpCost, double hungerCost) {
		boolean xp = limits.xpAvailable(xpPoints);
		boolean hunger = limits.hungerAvailable(foodLevel);
		Charge xpOnly = new Charge(xpCost, 0, false);
		Charge hungerOnly = new Charge(0, hungerCost, false);
		return switch (mode) {
			case XP -> xp ? xpOnly : EMPTY;
			case HUNGER -> hunger ? hungerOnly : EMPTY;
			case XP_THEN_HUNGER -> xp ? xpOnly : hunger ? hungerOnly : EMPTY;
			case HUNGER_THEN_XP -> hunger ? hungerOnly : xp ? xpOnly : EMPTY;
			case BOTH -> xp && hunger ? new Charge(xpCost, hungerCost, false) : EMPTY;
		};
	}

	/** Darf ein Flug gestartet werden? */
	public static boolean canStart(ResourceMode mode, long xpPoints, int foodLevel, ResourceLimits limits) {
		boolean xp = xpPoints >= limits.minStartXpPoints();
		boolean hunger = foodLevel >= limits.minStartFood();
		return switch (mode) {
			case XP -> xp;
			case HUNGER -> hunger;
			case XP_THEN_HUNGER, HUNGER_THEN_XP -> xp || hunger;
			case BOTH -> xp && hunger;
		};
	}
}
