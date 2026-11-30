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
 * Commands change the global config. That is why this test runs in its own
 * test environment ("isolated"), i.e. not at the same time as the other gametests.
 */
public class CommandGameTest {
	private static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}

	private static int run(GameTestHelper helper, CommandSourceStack source, String command) {
		try {
			return helper.getLevel().getServer().getCommands().getDispatcher().execute(command, source);
		} catch (CommandSyntaxException e) {
			throw new AssertionError("Command failed: /" + command + ": " + e.getMessage(), e);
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
			// Mode
			run(helper, op, "borrowedwings mode HUNGER");
			helper.assertValueEqual(ConfigManager.get().mode(), ResourceMode.HUNGER, "mode");
			// Costs
			run(helper, op, "borrowedwings cost xp perSecond 3");
			helper.assertValueEqual(ConfigManager.get().costs().xp().perSecond(), 3.0, "XP cost per second");
			run(helper, op, "borrowedwings cost hunger perBlockUp 0.5");
			helper.assertValueEqual(ConfigManager.get().costs().hunger().perBlockUp(), 0.5, "hunger cost upwards");
			check(helper, fails(helper, op, "borrowedwings cost xp perSecond -1"), "negative cost rejected");
			// is saved
			String file = Files.readString(ConfigManager.file(), StandardCharsets.UTF_8);
			check(helper, file.contains("\"HUNGER\""), "config file contains the new mode");
			// Non-OPs are not allowed to do this
			check(helper, fails(helper, player.createCommandSourceStack(), "borrowedwings mode XP"), "player without OP rejected");
			// reload reads the file
			Files.writeString(ConfigManager.file(), "{\"mode\": \"BOTH\"}", StandardCharsets.UTF_8);
			run(helper, op, "borrowedwings reload");
			helper.assertValueEqual(ConfigManager.get().mode(), ResourceMode.BOTH, "mode after reload");
			// /flight for all players
			check(helper, run(helper, player.createCommandSourceStack(), "flight") > 0, "/flight works for players");
		} catch (java.io.IOException e) {
			throw new AssertionError(e);
		} finally {
			ConfigManager.set(before);
		}
		// Banning and unbanning
		run(helper, op, "borrowedwings ban bw-cmd");
		check(helper, ConfigManager.get().bannedPlayers().contains(player.getUUID()), "banned");
		helper.runAfterDelay(3, () -> {
			check(helper, !player.getAbilities().mayfly, "banned player may not fly");
			run(helper, op, "borrowedwings unban bw-cmd");
			check(helper, !ConfigManager.get().bannedPlayers().contains(player.getUUID()), "unbanned");
			helper.runAfterDelay(3, () -> {
				check(helper, player.getAbilities().mayfly, "unbanned player may fly again");
				ConfigManager.set(before);
				helper.succeed();
			});
		});
	}
}
