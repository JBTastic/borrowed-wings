package io.github.jbtastic.borrowedwings.gametest;

import io.github.jbtastic.borrowedwings.client.ClientFlightState;
import io.github.jbtastic.borrowedwings.core.FlightPhase;
import io.github.jbtastic.borrowedwings.network.FlightStatusPayload;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerConnection;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestDedicatedServerContext;

/** Acceptance test: real dedicated server + client with the mod. Flight, XP deduction and HUD over the network. */
@SuppressWarnings("UnstableApiUsage")
public class DedicatedServerClientGameTest implements FabricClientGameTest {
	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private static void doubleJump(ClientGameTestContext context) {
		for (int i = 0; i < 2; i++) {
			context.getInput().holdKey(o -> o.keyJump);
			context.waitTicks(2);
			context.getInput().releaseKey(o -> o.keyJump);
			context.waitTicks(2);
		}
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestDedicatedServerContext server = context.worldBuilder().createServer();
				TestDedicatedServerConnection connection = server.connect()) {
			connection.waitForChunksRender();
			server.runCommand("gamemode survival @a");
			server.runCommand("xp set @a 30 levels");
			server.runCommand("xp set @a 0 points");
			context.waitTicks(20);
			check(server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAbilities().mayfly),
					"server allows flight");

			doubleJump(context);
			context.waitTicks(40);
			check(server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getAbilities().flying),
					"double jump starts flight on the dedicated server");
			int level = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().experienceLevel);
			check(level == 29, "XP is deducted (level " + level + ")");
			FlightStatusPayload status = context.computeOnClient(mc -> ClientFlightState.last());
			check(status != null && status.phase() == FlightPhase.FLYING, "HUD data arrives over the network: " + status);
			context.takeScreenshot("borrowed-wings-dedicated-server");
		}
	}
}
