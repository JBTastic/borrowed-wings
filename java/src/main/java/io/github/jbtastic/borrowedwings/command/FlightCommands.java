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
import io.github.jbtastic.borrowedwings.network.OpenConfigPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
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
 * {@code /borrowedwings menu}: Config-Oberflaeche oeffnen (alle Spieler, Client-Mod noetig).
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

		LiteralArgumentBuilder<CommandSourceStack> cost = Commands.literal("cost").executes(ctx -> showCosts(ctx, null));
		for (ConfigEdits.Resource resource : ConfigEdits.Resource.values()) {
			LiteralArgumentBuilder<CommandSourceStack> res = Commands.literal(resource.name().toLowerCase())
					.executes(ctx -> showCosts(ctx, resource));
			String unitArg = resource == ConfigEdits.Resource.XP ? "xpPoints" : "exhaustion";
			for (ConfigEdits.CostField field : ConfigEdits.CostField.values()) {
				res.then(Commands.literal(field.key)
						.executes(ctx -> showCost(ctx, resource, field))
						.then(Commands.argument(unitArg, DoubleArgumentType.doubleArg(0, 1000))
								.executes(ctx -> setCost(ctx, resource, field, DoubleArgumentType.getDouble(ctx, unitArg)))));
			}
			cost.then(res);
		}

		dispatcher.register(Commands.literal("borrowedwings")
				// fuer alle Spieler: Config-Oberflaeche oeffnen (der Client oeffnet sie)
				.then(Commands.literal("menu").executes(FlightCommands::openMenu))
				// Verwaltung nur fuer OPs
				.then(Commands.literal("reload").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(FlightCommands::reload))
				.then(Commands.literal("mode").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(FlightCommands::showMode)
						.then(Commands.argument("mode", StringArgumentType.word())
								.suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
										Arrays.stream(ResourceMode.values()).map(Enum::name), builder))
								.executes(FlightCommands::setMode)))
				.then(cost.requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)))
				.then(Commands.literal("ban").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.argument("player", EntityArgument.player())
						.executes(ctx -> setBanned(ctx, true))))
				.then(Commands.literal("unban").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).then(Commands.argument("player", EntityArgument.player())
						.executes(ctx -> setBanned(ctx, false))))
				.then(Commands.literal("bans").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)).executes(FlightCommands::showBans)));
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

	private static int openMenu(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
		ServerPlayer player = ctx.getSource().getPlayerOrException();
		if (!ServerPlayNetworking.canSend(player, OpenConfigPayload.TYPE)) {
			ctx.getSource().sendFailure(Component.translatableWithFallback("command.borrowed_wings.menu_needs_mod",
					"The config menu needs Borrowed Wings on your client"));
			return 0;
		}
		ServerPlayNetworking.send(player, OpenConfigPayload.INSTANCE);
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

	private static Component fieldName(ConfigEdits.CostField field) {
		return Component.translatableWithFallback("command.borrowed_wings.field." + field.key, switch (field) {
			case PER_SECOND -> "per second";
			case PER_BLOCK_HORIZONTAL -> "per block sideways";
			case PER_BLOCK_UP -> "per block upwards";
		});
	}

	/** Betrag mit Einheit, z. B. "2 XP points" oder "0.15 exhaustion (= 0.04 half drumsticks)". */
	private static Component amount(CommandSourceStack source, ConfigEdits.Resource resource, double value) {
		if (resource == ConfigEdits.Resource.XP) {
			return Component.translatableWithFallback("command.borrowed_wings.unit.xp", "%s XP points",
					Units.format(source, value));
		}
		return Component.translatableWithFallback("command.borrowed_wings.unit.exhaustion",
				"%s exhaustion (= %s half drumsticks)", Units.format(source, value),
				Units.format(source, value / Units.EXHAUSTION_PER_HALF_DRUMSTICK));
	}

	private static double value(ModConfig c, ConfigEdits.Resource resource, ConfigEdits.CostField field) {
		var costs = resource == ConfigEdits.Resource.XP ? c.costs().xp() : c.costs().hunger();
		return switch (field) {
			case PER_SECOND -> costs.perSecond();
			case PER_BLOCK_HORIZONTAL -> costs.perBlockHorizontal();
			case PER_BLOCK_UP -> costs.perBlockUp();
		};
	}

	private static Component header(ConfigEdits.Resource resource) {
		return resource == ConfigEdits.Resource.XP
				? Component.translatableWithFallback("command.borrowed_wings.cost_header.xp",
						"XP costs (experience points; level 1 = 7 points, higher levels need more):")
				: Component.translatableWithFallback("command.borrowed_wings.cost_header.hunger",
						"Hunger costs (exhaustion like vanilla: 4.0 = 1 saturation point or half a drumstick; sprinting costs 0.1 per block):");
	}

	private static Component line(CommandSourceStack source, ConfigEdits.Resource resource, ConfigEdits.CostField field) {
		return Component.translatableWithFallback("command.borrowed_wings.cost_line", "  %s: %s (default %s)",
				fieldName(field), amount(source, resource, value(ConfigManager.get(), resource, field)),
				amount(source, resource, value(ModConfig.DEFAULT, resource, field)));
	}

	/** Ohne Wert: aktuelle Kosten + Standard, fuer eine oder beide Ressourcen. */
	private static int showCosts(CommandContext<CommandSourceStack> ctx, ConfigEdits.Resource only) {
		CommandSourceStack source = ctx.getSource();
		for (ConfigEdits.Resource resource : ConfigEdits.Resource.values()) {
			if (only != null && resource != only) {
				continue;
			}
			source.sendSuccess(() -> header(resource), false);
			for (ConfigEdits.CostField field : ConfigEdits.CostField.values()) {
				source.sendSuccess(() -> line(source, resource, field), false);
			}
		}
		source.sendSuccess(() -> Component.translatableWithFallback("command.borrowed_wings.cost_usage",
				"Change: /borrowedwings cost xp <field> <xpPoints> or /borrowedwings cost hunger <field> <exhaustion>"), false);
		return 1;
	}

	private static int showCost(CommandContext<CommandSourceStack> ctx, ConfigEdits.Resource resource,
			ConfigEdits.CostField field) {
		CommandSourceStack source = ctx.getSource();
		source.sendSuccess(() -> header(resource), false);
		source.sendSuccess(() -> line(source, resource, field), false);
		return 1;
	}

	private static int setCost(CommandContext<CommandSourceStack> ctx, ConfigEdits.Resource resource,
			ConfigEdits.CostField field, double value) {
		ConfigManager.set(ConfigEdits.withCost(ConfigManager.get(), resource, field, value));
		CommandSourceStack source = ctx.getSource();
		String key = "command.borrowed_wings.cost_set." + resource.name().toLowerCase();
		String fallback = resource == ConfigEdits.Resource.XP ? "XP cost %s: %s" : "Hunger cost %s: %s";
		source.sendSuccess(() -> Component.translatableWithFallback(key, fallback, fieldName(field),
				amount(source, resource, value)), true);
		return 1;
	}

	private static int showMode(CommandContext<CommandSourceStack> ctx) {
		String allowed = String.join(", ", Arrays.stream(ResourceMode.values()).map(Enum::name).toList());
		ctx.getSource().sendSuccess(() -> Component.translatableWithFallback("command.borrowed_wings.mode_show",
				"Mode: %s (default %s). Allowed: %s", ConfigManager.get().mode().name(),
				ModConfig.DEFAULT.mode().name(), allowed), false);
		return 1;
	}

	private static int showBans(CommandContext<CommandSourceStack> ctx) {
		List<java.util.UUID> banned = ConfigManager.get().bannedPlayers();
		if (banned.isEmpty()) {
			ctx.getSource().sendSuccess(() -> Component.translatableWithFallback("command.borrowed_wings.bans_none",
					"Nobody is banned from flying"), false);
			return 1;
		}
		var players = ctx.getSource().getServer().getPlayerList();
		String names = String.join(", ", banned.stream().map(id -> {
			ServerPlayer online = players.getPlayer(id);
			return online != null ? online.getGameProfile().name() : id.toString();
		}).toList());
		ctx.getSource().sendSuccess(() -> Component.translatableWithFallback("command.borrowed_wings.bans_list",
				"Banned from flying: %s", names), false);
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
