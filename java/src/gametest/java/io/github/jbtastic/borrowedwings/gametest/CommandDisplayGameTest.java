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
 * Units and command output: argument names carry the unit, messages carry the unit,
 * commands without a value show the current value + default and change nothing.
 * Separate test environment because the config is read and briefly changed.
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
			check(helper, result > 0, "/" + command + " succeeds");
		} catch (CommandSyntaxException e) {
			throw new AssertionError("Command failed: /" + command + ": " + e.getMessage(), e);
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

			// Arguments are named after their unit
			String usage = String.join("\n", dispatcher.getAllUsage(dispatcher.getRoot().getChild("borrowedwings"), op, false));
			check(helper, usage.contains("<xpPoints>"), "Argument <xpPoints> in: " + usage);
			check(helper, usage.contains("<exhaustion>"), "Argument <exhaustion> in: " + usage);
			check(helper, !usage.contains("<value>"), "no <value> anymore");

			// Without a value: show, change nothing
			String all = run(helper, "borrowedwings cost");
			check(helper, all.contains("XP points") && all.contains("exhaustion"), "overview with units: " + all);
			String hunger = run(helper, "borrowedwings cost hunger");
			check(helper, hunger.contains("4.0") && hunger.contains("half a drumstick"), "hunger explanation: " + hunger);
			check(helper, hunger.contains("0.3") && hunger.contains("default"), "current + default: " + hunger);
			String single = run(helper, "borrowedwings cost xp perSecond");
			check(helper, single.contains("1.5 XP points") && single.contains("default"), "single value: " + single);
			String mode = run(helper, "borrowedwings mode");
			check(helper, mode.contains("XP") && mode.contains("HUNGER_THEN_XP") && mode.contains("default"),
					"mode with allowed values: " + mode);
			String noBans = run(helper, "borrowedwings bans");
			check(helper, !noBans.isBlank(), "ban list (empty) is shown");
			helper.assertValueEqual(ConfigManager.get(), ModConfig.DEFAULT, "showing does not change the config");

			// Setting: message with unit
			String setXp = run(helper, "borrowedwings cost xp perSecond 2");
			check(helper, setXp.contains("2 XP points"), "XP message with unit: " + setXp);
			String setHunger = run(helper, "borrowedwings cost hunger perBlockUp 0.15");
			check(helper, setHunger.contains("0.15 exhaustion") && setHunger.contains("0.04"),
					"hunger message with unit and drumsticks: " + setHunger);

			// Ban list shows names
			ServerPlayer player = TestPlayers.survival(helper, "bw-bans");
			run(helper, "borrowedwings ban bw-bans");
			String bans = run(helper, "borrowedwings bans");
			check(helper, bans.contains("bw-bans"), "ban list names the player: " + bans);
			helper.succeed();
		} finally {
			ConfigManager.set(before);
		}
	}
}
