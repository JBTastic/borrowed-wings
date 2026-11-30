package io.github.jbtastic.borrowedwings.config;

import io.github.jbtastic.borrowedwings.BorrowedWings;
import io.github.jbtastic.borrowedwings.core.ConfigCodec;
import io.github.jbtastic.borrowedwings.core.ModConfig;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.fabricmc.loader.api.FabricLoader;

/** Holds the current config and reads/writes {@code config/borrowed_wings.json}. */
public final class ConfigManager {
	private static final List<Consumer<ModConfig>> LISTENERS = new ArrayList<>();
	private static volatile ModConfig current = ModConfig.DEFAULT;

	private ConfigManager() {
	}

	public static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("borrowed_wings.json");
	}

	public static ModConfig get() {
		return current;
	}

	/** Called after every load/change. */
	public static void onChange(Consumer<ModConfig> listener) {
		LISTENERS.add(listener);
	}

	/** Reads the file (creates it with default values if it is missing) and returns the warnings. */
	public static List<String> load() {
		Path file = file();
		List<String> warnings = new ArrayList<>();
		ModConfig config = ModConfig.DEFAULT;
		if (Files.exists(file)) {
			try {
				ConfigCodec.Result result = ConfigCodec.parse(Files.readString(file, StandardCharsets.UTF_8));
				config = result.config();
				warnings.addAll(result.warnings());
			} catch (IOException e) {
				warnings.add("Config not readable: " + e.getMessage());
			}
		}
		warnings.forEach(msg -> BorrowedWings.LOGGER.warn("[Config] {}", msg));
		apply(config);
		if (!Files.exists(file)) {
			save();
		}
		return warnings;
	}

	/** Applies a new config, saves it and notifies the listeners. */
	public static void set(ModConfig config) {
		apply(config);
		save();
	}

	private static void apply(ModConfig config) {
		current = config;
		LISTENERS.forEach(l -> l.accept(config));
	}

	public static void save() {
		try {
			Files.createDirectories(file().getParent());
			Files.writeString(file(), ConfigCodec.write(current) + "\n", StandardCharsets.UTF_8);
		} catch (IOException e) {
			BorrowedWings.LOGGER.error("[Config] Saving failed", e);
		}
	}
}
