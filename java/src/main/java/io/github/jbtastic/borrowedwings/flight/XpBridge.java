package io.github.jbtastic.borrowedwings.flight;

import io.github.jbtastic.borrowedwings.core.XpMath;
import net.minecraft.server.level.ServerPlayer;

/**
 * Reads and sets XP as an exact total number of points. Vanilla stores the progress within a
 * level as a float; we compute with integers and set level + progress from that.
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
