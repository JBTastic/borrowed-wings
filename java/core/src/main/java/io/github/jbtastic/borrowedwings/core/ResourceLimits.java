package io.github.jbtastic.borrowedwings.core;

/**
 * Minimum values for starting and the floor for hunger.
 *
 * @param minStartXpPoints minimum XP points needed to start (&gt;= 1)
 * @param minStartFood     food level needed to start (0..20, must be above {@code foodFloor})
 * @param foodFloor        at this food level or below, hunger counts as empty (0..20)
 */
public record ResourceLimits(long minStartXpPoints, int minStartFood, int foodFloor) {
	public static final int MAX_FOOD = 20;

	/** 7 points = 1 level; food 8 to start; at 6 or below you cannot sprint in vanilla either. */
	public static final ResourceLimits DEFAULT = new ResourceLimits(7, 8, 6);

	public ResourceLimits {
		if (minStartXpPoints < 1) {
			throw new IllegalArgumentException("minStartXpPoints must be >= 1: " + minStartXpPoints);
		}
		if (foodFloor < 0 || foodFloor > MAX_FOOD) {
			throw new IllegalArgumentException("foodFloor must be 0..20: " + foodFloor);
		}
		if (minStartFood > MAX_FOOD || minStartFood <= foodFloor) {
			throw new IllegalArgumentException(
					"minStartFood must be above foodFloor and <= 20: " + minStartFood + " (foodFloor " + foodFloor + ")");
		}
	}

	boolean xpAvailable(long xpPoints) {
		return xpPoints > 0;
	}

	boolean hungerAvailable(int foodLevel) {
		return foodLevel > foodFloor;
	}
}
