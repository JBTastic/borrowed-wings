package io.github.jbtastic.borrowedwings.config;

import io.github.jbtastic.borrowedwings.core.CostConfig;
import io.github.jbtastic.borrowedwings.core.ModConfig;
import io.github.jbtastic.borrowedwings.core.ResourceCosts;
import io.github.jbtastic.borrowedwings.core.ResourceMode;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Kleine Aenderungen an einer (unveraenderlichen) Config, fuer Befehle und GUI. */
public final class ConfigEdits {
	private ConfigEdits() {
	}

	public enum Resource {
		XP, HUNGER
	}

	public enum CostField {
		PER_SECOND("perSecond"), PER_BLOCK_HORIZONTAL("perBlockHorizontal"), PER_BLOCK_UP("perBlockUp");

		public final String key;

		CostField(String key) {
			this.key = key;
		}
	}

	public static ModConfig withMode(ModConfig c, ResourceMode mode) {
		return new ModConfig(mode, c.costs(), c.limits(), c.warnFirstSeconds(), c.warnSecondSeconds(), c.sinkSeconds(),
				c.combatLockSeconds(), c.attackLocks(), c.blockInWater(), c.blockInLava(), c.blockWhileRiding(),
				c.bannedPlayers(), c.hudEnabled());
	}

	public static ModConfig withCosts(ModConfig c, CostConfig costs) {
		return new ModConfig(c.mode(), costs, c.limits(), c.warnFirstSeconds(), c.warnSecondSeconds(), c.sinkSeconds(),
				c.combatLockSeconds(), c.attackLocks(), c.blockInWater(), c.blockInLava(), c.blockWhileRiding(),
				c.bannedPlayers(), c.hudEnabled());
	}

	public static ModConfig withCost(ModConfig c, Resource resource, CostField field, double value) {
		ResourceCosts old = resource == Resource.XP ? c.costs().xp() : c.costs().hunger();
		ResourceCosts updated = new ResourceCosts(
				field == CostField.PER_SECOND ? value : old.perSecond(),
				field == CostField.PER_BLOCK_HORIZONTAL ? value : old.perBlockHorizontal(),
				field == CostField.PER_BLOCK_UP ? value : old.perBlockUp());
		CostConfig costs = resource == Resource.XP
				? new CostConfig(updated, c.costs().hunger())
				: new CostConfig(c.costs().xp(), updated);
		return withCosts(c, costs);
	}

	public static ModConfig withBanned(ModConfig c, UUID id, boolean banned) {
		List<UUID> list = new ArrayList<>(c.bannedPlayers());
		list.remove(id);
		if (banned) {
			list.add(id);
		}
		return new ModConfig(c.mode(), c.costs(), c.limits(), c.warnFirstSeconds(), c.warnSecondSeconds(),
				c.sinkSeconds(), c.combatLockSeconds(), c.attackLocks(), c.blockInWater(), c.blockInLava(),
				c.blockWhileRiding(), list, c.hudEnabled());
	}
}
