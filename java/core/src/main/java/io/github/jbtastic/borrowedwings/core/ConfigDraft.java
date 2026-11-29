package io.github.jbtastic.borrowedwings.core;

import java.util.List;
import java.util.UUID;

/** Veraenderbarer Entwurf einer {@link ModConfig} fuer die Config-Oberflaeche. */
public final class ConfigDraft {
	public ResourceMode mode;
	public double xpPerSecond;
	public double xpPerBlockHorizontal;
	public double xpPerBlockUp;
	public double hungerPerSecond;
	public double hungerPerBlockHorizontal;
	public double hungerPerBlockUp;
	public long minStartXpPoints;
	public int minStartFood;
	public int foodFloor;
	public double warnFirstSeconds;
	public double warnSecondSeconds;
	public double sinkSeconds;
	public double combatLockSeconds;
	public boolean attackLocks;
	public boolean blockInWater;
	public boolean blockInLava;
	public boolean blockWhileRiding;
	public boolean hudEnabled;
	private List<UUID> bannedPlayers;

	private ConfigDraft() {
	}

	public static ConfigDraft of(ModConfig c) {
		ConfigDraft d = new ConfigDraft();
		d.mode = c.mode();
		d.xpPerSecond = c.costs().xp().perSecond();
		d.xpPerBlockHorizontal = c.costs().xp().perBlockHorizontal();
		d.xpPerBlockUp = c.costs().xp().perBlockUp();
		d.hungerPerSecond = c.costs().hunger().perSecond();
		d.hungerPerBlockHorizontal = c.costs().hunger().perBlockHorizontal();
		d.hungerPerBlockUp = c.costs().hunger().perBlockUp();
		d.minStartXpPoints = c.limits().minStartXpPoints();
		d.minStartFood = c.limits().minStartFood();
		d.foodFloor = c.limits().foodFloor();
		d.warnFirstSeconds = c.warnFirstSeconds();
		d.warnSecondSeconds = c.warnSecondSeconds();
		d.sinkSeconds = c.sinkSeconds();
		d.combatLockSeconds = c.combatLockSeconds();
		d.attackLocks = c.attackLocks();
		d.blockInWater = c.blockInWater();
		d.blockInLava = c.blockInLava();
		d.blockWhileRiding = c.blockWhileRiding();
		d.hudEnabled = c.hudEnabled();
		d.bannedPlayers = c.bannedPlayers();
		return d;
	}

	/**
	 * Baut die Config.
	 *
	 * @throws IllegalArgumentException mit lesbarer Meldung, wenn Werte ungueltig sind
	 */
	public ModConfig toConfig() {
		CostConfig costs = new CostConfig(
				new ResourceCosts(xpPerSecond, xpPerBlockHorizontal, xpPerBlockUp),
				new ResourceCosts(hungerPerSecond, hungerPerBlockHorizontal, hungerPerBlockUp));
		ResourceLimits limits = new ResourceLimits(minStartXpPoints, minStartFood, foodFloor);
		return new ModConfig(mode, costs, limits, warnFirstSeconds, warnSecondSeconds, sinkSeconds, combatLockSeconds,
				attackLocks, blockInWater, blockInLava, blockWhileRiding, bannedPlayers, hudEnabled);
	}
}
