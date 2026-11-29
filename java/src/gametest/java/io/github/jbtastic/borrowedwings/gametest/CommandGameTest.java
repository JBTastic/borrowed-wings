package io.github.jbtastic.borrowedwings.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.jbtastic.borrowedwings.config.ConfigManager;
import io.github.jbtastic.borrowedwings.core.ModConfig;
import io.github.jbtastic.borrowedwings.core.ResourceMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Befehle aendern die globale Config. Deshalb laeuft dieser Test in einer eigenen
 * Test-Umgebung ("isolated"), also nicht gleichzeitig mit den anderen Gametests.
 */
public class CommandGameTest {
	private static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}

	private static int run(GameTestHelper helper, CommandSourceStack source, String command) {
		try {
			return helper.getLevel().getServer().getCommands().getDispatcher().execute(command, source);
		} catch (CommandSyntaxException e) {
			throw new AssertionError("Befehl fehlgeschlagen: /" + command + ": " + e.getMessage(), e);
		}
	}

	private static boolean fails(GameTestHelper helper, CommandSourceStack source, String command) {
		try {
			helper.getLevel().getServer().getCommands().getDispatcher().execute(command, source);
			return false;
		} catch (CommandSyntaxException e) {
			return true;
		}
	}

	@GameTest(environment = "borrowed_wings_test:isolated", maxTicks = 100)
	public void adminCommands(GameTestHelper helper) {
		CommandSourceStack op = helper.getLevel().getServer().createCommandSourceStack();
		ServerPlayer player = TestPlayers.survival(helper, "bw-cmd");
		TestPlayers.setTotalXp(player, 1395);
		ModConfig before = ConfigManager.get();
		try {
			// Modus
			run(helper, op, "borrowedwings mode HUNGER");
			helper.assertValueEqual(ConfigManager.get().mode(), ResourceMode.HUNGER, "Modus");
			// Kosten
			run(helper, op, "borrowedwings cost xp perSecond 3");
			helper.assertValueEqual(ConfigManager.get().costs().xp().perSecond(), 3.0, "XP-Kosten pro Sekunde");
			run(helper, op, "borrowedwings cost hunger perBlockUp 0.5");
			helper.assertValueEqual(ConfigManager.get().costs().hunger().perBlockUp(), 0.5, "Hunger-Kosten aufwaerts");
			check(helper, fails(helper, op, "borrowedwings cost xp perSecond -1"), "negative Kosten abgelehnt");
			// wird gespeichert
			String file = Files.readString(ConfigManager.file(), StandardCharsets.UTF_8);
			check(helper, file.contains("\"HUNGER\""), "Config-Datei enthaelt den neuen Modus");
			// Nicht-OPs duerfen das nicht
			check(helper, fails(helper, player.createCommandSourceStack(), "borrowedwings mode XP"), "Spieler ohne OP abgelehnt");
			// reload liest die Datei
			Files.writeString(ConfigManager.file(), "{\"mode\": \"BOTH\"}", StandardCharsets.UTF_8);
			run(helper, op, "borrowedwings reload");
			helper.assertValueEqual(ConfigManager.get().mode(), ResourceMode.BOTH, "Modus nach reload");
			// /flight fuer alle Spieler
			check(helper, run(helper, player.createCommandSourceStack(), "flight") > 0, "/flight funktioniert fuer Spieler");
		} catch (java.io.IOException e) {
			throw new AssertionError(e);
		} finally {
			ConfigManager.set(before);
		}
		// Sperren und Entsperren
		run(helper, op, "borrowedwings ban bw-cmd");
		check(helper, ConfigManager.get().bannedPlayers().contains(player.getUUID()), "gesperrt");
		helper.runAfterDelay(3, () -> {
			check(helper, !player.getAbilities().mayfly, "gesperrter Spieler darf nicht fliegen");
			run(helper, op, "borrowedwings unban bw-cmd");
			check(helper, !ConfigManager.get().bannedPlayers().contains(player.getUUID()), "entsperrt");
			helper.runAfterDelay(3, () -> {
				check(helper, player.getAbilities().mayfly, "entsperrter Spieler darf wieder fliegen");
				ConfigManager.set(before);
				helper.succeed();
			});
		});
	}
}
