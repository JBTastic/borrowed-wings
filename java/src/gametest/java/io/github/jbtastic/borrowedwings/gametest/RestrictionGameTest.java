package io.github.jbtastic.borrowedwings.gametest;

import io.github.jbtastic.borrowedwings.core.ResourceMode;
import io.github.jbtastic.borrowedwings.flight.FlightController;
import io.github.jbtastic.borrowedwings.flight.FlightSettings;
import java.lang.reflect.Field;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.vehicle.boat.Boat;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Einschraenkungen, Mindestwerte und Ressourcen-Modi im Spiel. */
public class RestrictionGameTest {
	private static void check(GameTestHelper helper, boolean condition, String message) {
		helper.assertTrue(condition, Component.literal(message));
	}

	private static ServerPlayer playerAt(GameTestHelper helper, int x, int y, int z) {
		ServerPlayer player = TestPlayers.survival(helper);
		Vec3 pos = helper.absoluteVec(new Vec3(x + 0.5, y, z + 0.5));
		player.snapTo(pos.x, pos.y, pos.z);
		return player;
	}

	private static float exhaustion(ServerPlayer player) {
		try {
			Field f = FoodData.class.getDeclaredField("exhaustionLevel");
			f.setAccessible(true);
			return f.getFloat(player.getFoodData());
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}
	}

	@GameTest
	public void noFlightInWater(GameTestHelper helper) {
		helper.setBlock(1, 2, 1, Blocks.WATER);
		ServerPlayer player = playerAt(helper, 1, 2, 1);
		TestPlayers.setTotalXp(player, 1395);
		helper.runAfterDelay(3, () -> {
			check(helper, !player.getAbilities().mayfly, "im Wasser kein Flug");
			helper.succeed();
		});
	}

	@GameTest
	public void flyingIntoWaterSinks(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, 1, 2, 1);
		TestPlayers.setTotalXp(player, 1395);
		player.getAbilities().flying = true;
		helper.runAfterDelay(3, () -> {
			check(helper, player.getAbilities().flying, "fliegt vor dem Wasser");
			helper.setBlock(1, 2, 1, Blocks.WATER);
			helper.runAfterDelay(3, () -> {
				check(helper, !player.getAbilities().flying, "Flug endet im Wasser");
				helper.succeed();
			});
		});
	}

	@GameTest
	public void waterAllowedWhenDisabled(GameTestHelper helper) {
		helper.setBlock(1, 2, 1, Blocks.WATER);
		ServerPlayer player = playerAt(helper, 1, 2, 1);
		FlightController.useSettings(player, FlightSettings.DEFAULT.withBlockInWater(false));
		TestPlayers.setTotalXp(player, 1395);
		helper.runAfterDelay(3, () -> {
			check(helper, player.getAbilities().mayfly, "Wasser-Sperre abgeschaltet");
			helper.succeed();
		});
	}

	@GameTest
	public void noFlightInLava(GameTestHelper helper) {
		helper.setBlock(1, 2, 1, Blocks.LAVA);
		ServerPlayer player = playerAt(helper, 1, 2, 1);
		TestPlayers.setTotalXp(player, 1395);
		helper.runAfterDelay(3, () -> {
			check(helper, !player.getAbilities().mayfly, "in Lava kein Flug");
			helper.succeed();
		});
	}

	@GameTest
	public void noFlightWhileRiding(GameTestHelper helper) {
		ServerPlayer player = playerAt(helper, 1, 2, 1);
		TestPlayers.setTotalXp(player, 1395);
		Boat boat = helper.spawn(EntityTypes.OAK_BOAT, 1, 2, 1);
		helper.runAfterDelay(3, () -> {
			check(helper, player.getAbilities().mayfly, "vorher darf er fliegen");
			check(helper, player.startRiding(boat, true, false), "sitzt im Boot");
			helper.runAfterDelay(3, () -> {
				check(helper, !player.getAbilities().mayfly, "im Boot kein Flug");
				helper.succeed();
			});
		});
	}

	@GameTest
	public void hungerModeNeedsMinimumFood(GameTestHelper helper) {
		ServerPlayer hungry = TestPlayers.survival(helper);
		ServerPlayer fed = TestPlayers.survival(helper);
		FlightController.useSettings(hungry, FlightSettings.DEFAULT.withMode(ResourceMode.HUNGER));
		FlightController.useSettings(fed, FlightSettings.DEFAULT.withMode(ResourceMode.HUNGER));
		hungry.getFoodData().setFoodLevel(7);
		fed.getFoodData().setFoodLevel(8);
		helper.runAfterDelay(3, () -> {
			check(helper, !hungry.getAbilities().mayfly, "Hunger 7 reicht nicht");
			check(helper, fed.getAbilities().mayfly, "Hunger 8 reicht");
			helper.succeed();
		});
	}

	/** Hunger-Modus: 10 s schweben = 0,3 * 10 = 3,0 Erschoepfung, XP bleibt. */
	@GameTest(maxTicks = 300)
	public void hungerModeAddsExhaustion(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		FlightController.useSettings(player, FlightSettings.DEFAULT.withMode(ResourceMode.HUNGER));
		TestPlayers.setTotalXp(player, 1395);
		player.getFoodData().setFoodLevel(20);
		player.getAbilities().flying = true;
		helper.runAfterDelay(205, () -> {
			float ex = exhaustion(player);
			check(helper, ex >= 2.95f && ex <= 3.1f, "Erschoepfung ca. 3,0, war " + ex);
			helper.assertValueEqual(TestPlayers.totalXp(player), 1395L, "XP unveraendert");
			helper.succeed();
		});
	}

	@GameTest(maxTicks = 200)
	public void xpThenHungerFallsBackToHunger(GameTestHelper helper) {
		ServerPlayer player = TestPlayers.survival(helper);
		FlightController.useSettings(player, FlightSettings.DEFAULT.withMode(ResourceMode.XP_THEN_HUNGER));
		TestPlayers.setTotalXp(player, 0);
		player.getFoodData().setFoodLevel(20);
		player.getAbilities().flying = true;
		helper.runAfterDelay(100, () -> {
			check(helper, player.getAbilities().flying, "fliegt mit Hunger weiter");
			check(helper, exhaustion(player) > 1.0f, "Hunger wird verbraucht");
			helper.succeed();
		});
	}

	@GameTest
	public void attackingLocksOnlyWhenEnabled(GameTestHelper helper) {
		ServerPlayer normal = TestPlayers.survival(helper);
		ServerPlayer strict = TestPlayers.survival(helper);
		FlightController.useSettings(strict, FlightSettings.DEFAULT.withAttackLocks(true));
		TestPlayers.setTotalXp(normal, 1395);
		TestPlayers.setTotalXp(strict, 1395);
		Zombie zombie = helper.spawn(EntityTypes.ZOMBIE, 1, 2, 1);
		helper.runAfterDelay(3, () -> {
			AttackEntityCallback.EVENT.invoker().interact(normal, helper.getLevel(), InteractionHand.MAIN_HAND, zombie, null);
			AttackEntityCallback.EVENT.invoker().interact(strict, helper.getLevel(), InteractionHand.MAIN_HAND, zombie, null);
			helper.runAfterDelay(3, () -> {
				check(helper, normal.getAbilities().mayfly, "Angreifen sperrt standardmaessig nicht");
				check(helper, !strict.getAbilities().mayfly, "Angreifen sperrt, wenn aktiviert");
				helper.succeed();
			});
		});
	}
}
