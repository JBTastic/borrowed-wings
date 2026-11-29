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

/** Flug im Spiel (Standard: XP-Modus, Standardkosten). */
public class FlightGameTest {
	private static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}

	/** 10 s schweben kostet 1,5 Pkt/s * 10 s = 15 XP-Punkte, exakt. */
	@GameTest(maxTicks = 300)
	public void hoverTenSecondsCostsFifteenXp(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 1395); // Level 30
		player.getAbilities().flying = true;
		// 200 Ticks Flug; ein paar Ticks Puffer fuer den Start (205 Ticks = 15,375 Punkte -> 15 faellig)
		helper.runAfterDelay(205, () -> {
			helper.assertValueEqual(TestPlayers.totalXp(player), 1380L, "XP-Punkte nach 10 s Schweben");
			check(helper, player.getAbilities().flying, "fliegt noch");
			helper.succeed();
		});
	}

	@GameTest
	public void withEnoughXpFlightIsAllowed(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 7);
		helper.runAfterDelay(5, () -> {
			check(helper, player.getAbilities().mayfly, "mayfly mit 7 XP-Punkten");
			helper.succeed();
		});
	}

	@GameTest
	public void withoutXpNoFlight(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 6);
		player.getAbilities().flying = true;
		helper.runAfterDelay(5, () -> {
			check(helper, !player.getAbilities().mayfly, "kein mayfly mit 6 XP-Punkten");
			check(helper, !player.getAbilities().flying, "Flug wurde beendet");
			helper.succeed();
		});
	}

	/** 7 Punkte reichen fuer ca. 93 Ticks; danach 3 s Sinken (Slow Falling), dann freier Fall. */
	@GameTest(maxTicks = 250)
	public void emptyXpSinksThenFalls(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 7);
		player.getAbilities().flying = true;
		helper.runAfterDelay(110, () -> {
			helper.assertValueEqual(TestPlayers.totalXp(player), 0L, "XP aufgebraucht");
			check(helper, !player.getAbilities().flying, "fliegt nicht mehr");
			check(helper, !player.getAbilities().mayfly, "darf nicht fliegen");
			check(helper, player.hasEffect(MobEffects.SLOW_FALLING), "sinkt langsam");
		});
		helper.runAfterDelay(200, () -> {
			check(helper, !player.hasEffect(MobEffects.SLOW_FALLING), "Sinkphase vorbei, freier Fall");
			check(helper, !player.getAbilities().mayfly, "darf weiterhin nicht fliegen");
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
			helper.assertValueEqual(player.fallDistance, 0.0, "Fallhoehe im Flug");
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
				helper.assertValueEqual(player.fallDistance, 10.0, "Fallhoehe ohne Flug bleibt");
				helper.succeed();
			});
		});
	}

	/**
	 * Horizontal fliegen kostet zusaetzlich 0,15 Pkt/Block: ca. 200 Ticks mit 0,546 Bloecken/Tick
	 * = 0,075 + 0,0819 Pkt/Tick, also gut 31 Punkte statt 15 beim Schweben.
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
					check(helper, spent >= 30 && spent <= 32, "Kosten mit Bewegung 30..32, waren " + spent);
				})
				.thenSucceed();
	}

	/** Nach dem Landen (Flug aus) wird nichts mehr abgebucht. */
	@GameTest(maxTicks = 200)
	public void stoppingStopsCharging(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 1395);
		player.getAbilities().flying = true;
		long[] atStop = new long[1];
		helper.runAfterDelay(40, () -> {
			player.getAbilities().flying = false;
			atStop[0] = TestPlayers.totalXp(player);
			check(helper, atStop[0] < 1395, "waehrend des Flugs wurde abgebucht");
		});
		helper.runAfterDelay(150, () -> {
			helper.assertValueEqual(TestPlayers.totalXp(player), atStop[0], "XP nach dem Landen");
			check(helper, player.getAbilities().mayfly, "darf wieder starten");
			helper.succeed();
		});
	}

	/**
	 * Wer fliegen DARF, aber gerade nicht fliegt, bekommt normalen Fallschaden. (Vanilla ueberspringt
	 * Fallschaden, sobald mayfly gesetzt ist; das ist die Kreativ-Regel und darf hier nicht gelten.)
	 */
	@GameTest
	public void fallDamageWhenAllowedButNotFlying(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 1395);
		helper.runAfterDelay(3, () -> {
			check(helper, player.getAbilities().mayfly, "darf fliegen");
			check(helper, !player.getAbilities().flying, "fliegt nicht");
			player.setHealth(20f);
			boolean applied = player.causeFallDamage(10.0, 1.0f, player.damageSources().fall());
			check(helper, applied && player.getHealth() < 20f, "Fallschaden kommt an, Leben: " + player.getHealth());
			helper.succeed();
		});
	}

	/** Im Flug gibt es keinen Fallschaden. */
	@GameTest
	public void noFallDamageWhileFlying(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 1395);
		player.getAbilities().flying = true;
		helper.runAfterDelay(3, () -> {
			check(helper, player.getAbilities().flying, "fliegt");
			player.setHealth(20f);
			player.causeFallDamage(10.0, 1.0f, player.damageSources().fall());
			helper.assertValueEqual(player.getHealth(), 20f, "Leben im Flug");
			helper.succeed();
		});
	}

	/** Treffer durch einen Mob sperrt den Flug 5 s (100 Ticks). */
	@GameTest(maxTicks = 200)
	public void mobDamageLocksFlight(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 1395);
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, 1, 2, 1);
		helper.runAfterDelay(3, () -> {
			check(helper, player.getAbilities().mayfly, "vorher darf er fliegen");
			DamageSource source = player.damageSources().mobAttack(zombie);
			ServerLivingEntityEvents.AFTER_DAMAGE.invoker().afterDamage(player, source, 1f, 1f, false);
			helper.runAfterDelay(3, () -> check(helper, !player.getAbilities().mayfly, "nach Treffer gesperrt"));
			helper.runAfterDelay(110, () -> {
				check(helper, player.getAbilities().mayfly, "nach 5 s wieder frei");
				helper.succeed();
			});
		});
	}

	/** Fallschaden zaehlt nicht als Kampf. */
	@GameTest
	public void fallDamageDoesNotLock(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		TestPlayers.setTotalXp(player, 1395);
		helper.runAfterDelay(3, () -> {
			DamageSource source = player.damageSources().fall();
			ServerLivingEntityEvents.AFTER_DAMAGE.invoker().afterDamage(player, source, 1f, 1f, false);
			helper.runAfterDelay(3, () -> {
				check(helper, player.getAbilities().mayfly, "Fallschaden sperrt nicht");
				helper.succeed();
			});
		});
	}

	/** Kreativ-Spieler werden nicht angefasst. */
	@GameTest(maxTicks = 100)
	@SuppressWarnings("removal")
	public void creativeIsIgnored(GameTestHelper helper) {
		ServerPlayer player = helper.makeMockServerPlayerInLevel(); // fest Kreativmodus
		TestPlayers.setTotalXp(player, 100);
		player.getAbilities().mayfly = true;
		player.getAbilities().flying = true;
		helper.runAfterDelay(60, () -> {
			helper.assertValueEqual(TestPlayers.totalXp(player), 100L, "XP unveraendert");
			check(helper, player.getAbilities().mayfly && player.getAbilities().flying, "Kreativflug unveraendert");
			helper.succeed();
		});
	}
}
