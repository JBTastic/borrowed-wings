package io.github.jbtastic.borrowedwings.gametest;

import io.github.jbtastic.borrowedwings.client.ClientFlightState;
import io.github.jbtastic.borrowedwings.core.FlightPhase;
import io.github.jbtastic.borrowedwings.network.FlightStatusPayload;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;

/**
 * End to end in the real client: double jump starts flight, XP decreases, the HUD shows the
 * remaining time. Then land and check that the display disappears.
 */
@SuppressWarnings("UnstableApiUsage")
public class FlightClientGameTest implements FabricClientGameTest {
	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private static ServerPlayer player(net.minecraft.server.MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	/** Press the jump key briefly twice (hold for 2 ticks each, like a human). */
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
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			world.getServer().runCommand("gamemode survival @a");
			world.getServer().runCommand("xp set @a 30 levels");
			world.getServer().runCommand("xp set @a 0 points");
			context.waitTicks(20);

			check(world.getServer().computeOnServer(s -> player(s).getAbilities().mayfly),
					"with 30 levels the player may fly");

			// Double jump like in creative mode
			doubleJump(context);
			context.waitTicks(5);
			check(world.getServer().computeOnServer(s -> player(s).getAbilities().flying),
					"double jump starts flight");

			context.waitTicks(60);
			long level = world.getServer().computeOnServer(s -> (long) player(s).experienceLevel);
			float progress = world.getServer().computeOnServer(s -> player(s).experienceProgress);
			check(level < 30 || progress > 0 && level == 29, "XP is consumed (level " + level + ")");

			FlightStatusPayload status = context.computeOnClient(mc -> ClientFlightState.last());
			check(status != null && status.phase() == FlightPhase.FLYING, "HUD knows about the flight: " + status);
			check(status.remainingSeconds() > 60, "remaining time plausible: " + status.remainingSeconds());
			context.takeScreenshot("borrowed-wings-hud-flying");

			// While hovering the display counts down evenly (no jumps of 0.67 s).
			double previous = context.computeOnClient(mc -> ClientFlightState.displaySeconds());
			double first = previous;
			for (int i = 0; i < 40; i++) {
				context.waitTick();
				double now = context.computeOnClient(mc -> ClientFlightState.displaySeconds());
				double step = previous - now;
				check(step >= -0.01 && step <= 0.15, "display jumps by " + step + " s (tick " + i + ")");
				previous = now;
			}
			double drop = first - previous;
			check(drop > 1.7 && drop < 2.3, "in 2 s the display drops by about 2 s, was " + drop);

			// Turn off flight (double jump) -> HUD disappears
			doubleJump(context);
			context.waitTicks(40);
			check(!world.getServer().computeOnServer(s -> player(s).getAbilities().flying), "flight ended");
			FlightStatusPayload after = context.computeOnClient(mc -> ClientFlightState.last());
			check(after != null && after.phase() == FlightPhase.IDLE, "HUD reports landing: " + after);
		}
	}
}
