package io.github.jbtastic.borrowedwings.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.jbtastic.borrowedwings.config.ConfigManager;
import io.github.jbtastic.borrowedwings.core.ModConfig;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Einheiten und Anzeige der Befehle: Argumentnamen mit Einheit, Meldungen mit Einheit,
 * Befehle ohne Wert zeigen aktuellen Stand + Standard und aendern nichts.
 * Eigene Test-Umgebung, weil die Config gelesen und kurz geaendert wird.
 */
public class CommandDisplayGameTest {
	private static final class Collector implements CommandSource {
		final List<String> lines = new ArrayList<>();

		@Override
		public void sendSystemMessage(Component message) {
			lines.add(message.getString());
		}

		@Override
		public boolean acceptsSuccess() {
			return true;
		}

		@Override
		public boolean acceptsFailure() {
			return true;
		}

		@Override
		public boolean shouldInformAdmins() {
			return false;
		}

		String text() {
			return String.join("\n", lines);
		}
	}

	private static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}

	private static String run(GameTestHelper helper, String command) {
		Collector out = new Collector();
		CommandSourceStack source = helper.getLevel().getServer().createCommandSourceStack().withSource(out);
		try {
			int result = helper.getLevel().getServer().getCommands().getDispatcher().execute(command, source);
			check(helper, result > 0, "/" + command + " erfolgreich");
		} catch (CommandSyntaxException e) {
			throw new AssertionError("Befehl fehlgeschlagen: /" + command + ": " + e.getMessage(), e);
		}
		return out.text();
	}

	@GameTest(environment = "borrowed_wings_test:isolated_display", maxTicks = 100)
	public void unitsAndCurrentValues(GameTestHelper helper) {
		ModConfig before = ConfigManager.get();
		try {
			ConfigManager.set(ModConfig.DEFAULT);
			CommandSourceStack op = helper.getLevel().getServer().createCommandSourceStack();
			var dispatcher = helper.getLevel().getServer().getCommands().getDispatcher();

			// Argumente heissen nach ihrer Einheit
			String usage = String.join("\n", dispatcher.getAllUsage(dispatcher.getRoot().getChild("borrowedwings"), op, false));
			check(helper, usage.contains("<xpPoints>"), "Argument <xpPoints> in: " + usage);
			check(helper, usage.contains("<exhaustion>"), "Argument <exhaustion> in: " + usage);
			check(helper, !usage.contains("<value>"), "kein <value> mehr");

			// Ohne Wert: anzeigen, nichts aendern
			String all = run(helper, "borrowedwings cost");
			check(helper, all.contains("XP points") && all.contains("exhaustion"), "Uebersicht mit Einheiten: " + all);
			String hunger = run(helper, "borrowedwings cost hunger");
			check(helper, hunger.contains("4.0") && hunger.contains("half a drumstick"), "Hunger-Erklaerung: " + hunger);
			check(helper, hunger.contains("0.3") && hunger.contains("default"), "aktuell + Standard: " + hunger);
			String single = run(helper, "borrowedwings cost xp perSecond");
			check(helper, single.contains("1.5 XP points") && single.contains("default"), "Einzelwert: " + single);
			String mode = run(helper, "borrowedwings mode");
			check(helper, mode.contains("XP") && mode.contains("HUNGER_THEN_XP") && mode.contains("default"),
					"Modus mit erlaubten Werten: " + mode);
			String noBans = run(helper, "borrowedwings bans");
			check(helper, !noBans.isBlank(), "Sperrliste (leer) wird angezeigt");
			helper.assertValueEqual(ConfigManager.get(), ModConfig.DEFAULT, "Anzeigen aendert die Config nicht");

			// Setzen: Meldung mit Einheit
			String setXp = run(helper, "borrowedwings cost xp perSecond 2");
			check(helper, setXp.contains("2 XP points"), "XP-Meldung mit Einheit: " + setXp);
			String setHunger = run(helper, "borrowedwings cost hunger perBlockUp 0.15");
			check(helper, setHunger.contains("0.15 exhaustion") && setHunger.contains("0.04"),
					"Hunger-Meldung mit Einheit und Hungerkeulen: " + setHunger);

			// Sperrliste zeigt Namen
			ServerPlayer player = TestPlayers.survival(helper, "bw-bans");
			run(helper, "borrowedwings ban bw-bans");
			String bans = run(helper, "borrowedwings bans");
			check(helper, bans.contains("bw-bans"), "Sperrliste nennt den Spieler: " + bans);
			helper.succeed();
		} finally {
			ConfigManager.set(before);
		}
	}
}
