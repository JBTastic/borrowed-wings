package io.github.jbtastic.borrowedwings.flight;

import io.github.jbtastic.borrowedwings.config.ConfigManager;
import io.github.jbtastic.borrowedwings.core.Charge;
import io.github.jbtastic.borrowedwings.core.CostModel;
import io.github.jbtastic.borrowedwings.core.FlightEvent;
import io.github.jbtastic.borrowedwings.core.FlightInput;
import io.github.jbtastic.borrowedwings.core.FlightOutput;
import io.github.jbtastic.borrowedwings.core.FlightPhase;
import io.github.jbtastic.borrowedwings.core.Remaining;
import io.github.jbtastic.borrowedwings.core.Resources;
import io.github.jbtastic.borrowedwings.core.XpAccount;
import io.github.jbtastic.borrowedwings.mixin.FoodDataAccessor;
import io.github.jbtastic.borrowedwings.network.FlightStatusPayload;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.food.FoodData;
import net.minecraft.world.phys.Vec3;

/** Serverseitige Flugsteuerung: jeden Tick erlauben/abrechnen/beenden. */
public final class FlightController {
	private static final double SECONDS_PER_TICK = 0.05;
	/** Groessere Spruenge pro Tick sind Teleports und kosten nichts. */
	private static final double TELEPORT_DISTANCE = 20.0;
	private static final int STATUS_INTERVAL_TICKS = 10;
	private static final int START_TICKS_IGNORED = 10;

	private static final Map<UUID, PlayerFlight> STATE = new HashMap<>();
	private static FlightSettings settings = FlightSettings.DEFAULT;
	private static long tick;

	private FlightController() {
	}

