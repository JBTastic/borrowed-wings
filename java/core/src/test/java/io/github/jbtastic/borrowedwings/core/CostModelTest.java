package io.github.jbtastic.borrowedwings.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class CostModelTest {
	private static final double EPS = 1e-9;
	private static final JsonObject SPEC = Spec.load("costs.json");

	private static ResourceCosts costs(JsonObject o) {
		return new ResourceCosts(Spec.num(o.get("perSecond")), Spec.num(o.get("perBlockHorizontal")),
				Spec.num(o.get("perBlockUp")));
	}

	private static ResourceCosts costsOf(JsonElement e) {
		if (e.isJsonPrimitive()) {
			return switch (e.getAsString()) {
				case "xp" -> CostConfig.DEFAULT.xp();
				case "hunger" -> CostConfig.DEFAULT.hunger();
				default -> throw new IllegalArgumentException(e.getAsString());
			};
		}
		return costs(e.getAsJsonObject());
	}

	@Test
	void defaultsMatchSpec() {
		JsonObject d = SPEC.getAsJsonObject("defaults");
		assertEquals(costs(d.getAsJsonObject("xp")), CostConfig.DEFAULT.xp());
		assertEquals(costs(d.getAsJsonObject("hunger")), CostConfig.DEFAULT.hunger());
	}

	@TestFactory
	Stream<DynamicTest> cases() {
		List<DynamicTest> tests = new ArrayList<>();
		for (JsonElement el : SPEC.getAsJsonArray("cases")) {
			JsonObject c = el.getAsJsonObject();
			tests.add(DynamicTest.dynamicTest(c.get("name").getAsString(), () -> assertEquals(
					Spec.num(c.get("expect")),
					CostModel.cost(costsOf(c.get("costs")), Spec.num(c.get("seconds")),
							Spec.num(c.get("horizontal")), Spec.num(c.get("dy"))),
					EPS)));
		}
		return tests.stream();
	}

	@TestFactory
	Stream<DynamicTest> invalidInputs() {
		List<DynamicTest> tests = new ArrayList<>();
		for (JsonElement el : SPEC.getAsJsonArray("invalid")) {
			JsonObject c = el.getAsJsonObject();
			tests.add(DynamicTest.dynamicTest(c.get("name").getAsString(), () -> assertThrows(
					IllegalArgumentException.class,
					() -> CostModel.cost(costsOf(c.get("costs")), Spec.num(c.get("seconds")),
							Spec.num(c.get("horizontal")), Spec.num(c.get("dy"))))));
		}
		return tests.stream();
	}

	@TestFactory
	Stream<DynamicTest> invalidConfigs() {
		List<DynamicTest> tests = new ArrayList<>();
		for (JsonElement el : SPEC.getAsJsonArray("invalidConfig")) {
			JsonObject c = el.getAsJsonObject();
			tests.add(DynamicTest.dynamicTest(c.get("name").getAsString(),
					() -> assertThrows(IllegalArgumentException.class, () -> costs(c.getAsJsonObject("costs")))));
		}
		return tests.stream();
	}
}
