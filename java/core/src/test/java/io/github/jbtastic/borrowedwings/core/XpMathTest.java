package io.github.jbtastic.borrowedwings.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class XpMathTest {
	@Test
	void pointsForNextLevelMatchesVanilla() {
		assertEquals(7, XpMath.pointsForNextLevel(0));
		assertEquals(35, XpMath.pointsForNextLevel(14));
		assertEquals(37, XpMath.pointsForNextLevel(15));
		assertEquals(42, XpMath.pointsForNextLevel(16));
		assertEquals(107, XpMath.pointsForNextLevel(29));
		assertEquals(112, XpMath.pointsForNextLevel(30));
		assertEquals(121, XpMath.pointsForNextLevel(31));
	}

	@Test
	void totalPointsKnownValues() {
		assertEquals(0, XpMath.totalPointsForLevel(0));
		assertEquals(160, XpMath.totalPointsForLevel(10));
		assertEquals(1395, XpMath.totalPointsForLevel(30));
		assertEquals(5345, XpMath.totalPointsForLevel(50));
	}

	@Test
	void totalIsSumOfSteps() {
		long sum = 0;
		for (int level = 0; level <= 200; level++) {
			assertEquals(sum, XpMath.totalPointsForLevel(level), "level " + level);
			sum += XpMath.pointsForNextLevel(level);
		}
	}

	@Test
	void negativeLevelRejected() {
		assertThrows(IllegalArgumentException.class, () -> XpMath.pointsForNextLevel(-1));
		assertThrows(IllegalArgumentException.class, () -> XpMath.totalPointsForLevel(-1));
	}
}
