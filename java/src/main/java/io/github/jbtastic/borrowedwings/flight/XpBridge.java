package io.github.jbtastic.borrowedwings.flight;

import io.github.jbtastic.borrowedwings.core.XpMath;
import net.minecraft.server.level.ServerPlayer;

/**
 * Liest und setzt XP als exakte Gesamtpunktzahl. Vanilla speichert den Fortschritt im Level
 * als float; wir rechnen ganzzahlig und setzen Level + Fortschritt daraus neu.
 */
final class XpBridge {
	private XpBridge() {
	}

	static long totalPoints(ServerPlayer player) {
		int level = Math.max(0, player.experienceLevel);
		long into = Math.round(player.experienceProgress * player.getXpNeededForNextLevel());
		return XpMath.totalPointsForLevel(level) + Math.max(0, into);
	}

	static void setTotalPoints(ServerPlayer player, long before, long after) {
		player.setExperienceLevels(XpMath.levelForTotalPoints(after));
		player.setExperiencePoints((int) XpMath.pointsIntoLevel(after));
		player.totalExperience = (int) Math.max(0, player.totalExperience - (before - after));
	}
}
