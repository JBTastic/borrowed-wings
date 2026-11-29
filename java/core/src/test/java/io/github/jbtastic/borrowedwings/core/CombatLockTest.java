package io.github.jbtastic.borrowedwings.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class CombatLockTest {
	private static final JsonObject SPEC = Spec.load("combat.json");

	@Test
	void defaultsMatchSpec() {
		JsonObject d = SPEC.getAsJsonObject("defaults");
		assertEquals(d.get("lockTicks").getAsInt(), CombatLock.DEFAULT_LOCK_TICKS);
		assertEquals(d.get("attackLocks").getAsBoolean(), CombatLock.DEFAULT_ATTACK_LOCKS);
	}

	@TestFactory
	Stream<DynamicTest> cases() {
		List<DynamicTest> tests = new ArrayList<>();
		for (JsonElement el : SPEC.getAsJsonArray("cases")) {
			JsonObject c = el.getAsJsonObject();
			tests.add(DynamicTest.dynamicTest(c.get("name").getAsString(), () -> {
				CombatLock lock = new CombatLock(c.get("lockTicks").getAsInt(), c.get("attackLocks").getAsBoolean());
				c.getAsJsonArray("damaged").forEach(t -> lock.onDamagedByEntity(t.getAsLong()));
				c.getAsJsonArray("attacked").forEach(t -> lock.onAttack(t.getAsLong()));
				for (JsonElement chk : c.getAsJsonArray("checks")) {
					long tick = chk.getAsJsonArray().get(0).getAsLong();
					boolean locked = chk.getAsJsonArray().get(1).getAsBoolean();
					assertEquals(locked, lock.isLocked(tick), "Tick " + tick);
				}
			}));
		}
		return tests.stream();
	}
}
