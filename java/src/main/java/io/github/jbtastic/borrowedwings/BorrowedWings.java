package io.github.jbtastic.borrowedwings;

import io.github.jbtastic.borrowedwings.flight.FlightController;
import net.fabricmc.api.ModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class BorrowedWings implements ModInitializer {
	public static final String MOD_ID = "borrowed_wings";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		FlightController.register();
		LOGGER.info("Borrowed Wings geladen");
	}
}
