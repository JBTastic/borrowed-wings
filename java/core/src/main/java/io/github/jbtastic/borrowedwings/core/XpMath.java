package io.github.jbtastic.borrowedwings.core;

/**
 * Vanilla-XP-Formeln (Minecraft 26.3), ohne Minecraft-Abhaengigkeit.
 */
public final class XpMath {
	private XpMath() {
	}

	/** XP-Punkte, die man auf Level {@code level} braucht, um Level {@code level + 1} zu erreichen. */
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

	/** Gesamte XP-Punkte, die man fuer Level {@code level} (mit leerem Balken) gesammelt haben muss. */
	public static long totalPointsForLevel(int level) {
		if (level < 0) {
			throw new IllegalArgumentException("level < 0: " + level);
		}
		long l = level;
		if (level <= 16) {
			return l * l + 6 * l;
		}
		if (level <= 31) {
			// 2.5 L^2 - 40.5 L + 360, ganzzahlig gerechnet
			return (5 * l * l - 81 * l + 720) / 2;
		}
		// 4.5 L^2 - 162.5 L + 2220
		return (9 * l * l - 325 * l + 4440) / 2;
	}

	/** Level fuer eine Gesamtpunktzahl. */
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

	/** Punkte innerhalb des aktuellen Levels fuer eine Gesamtpunktzahl. */
	public static long pointsIntoLevel(long total) {
		return total - totalPointsForLevel(levelForTotalPoints(total));
	}
}
