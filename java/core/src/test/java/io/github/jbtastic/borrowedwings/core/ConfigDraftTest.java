package io.github.jbtastic.borrowedwings.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Entwurf fuer die Config-Oberflaeche: alle Felder einzeln aenderbar, Pruefung beim Speichern. */
class ConfigDraftTest {
	@Test
	void unchangedDraftGivesSameConfig() {
		assertEquals(ModConfig.DEFAULT, ConfigDraft.of(ModConfig.DEFAULT).toConfig());
	}

	@Test
	void changesAreApplied() {
		UUID banned = UUID.randomUUID();
		ModConfig start = ConfigCodec.parse("{\"bannedPlayers\": [\"" + banned + "\"]}").config();
		ConfigDraft d = ConfigDraft.of(start);
		d.mode = ResourceMode.BOTH;
		d.xpPerSecond = 2.0;
		d.hungerPerBlockUp = 0.4;
		d.minStartFood = 10;
		d.warnFirstSeconds = 20;
		d.sinkSeconds = 1.5;
		d.combatLockSeconds = 0;
		d.blockInLava = false;
		d.hudEnabled = false;
		ModConfig c = d.toConfig();
		assertEquals(ResourceMode.BOTH, c.mode());
		assertEquals(2.0, c.costs().xp().perSecond());
		assertEquals(0.4, c.costs().hunger().perBlockUp());
		assertEquals(10, c.limits().minStartFood());
		assertEquals(20.0, c.warnFirstSeconds());
		assertEquals(30, c.rules().sinkTicks());
		assertEquals(0, c.combatLockTicks());
		assertEquals(false, c.blockInLava());
		assertEquals(false, c.hudEnabled());
		assertEquals(List.of(banned), c.bannedPlayers(), "gesperrte Spieler bleiben erhalten");
	}

	@Test
	void invalidCombinationIsRejected() {
		ConfigDraft d = ConfigDraft.of(ModConfig.DEFAULT);
		d.warnSecondSeconds = 30; // groesser als die erste Warnung
		assertThrows(IllegalArgumentException.class, d::toConfig);
		ConfigDraft e = ConfigDraft.of(ModConfig.DEFAULT);
		e.minStartFood = 6; // nicht ueber der Untergrenze 6
		assertThrows(IllegalArgumentException.class, e::toConfig);
		ConfigDraft f = ConfigDraft.of(ModConfig.DEFAULT);
		f.xpPerBlockHorizontal = -1;
		assertThrows(IllegalArgumentException.class, f::toConfig);
	}
}