	public static void register() {
		ConfigManager.onChange(config -> {
			settings = FlightSettings.from(config);
			STATE.clear(); // neue Einstellungen gelten fuer alle sofort
		});
		ServerTickEvents.END_SERVER_TICK.register(FlightController::onServerTick);
		ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, base, taken, blocked) -> {
			if (entity instanceof ServerPlayer player && source.getEntity() instanceof LivingEntity attacker
					&& attacker != player) {
				state(player).combat.onDamagedByEntity(tick);
			}
		});
		AttackEntityCallback.EVENT.register((player, level, hand, target, hit) -> {
			if (player instanceof ServerPlayer serverPlayer) {
				state(serverPlayer).combat.onAttack(tick);
			}
			return InteractionResult.PASS;
		});
		ServerPlayerEvents.LEAVE.register(player -> STATE.remove(player.getUUID()));
		ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> STATE.remove(newPlayer.getUUID()));
	}

	public static FlightSettings settings() {
		return settings;
	}

	/**
	 * Eigene Einstellungen fuer einen Spieler (fuer Gametests, die verschiedene Einstellungen
	 * parallel pruefen). Gilt bis zum Ausloggen.
	 */
	public static void useSettings(ServerPlayer player, FlightSettings playerSettings) {
		STATE.put(player.getUUID(), new PlayerFlight(playerSettings));
	}

	/** Aktuelle Flugphase eines Spielers (fuer /flight). */
	public static FlightPhase phaseOf(ServerPlayer player) {
		PlayerFlight f = STATE.get(player.getUUID());
		return f == null ? FlightPhase.IDLE : f.session.phase();
	}

	/** Wie lange der Spieler mit dem jetzigen Vorrat schweben koennte (fuer /flight). */
	public static double hoverSeconds(ServerPlayer player) {
		FlightSettings s = STATE.containsKey(player.getUUID()) ? STATE.get(player.getUUID()).settings : settings;
		FoodData food = player.getFoodData();
		double hunger = Remaining.hungerAvailable(food.getFoodLevel(), food.getSaturationLevel(),
				((FoodDataAccessor) food).borrowedWings$getExhaustion(), s.limits().foodFloor());
		return Remaining.seconds(s.mode(), XpBridge.totalPoints(player), hunger, s.costs().xp().perSecond(),
				s.costs().hunger().perSecond());
	}

	private static PlayerFlight state(ServerPlayer player) {
		return STATE.computeIfAbsent(player.getUUID(), id -> new PlayerFlight(settings));
	}

	private static void onServerTick(MinecraftServer server) {
		tick = server.getTickCount();
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			if (player.isCreative() || player.isSpectator()) {
				STATE.remove(player.getUUID());
				continue;
			}
			tickPlayer(player, state(player));
		}
	}

	private static void tickPlayer(ServerPlayer player, PlayerFlight f) {
		FlightSettings settings = f.settings;
		Abilities abilities = player.getAbilities();
		FoodData food = player.getFoodData();

		// Bewegung seit dem letzten Tick
		Vec3 pos = player.position();
		double horizontal = 0;
		double dy = 0;
		if (f.lastPosition != null) {
			double dx = pos.x - f.lastPosition.x;
			double dz = pos.z - f.lastPosition.z;
			dy = pos.y - f.lastPosition.y;
			horizontal = Math.sqrt(dx * dx + dz * dz);
			if (horizontal + Math.abs(dy) > TELEPORT_DISTANCE) {
				horizontal = 0;
				dy = 0;
			}
		}
		f.lastPosition = pos;

		// XP exakt fuehren; aendert sich XP von aussen (Kugeln, Befehle), Konto neu aufsetzen
		long xp = XpBridge.totalPoints(player);
		if (f.account == null || f.account.points() != xp) {
			f.account = new XpAccount(xp);
		}

		double xpCost = CostModel.cost(settings.costs().xp(), SECONDS_PER_TICK, horizontal, dy);
		double hungerCost = CostModel.cost(settings.costs().hunger(), SECONDS_PER_TICK, horizontal, dy);
		Charge plan = Resources.plan(settings.mode(), xp, food.getFoodLevel(), settings.limits(), xpCost, hungerCost);
		boolean canStart = Resources.canStart(settings.mode(), xp, food.getFoodLevel(), settings.limits());
		boolean banned = ConfigManager.get().bannedPlayers().contains(player.getUUID());
		boolean restricted = banned || (settings.blockInWater() && Restrictions.inFluid(player, FluidTags.WATER))
				|| (settings.blockInLava() && Restrictions.inFluid(player, FluidTags.LAVA))
				|| (settings.blockWhileRiding() && player.isPassenger())
				|| f.combat.isLocked(tick);

		double hungerAvailable = Remaining.hungerAvailable(food.getFoodLevel(), food.getSaturationLevel(),
				((FoodDataAccessor) food).borrowedWings$getExhaustion(), settings.limits().foodFloor());
		// Bis Messwerte da sind, mit dem Schwebe-Verbrauch laut Config rechnen
		double xpRate = f.xpRate.ratePerSecond() > 0 ? f.xpRate.ratePerSecond() : settings.costs().xp().perSecond();
		double hungerRate = f.hungerRate.ratePerSecond() > 0 ? f.hungerRate.ratePerSecond()
				: settings.costs().hunger().perSecond();
		double remaining = Remaining.seconds(settings.mode(), f.account.available(), hungerAvailable, xpRate, hungerRate);

		FlightOutput out = f.session.tick(new FlightInput(abilities.flying, canStart, plan.empty(), remaining,
				restricted, player.onGround()));

		for (FlightEvent event : out.events()) {
			onEvent(player, f, event, remaining);
		}

		if (out.phase() == FlightPhase.FLYING) {
			f.flightTicks++;
			if (f.flightTicks > START_TICKS_IGNORED) {
				f.xpRate.add(xpCost);
				f.hungerRate.add(hungerCost);
			}
			if (plan.xp() > 0) {
				long before = f.account.points();
				f.account.charge(plan.xp());
				if (f.account.points() != before) {
					XpBridge.setTotalPoints(player, before, f.account.points());
				}
			}
			if (plan.hunger() > 0) {
				player.causeFoodExhaustion((float) plan.hunger());
			}
		}

		boolean changed = false;
		if (abilities.mayfly != out.mayFly()) {
			abilities.mayfly = out.mayFly();
			changed = true;
		}
		if (!out.mayFly() && abilities.flying) {
			abilities.flying = false;
			changed = true;
		}
		if (changed) {
			player.onUpdateAbilities();
		}
		if (out.resetFallDistance()) {
			player.resetFallDistance();
		}
		sendStatus(player, f, out.phase(), remaining);
	}

	/** HUD-Daten an den Client: bei Phasenwechsel sofort, sonst alle 10 Ticks waehrend des Flugs. */
	private static void sendStatus(ServerPlayer player, PlayerFlight f, FlightPhase phase, double remaining) {
		boolean changed = phase != f.lastSentPhase;
		boolean periodic = phase != FlightPhase.IDLE && tick % STATUS_INTERVAL_TICKS == 0;
		if (!(changed || periodic) || !ServerPlayNetworking.canSend(player, FlightStatusPayload.TYPE)) {
			return;
		}
		f.lastSentPhase = phase;
		ServerPlayNetworking.send(player, new FlightStatusPayload(phase, (float) remaining,
				(float) f.settings.rules().warnFirstSeconds(), (float) f.settings.rules().warnSecondSeconds()));
	}

	private static void playWarning(ServerPlayer player, float pitch) {
		player.connection.send(new ClientboundSoundPacket(SoundEvents.NOTE_BLOCK_PLING, SoundSource.PLAYERS,
				player.getX(), player.getY(), player.getZ(), 1.0f, pitch, player.getRandom().nextLong()));
	}

	private static void onEvent(ServerPlayer player, PlayerFlight f, FlightEvent event, double remaining) {
		switch (event) {
			case STARTED -> {
				f.xpRate.reset();
				f.hungerRate.reset();
				f.flightTicks = 0;
			}
			case STOPPED -> {
			}
			case WARN_FIRST, WARN_SECOND -> {
				player.sendOverlayMessage(Component.translatableWithFallback(
						"message.borrowed_wings.warn", "Flight ends in %s s", (int) Math.ceil(remaining)));
				playWarning(player, event == FlightEvent.WARN_FIRST ? 1.0f : 0.6f);
			}
			case SINKING_STARTED -> {
				player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, f.settings.rules().sinkTicks() + 5, 0,
						false, false, true));
				f.sinkEffectApplied = true;
				player.sendOverlayMessage(Component.translatableWithFallback("message.borrowed_wings.sinking",
						"Your wings give out!"));
				playWarning(player, 0.5f);
			}
			case SINKING_ENDED -> {
				if (f.sinkEffectApplied) {
					player.removeEffect(MobEffects.SLOW_FALLING);
					f.sinkEffectApplied = false;
				}
			}
		}
	}
}
