package io.github.jbtastic.borrowedwings.core;

/**
 * Mindestwerte zum Starten und Untergrenze fuer Hunger.
 *
 * @param minStartXpPoints XP-Punkte, die man zum Starten mindestens braucht (&gt;= 1)
 * @param minStartFood     Hungerwert zum Starten (0..20, muss ueber {@code foodFloor} liegen)
 * @param foodFloor        bei diesem Hungerwert oder darunter gilt Hunger als leer (0..20)
 */
public record ResourceLimits(long minStartXpPoints, int minStartFood, int foodFloor) {
	public static final int MAX_FOOD = 20;

	/** 7 Punkte = 1 Level; Hunger 8 zum Starten; ab 6 kann man auch in Vanilla nicht sprinten. */
	public static final ResourceLimits DEFAULT = new ResourceLimits(7, 8, 6);

	public ResourceLimits {
		if (minStartXpPoints < 1) {
			throw new IllegalArgumentException("minStartXpPoints muss >= 1 sein: " + minStartXpPoints);
		}
		if (foodFloor < 0 || foodFloor > MAX_FOOD) {
			throw new IllegalArgumentException("foodFloor muss 0..20 sein: " + foodFloor);
		}
		if (minStartFood > MAX_FOOD || minStartFood <= foodFloor) {
			throw new IllegalArgumentException(
					"minStartFood muss ueber foodFloor und <= 20 sein: " + minStartFood + " (foodFloor " + foodFloor + ")");
		}
	}

	boolean xpAvailable(long xpPoints) {
		return xpPoints > 0;
	}

	boolean hungerAvailable(int foodLevel) {
		return foodLevel > foodFloor;
	}
}
