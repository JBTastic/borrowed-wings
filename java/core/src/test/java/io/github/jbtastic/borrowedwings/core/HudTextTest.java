package io.github.jbtastic.borrowedwings.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

class HudTextTest {
	private static final JsonObject SPEC = Spec.load("hud.json");

	@TestFactory
	Stream<DynamicTest> format() {
		List<DynamicTest> tests = new ArrayList<>();
		for (JsonElement el : SPEC.getAsJsonArray("format")) {
			JsonObject c = el.getAsJsonObject();
			tests.add(DynamicTest.dynamicTest(c.get("seconds").toString(), () -> assertEquals(
					c.get("expect").getAsString(), HudText.format(Spec.num(c.get("seconds"))))));
		}
		return tests.stream();
	}

	@TestFactory
	Stream<DynamicTest> level() {
		List<DynamicTest> tests = new ArrayList<>();
		for (JsonElement el : SPEC.getAsJsonArray("level")) {
			JsonObject c = el.getAsJsonObject();
			tests.add(DynamicTest.dynamicTest(c.get("seconds").toString(), () -> assertEquals(
					HudText.Level.valueOf(c.get("expect").getAsString()),
					HudText.level(Spec.num(c.get("seconds")), FlightRules.DEFAULT))));
		}
		return tests.stream();
	}
}
