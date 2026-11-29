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

class FlightSessionTest {
	private static final JsonObject SPEC = Spec.load("flight.json");

	private static FlightRules rules(JsonObject o) {
		return new FlightRules(o.get("warnFirstSeconds").getAsDouble(), o.get("warnSecondSeconds").getAsDouble(),
				o.get("sinkTicks").getAsInt(), o.get("rearmMargin").getAsDouble());
	}

	private static FlightInput input(JsonObject overrides) {
		JsonObject d = SPEC.getAsJsonObject("inputDefaults").deepCopy();
		for (String key : overrides.keySet()) {
			d.add(key, overrides.get(key));
		}
		return new FlightInput(d.get("flying").getAsBoolean(), d.get("canStart").getAsBoolean(),
				d.get("empty").getAsBoolean(), Spec.num(d.get("remaining")), d.get("restricted").getAsBoolean(),
				d.get("onGround").getAsBoolean());
	}

	@Test
	void defaultsMatchSpec() {
		assertEquals(rules(SPEC.getAsJsonObject("defaults")), FlightRules.DEFAULT);
	}

	@TestFactory
	Stream<DynamicTest> scenarios() {
		List<DynamicTest> tests = new ArrayList<>();
		for (JsonElement el : SPEC.getAsJsonArray("scenarios")) {
			JsonObject sc = el.getAsJsonObject();
			tests.add(DynamicTest.dynamicTest(sc.get("name").getAsString(), () -> {
				FlightSession session = new FlightSession(FlightRules.DEFAULT);
				int stepNo = 0;
				for (JsonElement stepEl : sc.getAsJsonArray("steps")) {
					stepNo++;
					JsonObject step = stepEl.getAsJsonObject();
					int repeat = step.has("repeat") ? step.get("repeat").getAsInt() : 1;
					FlightInput in = input(step.getAsJsonObject("input"));
					List<String> events = new ArrayList<>();
					FlightOutput out = null;
					for (int i = 0; i < repeat; i++) {
						out = session.tick(in);
						out.events().forEach(ev -> events.add(ev.name()));
					}
					JsonObject e = step.getAsJsonObject("expect");
					String where = "Schritt " + stepNo;
					assertEquals(e.get("phase").getAsString(), out.phase().name(), where + ": Phase");
					assertEquals(e.get("mayFly").getAsBoolean(), out.mayFly(), where + ": mayFly");
					assertEquals(e.get("resetFall").getAsBoolean(), out.resetFallDistance(), where + ": Fallhoehe zuruecksetzen");
					List<String> expected = new ArrayList<>();
					step.getAsJsonArray("events").forEach(x -> expected.add(x.getAsString()));
					assertEquals(expected, events, where + ": Ereignisse");
				}
			}));
		}
		return tests.stream();
	}

	@TestFactory
	Stream<DynamicTest> invalidRules() {
		List<DynamicTest> tests = new ArrayList<>();
		for (JsonElement el : SPEC.getAsJsonArray("invalidRules")) {
			JsonObject c = el.getAsJsonObject();
			tests.add(DynamicTest.dynamicTest(c.get("name").getAsString(),
					() -> assertThrows(IllegalArgumentException.class, () -> rules(c))));
		}
		return tests.stream();
	}
}
