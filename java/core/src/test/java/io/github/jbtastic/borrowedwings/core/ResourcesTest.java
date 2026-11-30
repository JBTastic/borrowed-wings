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

class ResourcesTest {
	private static final double EPS = 1e-9;
	private static final JsonObject SPEC = Spec.load("resources.json");

	private static List<JsonObject> list(String key) {
		List<JsonObject> out = new ArrayList<>();
		for (JsonElement e : SPEC.getAsJsonArray(key)) {
			out.add(e.getAsJsonObject());
		}
		return out;
	}

	private static String label(JsonObject c) {
		return c.get("mode").getAsString() + " xp=" + c.get("xp") + " food=" + c.get("food");
	}

	@Test
	void defaultsMatchSpec() {
		JsonObject d = SPEC.getAsJsonObject("defaults");
		assertEquals(new ResourceLimits(d.get("minStartXpPoints").getAsLong(), d.get("minStartFood").getAsInt(),
				d.get("foodFloor").getAsInt()), ResourceLimits.DEFAULT);
	}

	@TestFactory
	Stream<DynamicTest> plan() {
		JsonObject costs = SPEC.getAsJsonObject("planCosts");
		double xpCost = costs.get("xp").getAsDouble();
		double hungerCost = costs.get("hunger").getAsDouble();
		return list("plan").stream().map(c -> DynamicTest.dynamicTest(label(c), () -> {
			Charge charge = Resources.plan(ResourceMode.valueOf(c.get("mode").getAsString()),
					c.get("xp").getAsLong(), c.get("food").getAsInt(), ResourceLimits.DEFAULT, xpCost, hungerCost);
			JsonObject e = c.getAsJsonObject("expect");
			assertEquals(e.get("xp").getAsDouble(), charge.xp(), EPS, "XP");
			assertEquals(e.get("hunger").getAsDouble(), charge.hunger(), EPS, "Hunger");
			assertEquals(e.get("empty").getAsBoolean(), charge.empty(), "empty");
		}));
	}

	@TestFactory
	Stream<DynamicTest> canStart() {
		return list("canStart").stream().map(c -> DynamicTest.dynamicTest(label(c), () -> assertEquals(
				c.get("expect").getAsBoolean(),
				Resources.canStart(ResourceMode.valueOf(c.get("mode").getAsString()), c.get("xp").getAsLong(),
						c.get("food").getAsInt(), ResourceLimits.DEFAULT))));
	}

	@TestFactory
	Stream<DynamicTest> invalidLimits() {
		return list("invalidLimits").stream().map(c -> DynamicTest.dynamicTest(c.get("name").getAsString(),
				() -> assertThrows(IllegalArgumentException.class, () -> new ResourceLimits(
						c.get("minStartXpPoints").getAsLong(), c.get("minStartFood").getAsInt(),
						c.get("foodFloor").getAsInt()))));
	}
}
