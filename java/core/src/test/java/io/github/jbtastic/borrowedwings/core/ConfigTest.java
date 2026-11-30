package io.github.jbtastic.borrowedwings.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class ConfigTest {
	private static final JsonObject SPEC = Spec.load("config.json");

	private static JsonElement path(JsonObject root, String dotted) {
		JsonElement cur = root;
		for (String part : dotted.split("\\.")) {
			cur = cur.getAsJsonObject().get(part);
			if (cur == null) {
				throw new AssertionError("Path missing in written JSON: " + dotted);
			}
		}
		return cur;
	}

	private static void assertSameValue(JsonElement expected, JsonElement actual, String where) {
		if (expected.isJsonPrimitive() && expected.getAsJsonPrimitive().isNumber()) {
			assertEquals(expected.getAsDouble(), actual.getAsDouble(), 1e-9, where);
		} else {
			assertEquals(expected, actual, where);
		}
	}

	@Test
	void defaultsWrittenMatchSpec() {
		JsonObject written = JsonParser.parseString(ConfigCodec.write(ModConfig.DEFAULT)).getAsJsonObject();
		JsonObject expected = SPEC.getAsJsonObject("defaults");
		for (Map.Entry<String, JsonElement> top : expected.entrySet()) {
			compareDeep(top.getValue(), written.get(top.getKey()), top.getKey());
		}
	}

	private static void compareDeep(JsonElement expected, JsonElement actual, String where) {
		if (actual == null) {
			throw new AssertionError("missing: " + where);
		}
		if (expected.isJsonObject()) {
			for (Map.Entry<String, JsonElement> e : expected.getAsJsonObject().entrySet()) {
				compareDeep(e.getValue(), actual.getAsJsonObject().get(e.getKey()), where + "." + e.getKey());
			}
		} else {
			assertSameValue(expected, actual, where);
		}
	}

	@TestFactory
	Stream<DynamicTest> cases() {
		List<DynamicTest> tests = new ArrayList<>();
		for (JsonElement el : SPEC.getAsJsonArray("cases")) {
			JsonObject c = el.getAsJsonObject();
			tests.add(DynamicTest.dynamicTest(c.get("name").getAsString(), () -> {
				ConfigCodec.Result result = ConfigCodec.parse(c.get("json").getAsString());
				assertEquals(c.get("warnings").getAsInt(), result.warnings().size(), "Warnings: " + result.warnings());
				JsonObject written = JsonParser.parseString(ConfigCodec.write(result.config())).getAsJsonObject();
				for (Map.Entry<String, JsonElement> e : c.getAsJsonObject("expect").entrySet()) {
					assertSameValue(e.getValue(), path(written, e.getKey()), e.getKey());
				}
				// Round trip: the written file yields the same config without warnings
				ConfigCodec.Result again = ConfigCodec.parse(ConfigCodec.write(result.config()));
				assertEquals(result.config(), again.config(), "Round trip");
				assertEquals(List.of(), again.warnings(), "Round trip without warnings");
			}));
		}
		return tests.stream();
	}

	@TestFactory
	Stream<DynamicTest> derived() {
		List<DynamicTest> tests = new ArrayList<>();
		for (JsonElement el : SPEC.getAsJsonArray("derived")) {
			JsonObject c = el.getAsJsonObject();
			tests.add(DynamicTest.dynamicTest(c.get("name").getAsString(), () -> {
				ModConfig config = ConfigCodec.parse(c.get("json").getAsString()).config();
				assertEquals(c.get("sinkTicks").getAsInt(), config.rules().sinkTicks(), "sink ticks");
				assertEquals(c.get("combatLockTicks").getAsInt(), config.combatLockTicks(), "combat lock ticks");
			}));
		}
		return tests.stream();
	}
}
