package io.github.jbtastic.borrowedwings.client;

import dev.isxander.yacl3.api.ConfigCategory;
import dev.isxander.yacl3.api.Option;
import dev.isxander.yacl3.api.OptionDescription;
import dev.isxander.yacl3.api.OptionGroup;
import dev.isxander.yacl3.api.YetAnotherConfigLib;
import dev.isxander.yacl3.api.controller.DoubleFieldControllerBuilder;
import dev.isxander.yacl3.api.controller.EnumControllerBuilder;
import dev.isxander.yacl3.api.controller.IntegerFieldControllerBuilder;
import dev.isxander.yacl3.api.controller.TickBoxControllerBuilder;
import io.github.jbtastic.borrowedwings.BorrowedWings;
import io.github.jbtastic.borrowedwings.config.ConfigManager;
import io.github.jbtastic.borrowedwings.core.ConfigDraft;
import io.github.jbtastic.borrowedwings.core.ModConfig;
import io.github.jbtastic.borrowedwings.core.ResourceMode;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.toasts.SystemToast;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/**
 * Config-Oberflaeche mit YACL. Werte landen zuerst in einem {@link ConfigDraft}; beim Speichern
 * wird geprueft und erst dann uebernommen (ungueltige Kombinationen werden abgelehnt).
 */
public final class ConfigScreens {
	private static final String KEY = "config.borrowed_wings.";

	private ConfigScreens() {
	}

	public static Screen create(Screen parent) {
		return build(ConfigDraft.of(ConfigManager.get())).generateScreen(parent);
	}

	private static Component t(String key) {
		return Component.translatable(KEY + key);
	}

	private static OptionDescription d(String key) {
		return OptionDescription.of(Component.translatable(KEY + key + ".desc"));
	}

	private static Option<Double> number(String key, double def, Supplier<Double> get, Consumer<Double> set) {
		return Option.<Double>createBuilder().name(t(key)).description(d(key)).binding(def, get, set)
				.controller(opt -> DoubleFieldControllerBuilder.create(opt).min(0.0)).build();
	}

	private static Option<Integer> integer(String key, int def, int min, int max, Supplier<Integer> get,
			Consumer<Integer> set) {
		return Option.<Integer>createBuilder().name(t(key)).description(d(key)).binding(def, get, set)
				.controller(opt -> IntegerFieldControllerBuilder.create(opt).range(min, max)).build();
	}

	private static Option<Boolean> toggle(String key, boolean def, Supplier<Boolean> get, Consumer<Boolean> set) {
		return Option.<Boolean>createBuilder().name(t(key)).description(d(key)).binding(def, get, set)
				.controller(TickBoxControllerBuilder::create).build();
	}

	public static YetAnotherConfigLib build(ConfigDraft draft) {
		ModConfig def = ModConfig.DEFAULT;
		return YetAnotherConfigLib.createBuilder()
				.title(Component.literal("Borrowed Wings"))
				.category(ConfigCategory.createBuilder()
						.name(t("category.costs"))
						.tooltip(t("category.costs.desc"))
						.option(Option.<ResourceMode>createBuilder()
								.name(t("mode")).description(d("mode"))
								.binding(def.mode(), () -> draft.mode, v -> draft.mode = v)
								.controller(opt -> EnumControllerBuilder.create(opt).enumClass(ResourceMode.class)
										.formatValue(v -> t("mode." + v.name().toLowerCase())))
								.build())
						.group(OptionGroup.createBuilder().name(t("group.xp")).description(d("group.xp"))
								.option(number("cost.perSecond", def.costs().xp().perSecond(),
										() -> draft.xpPerSecond, v -> draft.xpPerSecond = v))
								.option(number("cost.perBlockHorizontal", def.costs().xp().perBlockHorizontal(),
										() -> draft.xpPerBlockHorizontal, v -> draft.xpPerBlockHorizontal = v))
								.option(number("cost.perBlockUp", def.costs().xp().perBlockUp(),
										() -> draft.xpPerBlockUp, v -> draft.xpPerBlockUp = v))
								.build())
						.group(OptionGroup.createBuilder().name(t("group.hunger")).description(d("group.hunger"))
								.option(number("cost.perSecond", def.costs().hunger().perSecond(),
										() -> draft.hungerPerSecond, v -> draft.hungerPerSecond = v))
								.option(number("cost.perBlockHorizontal", def.costs().hunger().perBlockHorizontal(),
										() -> draft.hungerPerBlockHorizontal, v -> draft.hungerPerBlockHorizontal = v))
								.option(number("cost.perBlockUp", def.costs().hunger().perBlockUp(),
										() -> draft.hungerPerBlockUp, v -> draft.hungerPerBlockUp = v))
								.build())
						.build())
				.category(ConfigCategory.createBuilder()
						.name(t("category.limits"))
						.option(integer("minStartXpPoints", (int) def.limits().minStartXpPoints(), 1, 1_000_000,
								() -> (int) draft.minStartXpPoints, v -> draft.minStartXpPoints = v))
						.option(integer("minStartFood", def.limits().minStartFood(), 1, 20,
								() -> draft.minStartFood, v -> draft.minStartFood = v))
						.option(integer("foodFloor", def.limits().foodFloor(), 0, 19,
								() -> draft.foodFloor, v -> draft.foodFloor = v))
						.option(number("warnFirstSeconds", def.warnFirstSeconds(),
								() -> draft.warnFirstSeconds, v -> draft.warnFirstSeconds = v))
						.option(number("warnSecondSeconds", def.warnSecondSeconds(),
								() -> draft.warnSecondSeconds, v -> draft.warnSecondSeconds = v))
						.option(number("sinkSeconds", def.sinkSeconds(),
								() -> draft.sinkSeconds, v -> draft.sinkSeconds = v))
						.build())
				.category(ConfigCategory.createBuilder()
						.name(t("category.restrictions"))
						.option(toggle("water", def.blockInWater(), () -> draft.blockInWater, v -> draft.blockInWater = v))
						.option(toggle("lava", def.blockInLava(), () -> draft.blockInLava, v -> draft.blockInLava = v))
						.option(toggle("riding", def.blockWhileRiding(),
								() -> draft.blockWhileRiding, v -> draft.blockWhileRiding = v))
						.option(number("combatLockSeconds", def.combatLockSeconds(),
								() -> draft.combatLockSeconds, v -> draft.combatLockSeconds = v))
						.option(toggle("attackLocks", def.attackLocks(), () -> draft.attackLocks, v -> draft.attackLocks = v))
						.build())
				.category(ConfigCategory.createBuilder()
						.name(t("category.display"))
						.option(toggle("hud", def.hudEnabled(), () -> draft.hudEnabled, v -> draft.hudEnabled = v))
						.build())
				.save(() -> save(draft))
				.build();
	}

	private static void save(ConfigDraft draft) {
		try {
			ConfigManager.set(draft.toConfig());
		} catch (IllegalArgumentException e) {
			BorrowedWings.LOGGER.warn("[Config] Nicht gespeichert: {}", e.getMessage());
			SystemToast.addOrUpdate(Minecraft.getInstance().gui.toastManager(),
					SystemToast.SystemToastId.PACK_LOAD_FAILURE, t("invalid"), Component.literal(e.getMessage()));
		}
	}
}
