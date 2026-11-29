package io.github.jbtastic.borrowedwings;

import io.github.jbtastic.borrowedwings.command.FlightCommands;
import io.github.jbtastic.borrowedwings.config.ConfigManager;
import io.github.jbtastic.borrowedwings.flight.FlightController;
import io.github.jbtastic.borrowedwings.network.FlightStatusPayload;
import io.github.jbtastic.borrowedwings.network.OpenConfigPayload;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BorrowedWings implements ModInitializer {
	public static final String MOD_ID = "borrowed_wings";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		PayloadTypeRegistry.clientboundPlay().register(FlightStatusPayload.TYPE, FlightStatusPayload.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(OpenConfigPayload.TYPE, OpenConfigPayload.CODEC);
		FlightController.register();
		FlightCommands.register();
		ConfigManager.load();
		LOGGER.info("Borrowed Wings geladen");
	}
}
