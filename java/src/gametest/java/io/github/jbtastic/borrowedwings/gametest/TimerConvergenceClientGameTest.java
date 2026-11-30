package io.github.jbtastic.borrowedwings.gametest;

import io.github.jbtastic.borrowedwings.client.ClientFlightState;
import io.github.jbtastic.borrowedwings.network.FlightStatusPayload;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerPlayer;

/**
 * The HUD countdown settles quickly after a change of behavior: when the player climbs or
 * travels straight ahead right after takeoff, the display must count down at about 1 s per
 * second within a few seconds (not keep rising for ~10 s).
 */
@SuppressWarnings("UnstableApiUsage")
public class TimerConvergenceClientGameTest implements FabricClientGameTest {
	private static void check(boolean condition, String message) {
		if (!condition) {
			throw new AssertionError(message);
		}
	}

	private static ServerPlayer player(net.minecraft.server.MinecraftServer server) {
		return server.getPlayerList().getPlayers().getFirst();
	}

	private static void doubleJump(ClientGameTestContext context) {
		for (int i = 0; i < 2; i++) {
			context.getInput().holdKey(o -> o.keyJump);
			context.waitTicks(2);
			context.getInput().releaseKey(o -> o.keyJump);
			context.waitTicks(2);
		}
	}

	private static double display(ClientGameTestContext context) {
		return context.computeOnClient(mc -> ClientFlightState.displaySeconds());
	}

	private static double server(ClientGameTestContext context) {
		FlightStatusPayload s = context.computeOnClient(mc -> ClientFlightState.last());
		return s == null ? Double.NaN : s.remainingSeconds();
	}

	/**
	 * Takes off, then runs {@code movement} and records the display. After {@code settleTicks}
	 * the display must follow real time (drop ~1 s per second) and match the server estimate.
	 */
	private static void scenario(ClientGameTestContext context, TestSingleplayerContext world, String name,
			Runnable press, Runnable release, int settleTicks) {
		world.getServer().runOnServer(s -> {
			ServerPlayer p = player(s);
			p.getAbilities().flying = false;
			p.onUpdateAbilities();
		});
		world.getServer().runCommand("tp @a 0 -60 0");
		world.getServer().runCommand("xp set @a 30 levels");
		world.getServer().runCommand("xp set @a 0 points");
		context.waitTicks(40);
		doubleJump(context);
		context.waitTicks(2);
		check(world.getServer().computeOnServer(s -> player(s).getAbilities().flying), name + ": flight started");
		press.run();
		StringBuilder log = new StringBuilder();
		for (int t = 0; t < settleTicks; t++) {
			context.waitTick();
			if (t % 10 == 0) {
				log.append(String.format("%n  t=%5.1fs display=%7.1f server=%7.1f", t / 20.0, display(context),
						server(context)));
			}
		}
		// From now on: 2 s of measurement
		double start = display(context);
		context.waitTicks(40);
		double end = display(context);
		double target = server(context);
		release.run();
		System.out.println("[timer-convergence] " + name + log + String.format("%n  after: %.1f -> %.1f (server %.1f)",
				start, end, target));
		double drop = start - end;
		check(drop > 1.5 && drop < 2.5,
				name + ": after " + settleTicks / 20.0 + " s the display drops ~2 s in 2 s, was " + drop + log);
		check(Math.abs(end - target) < Math.max(2.0, 0.02 * target),
				name + ": display " + end + " is close to server estimate " + target + log);
	}

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getConnection().waitForChunksRender();
			world.getServer().runCommand("gamemode survival @a");
			world.getServer().runCommand("gamerule fall_damage false");
			context.waitTicks(20);

			scenario(context, world, "climb", () -> context.getInput().holdKey(o -> o.keyJump),
					() -> context.getInput().releaseKey(o -> o.keyJump), 100);
			scenario(context, world, "forward", () -> context.getInput().holdKey(o -> o.keyUp),
					() -> context.getInput().releaseKey(o -> o.keyUp), 100);
			scenario(context, world, "sprint forward", () -> {
				context.getInput().holdKey(o -> o.keySprint);
				context.getInput().holdKey(o -> o.keyUp);
			}, () -> {
				context.getInput().releaseKey(o -> o.keyUp);
				context.getInput().releaseKey(o -> o.keySprint);
			}, 100);
		}
	}
}
