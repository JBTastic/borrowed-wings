package io.github.jbtastic.borrowedwings.gametest;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;

/** Flight in the game (default: XP mode, default costs). */
public class FlightGameTest {
	private static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}

	/** Hovering for 10 s costs 1.5 pts/s * 10 s = 15 XP points, exactly. */
	@GameTest(maxTicks = 300)
	public void hoverTenSecondsCostsFifteenXp(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 1395); // Level 30
		player.getAbilities().flying = true;
		// 200 ticks of flight; a few ticks of buffer for the start (205 ticks = 15.375 points -> 15 due)
		helper.runAfterDelay(205, () -> {
			helper.assertValueEqual(TestPlayers.totalXp(player), 1380L, "XP points after hovering for 10 s");
			check(helper, player.getAbilities().flying, "still flying");
			helper.succeed();
		});
	}

	@GameTest
	public void withEnoughXpFlightIsAllowed(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 7);
		helper.runAfterDelay(5, () -> {
			check(helper, player.getAbilities().mayfly, "mayfly with 7 XP points");
			helper.succeed();
		});
	}

	@GameTest
	public void withoutXpNoFlight(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 6);
		player.getAbilities().flying = true;
		helper.runAfterDelay(5, () -> {
			check(helper, !player.getAbilities().mayfly, "no mayfly with 6 XP points");
			check(helper, !player.getAbilities().flying, "flight was ended");
			helper.succeed();
		});
	}

	/** 7 points last about 93 ticks; then 3 s of sinking (slow falling), then free fall. */
	@GameTest(maxTicks = 250)
	public void emptyXpSinksThenFalls(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 7);
		player.getAbilities().flying = true;
		helper.runAfterDelay(110, () -> {
			helper.assertValueEqual(TestPlayers.totalXp(player), 0L, "XP used up");
			check(helper, !player.getAbilities().flying, "no longer flying");
			check(helper, !player.getAbilities().mayfly, "may not fly");
			check(helper, player.hasEffect(MobEffects.SLOW_FALLING), "sinking slowly");
		});
		helper.runAfterDelay(200, () -> {
			check(helper, !player.hasEffect(MobEffects.SLOW_FALLING), "sinking phase over, free fall");
			check(helper, !player.getAbilities().mayfly, "still may not fly");
			helper.succeed();
		});
	}

	@GameTest
	public void flyingResetsFallDistance(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 1395);
		player.fallDistance = 10.0;
		player.getAbilities().flying = true;
		helper.runAfterDelay(3, () -> {
			helper.assertValueEqual(player.fallDistance, 0.0, "fall distance while flying");
			helper.succeed();
		});
	}

	@GameTest
	public void notFlyingKeepsFallDistance(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 1395);
		helper.runAfterDelay(3, () -> {
			player.fallDistance = 10.0;
			helper.runAfterDelay(2, () -> {
				helper.assertValueEqual(player.fallDistance, 10.0, "fall distance without flight is kept");
				helper.succeed();
			});
		});
	}

	/**
	 * Flying horizontally costs an extra 0.15 pts/block: about 200 ticks at 0.546 blocks/tick
	 * = 0.075 + 0.0819 pts/tick, so a little over 31 points instead of 15 when hovering.
	 */
	@GameTest(maxTicks = 300)
	public void horizontalFlightCostsMore(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 1395);
		player.getAbilities().flying = true;
		helper.startSequence()
				.thenExecuteFor(200, () -> player.setPos(player.getX() + 0.546, player.getY(), player.getZ()))
				.thenExecute(() -> {
					long spent = 1395 - TestPlayers.totalXp(player);
					check(helper, spent >= 30 && spent <= 32, "cost with movement 30..32, was " + spent);
				})
				.thenSucceed();
	}

	/** After landing (flight off) nothing more is charged. */
	@GameTest(maxTicks = 200)
	public void stoppingStopsCharging(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 1395);
		player.getAbilities().flying = true;
		long[] atStop = new long[1];
		helper.runAfterDelay(40, () -> {
			player.getAbilities().flying = false;
			atStop[0] = TestPlayers.totalXp(player);
			check(helper, atStop[0] < 1395, "was charged during the flight");
		});
		helper.runAfterDelay(150, () -> {
			helper.assertValueEqual(TestPlayers.totalXp(player), atStop[0], "XP after landing");
			check(helper, player.getAbilities().mayfly, "may start again");
			helper.succeed();
		});
	}

	/**
	 * A player who is ALLOWED to fly but is not flying right now takes normal fall damage. (Vanilla skips
	 * fall damage as soon as mayfly is set; that is the creative rule and must not apply here.)
	 */
	@GameTest
	public void fallDamageWhenAllowedButNotFlying(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 1395);
		helper.runAfterDelay(3, () -> {
			check(helper, player.getAbilities().mayfly, "may fly");
			check(helper, !player.getAbilities().flying, "not flying");
			player.setHealth(20f);
			boolean applied = player.causeFallDamage(10.0, 1.0f, player.damageSources().fall());
			check(helper, applied && player.getHealth() < 20f, "fall damage applies, health: " + player.getHealth());
			helper.succeed();
		});
	}

	/** No fall damage while flying. */
	@GameTest
	public void noFallDamageWhileFlying(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 1395);
		player.getAbilities().flying = true;
		helper.runAfterDelay(3, () -> {
			check(helper, player.getAbilities().flying, "flying");
			player.setHealth(20f);
			player.causeFallDamage(10.0, 1.0f, player.damageSources().fall());
			helper.assertValueEqual(player.getHealth(), 20f, "health while flying");
			helper.succeed();
		});
	}

	/** A hit by a mob locks flight for 5 s (100 ticks). */
	@GameTest(maxTicks = 200)
	public void mobDamageLocksFlight(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 1395);
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, 1, 2, 1);
		helper.runAfterDelay(3, () -> {
			check(helper, player.getAbilities().mayfly, "may fly beforehand");
			DamageSource source = player.damageSources().mobAttack(zombie);
			ServerLivingEntityEvents.AFTER_DAMAGE.invoker().afterDamage(player, source, 1f, 1f, false);
			helper.runAfterDelay(3, () -> check(helper, !player.getAbilities().mayfly, "locked after hit"));
			helper.runAfterDelay(110, () -> {
				check(helper, player.getAbilities().mayfly, "free again after 5 s");
				helper.succeed();
			});
		});
	}

	/** Fall damage does not count as combat. */
	@GameTest
	public void fallDamageDoesNotLock(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 1395);
		helper.runAfterDelay(3, () -> {
			DamageSource source = player.damageSources().fall();
			ServerLivingEntityEvents.AFTER_DAMAGE.invoker().afterDamage(player, source, 1f, 1f, false);
			helper.runAfterDelay(3, () -> {
				check(helper, player.getAbilities().mayfly, "fall damage does not lock");
				helper.succeed();
			});
		});
	}

	/** Creative players are left alone. */
	@GameTest(maxTicks = 100)
	@SuppressWarnings("removal")
	public void creativeIsIgnored(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel(); // always in creative mode
		TestPlayers.setTotalXp(player, 100);
		player.getAbilities().mayfly = true;
		player.getAbilities().flying = true;
		helper.runAfterDelay(60, () -> {
			helper.assertValueEqual(TestPlayers.totalXp(player), 100L, "XP unchanged");
			check(helper, player.getAbilities().mayfly && player.getAbilities().flying, "creative flight unchanged");
			helper.succeed();
		});
	}
}
