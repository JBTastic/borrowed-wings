package io.github.jbtastic.borrowedwings.core;

/**
 * Vanilla XP formulas (Minecraft 26.3), without a Minecraft dependency.
 */
public final class XpMath {
	private XpMath() {
	}

	/** XP points needed on level {@code level} to reach level {@code level + 1}. */
	public static int pointsForNextLevel(int level) {
		if (level < 0) {
			throw new IllegalArgumentException("level < 0: " + level);
		}
		if (level >= 30) {
			return 112 + (level - 30) * 9;
		}
		if (level >= 15) {
			return 37 + (level - 15) * 5;
		}
		return 7 + level * 2;
	}

	/** Total XP points needed for level {@code level} (with an empty bar). */
	public static long totalPointsForLevel(int level) {
		if (level < 0) {
			throw new IllegalArgumentException("level < 0: " + level);
		}
		long l = level;
		if (level <= 16) {
			return l * l + 6 * l;
		}
		if (level <= 31) {
			// 2.5 L^2 - 40.5 L + 360, computed with integers
			return (5 * l * l - 81 * l + 720) / 2;
		}
		// 4.5 L^2 - 162.5 L + 2220
		return (9 * l * l - 325 * l + 4440) / 2;
	}

	/** Level for a total number of points. */
	public static int levelForTotalPoints(long total) {
		if (total < 0) {
			throw new IllegalArgumentException("total < 0: " + total);
		}
		int level = 0;
		long reached = 0;
		while (reached + pointsForNextLevel(level) <= total) {
			reached += pointsForNextLevel(level);
			level++;
		}
		return level;
	}

	/** Points within the current level for a total number of points. */
	public static long pointsIntoLevel(long total) {
		return total - totalPointsForLevel(levelForTotalPoints(total));
	}
}
