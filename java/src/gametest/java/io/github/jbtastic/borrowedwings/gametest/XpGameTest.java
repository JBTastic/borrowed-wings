package io.github.jbtastic.borrowedwings.gametest;

import io.github.jbtastic.borrowedwings.core.XpMath;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;

public class XpGameTest {
	/**
	 * Prueft, dass unsere XP-Formel genau zur Vanilla-Logik passt.
	 * Verglichen wird die ganzzahlige Groesse "Punkte bis zum naechsten Level";
	 * Vanilla speichert den Fortschritt innerhalb eines Levels als float, dort
	 * entstehen beim Aufaddieren Rundungsfehler (394 Punkte ergeben Level 16 statt 17).
	 */
	@GameTest
	public void coreFormulaMatchesVanilla(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel();
		for (int level = 0; level <= 100; level++) {
			player.setExperienceLevels(level);
			helper.assertValueEqual(player.getXpNeededForNextLevel(), XpMath.pointsForNextLevel(level),
					"Punkte bis zum naechsten Level auf Level " + level);
		}
		helper.succeed();
	}
}
