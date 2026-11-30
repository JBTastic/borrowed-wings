package io.github.jbtastic.borrowedwings.gametest;

import io.github.jbtastic.borrowedwings.core.XpMath;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

public class XpGameTest {
	/**
	 * Checks that our XP formula matches the vanilla logic exactly.
	 * The integer quantity "points to the next level" is compared;
	 * vanilla stores the progress within a level as a float, which accumulates
	 * rounding errors when adding up (394 points give level 16 instead of 17).
	 */
	@GameTest
	public void coreFormulaMatchesVanilla(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		for (int level = 0; level <= 100; level++) {
			player.setExperienceLevels(level);
			helper.assertValueEqual(player.getXpNeededForNextLevel(), XpMath.pointsForNextLevel(level),
					"points to the next level on level " + level);
		}
		helper.succeed();
	}
}
