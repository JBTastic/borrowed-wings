package io.github.jbtastic.borrowedwings.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.DynamicCommandExceptionType;
import io.github.jbtastic.borrowedwings.config.ConfigEdits;
import io.github.jbtastic.borrowedwings.config.ConfigManager;
import io.github.jbtastic.borrowedwings.core.HudText;
import io.github.jbtastic.borrowedwings.core.ModConfig;
import io.github.jbtastic.borrowedwings.core.ResourceMode;
import io.github.jbtastic.borrowedwings.flight.FlightController;
import java.util.Arrays;
import java.util.List;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * {@code /flight}: eigener Status (alle Spieler).
 * {@code /borrowedwings ...}: Verwaltung (OP-Level 2): Modus, Kosten, Sperren, Config neu laden.
 */
public final class FlightCommands {
	private static final DynamicCommandExceptionType UNKNOWN_MODE = new DynamicCommandExceptionType(
			mode -> Component.translatableWithFallback("command.borrowed_wings.unknown_mode",
					"Unknown mode: %s", mode));

	private FlightCommands() {
	}

	public static void register() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> register(dispatcher));
	}

	private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("flight").executes(FlightCommands::status));

		LiteralArgumentBuilder<CommandSourceStack> cost = Commands.literal("cost");
		for (ConfigEdits.Resource resource : ConfigEdits.Resource.values()) {
			LiteralArgumentBuilder<CommandSourceStack> res = Commands.literal(resource.name().toLowerCase());
			for (ConfigEdits.CostField field : ConfigEdits.CostField.values()) {
				res.then(Commands.literal(field.key).then(Commands.argument("value", DoubleArgumentType.doubleArg(0, 1000))
						.executes(ctx -> setCost(ctx, resource, field))));
			}
			cost.then(res);
		}

		dispatcher.register(Commands.literal("borrowedwings")
				.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
				.then(Commands.literal("reload").executes(FlightCommands::reload))
				.then(Commands.literal("mode").then(Commands.argument("mode", StringArgumentType.word())
						.suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
								Arrays.stream(ResourceMode.values()).map(Enum::name), builder))
						.executes(FlightCommands::setMode)))
				.then(cost)
				.then(Commands.literal("ban").then(Commands.argument("player", EntityArgument.player())
						.executes(ctx -> setBanned(ctx, true))))
				.then(Commands.literal("unban").then(Commands.argument("player", EntityArgument.player())
						.executes(ctx -> setBanned(ctx, false)))));
	}

	private static int status(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		ModConfig c = ConfigManager.get();
		boolean banned = c.bannedPlayers().contains(player.getUUID());
		double hover = FlightController.hoverSeconds(player);
		ctx.getSource().sendSuccess(() -> Component.translatableWithFallback("command.borrowed_wings.status",
				"Borrowed Wings: mode %s, phase %s, hover time left %s%s",
				c.mode().name(), FlightController.phaseOf(player).name(), HudText.format(hover),
				banned ? " (banned)" : ""), false);
		return 1;
	}

	private static int reload(CommandContext<CommandSourceStack> ctx) {
		List<String> warnings = ConfigManager.load();
		ctx.getSource().sendSuccess(() -> Component.translatableWithFallback("command.borrowed_wings.reloaded",
				"Borrowed Wings config reloaded (%s warnings, see log)", warnings.size()), true);
		return 1;
	}

	private static int setMode(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		String raw = StringArgumentType.getString(ctx, "mode");
		ResourceMode mode;
		try {
			mode = ResourceMode.valueOf(raw.toUpperCase());
		} catch (IllegalArgumentException e) {
			throw UNKNOWN_MODE.create(raw);
		}
		ConfigManager.set(ConfigEdits.withMode(ConfigManager.get(), mode));
		ctx.getSource().sendSuccess(() -> Component.translatableWithFallback("command.borrowed_wings.mode_set",
				"Flight now costs: %s", mode.name()), true);
		return 1;
	}

	private static int setCost(CommandContext<CommandSourceStack> ctx, ConfigEdits.Resource resource,
			ConfigEdits.CostField field) {
		double value = DoubleArgumentType.getDouble(ctx, "value");
		ConfigManager.set(ConfigEdits.withCost(ConfigManager.get(), resource, field, value));
		ctx.getSource().sendSuccess(() -> Component.translatableWithFallback("command.borrowed_wings.cost_set",
				"Cost %s.%s set to %s", resource.name().toLowerCase(), field.key, value), true);
		return 1;
	}

	private static int setBanned(CommandContext<CommandSourceStack> ctx, boolean banned) throws CommandSyntaxException {
		ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
		ConfigManager.set(ConfigEdits.withBanned(ConfigManager.get(), target.getUUID(), banned));
		String name = target.getGameProfile().name();
		ctx.getSource().sendSuccess(() -> banned
				? Component.translatableWithFallback("command.borrowed_wings.banned", "%s may no longer fly", name)
				: Component.translatableWithFallback("command.borrowed_wings.unbanned", "%s may fly again", name), true);
		return 1;
	}
}
