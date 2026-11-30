package io.github.jbtastic.borrowedwings.client;

import io.github.jbtastic.borrowedwings.BorrowedWings;
import io.github.jbtastic.borrowedwings.network.FlightStatusPayload;
import io.github.jbtastic.borrowedwings.network.OpenConfigPayload;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.Minecraft;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;

public class BorrowedWingsClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		ClientPlayNetworking.registerGlobalReceiver(FlightStatusPayload.TYPE,
				(payload, context) -> ClientFlightState.update(payload));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientFlightState.clear());
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			if (!client.isPaused()) {
				ClientFlightState.tick();
			}
		});
		// /borrowedwings menu (server command) sends this message; open the screen on the next tick,
		// otherwise the closing chat window would close it again right away.
		ClientPlayNetworking.registerGlobalReceiver(OpenConfigPayload.TYPE, (payload, context) -> {
			Minecraft mc = context.client();
			mc.schedule(() -> mc.gui.setScreen(ConfigScreens.create(null)));
		});
		HudElementRegistry.attachElementAfter(VanillaHudElements.HOTBAR,
				Identifier.fromNamespaceAndPath(BorrowedWings.MOD_ID, "flight_time"), FlightHud::render);
	}
}
