package io.github.jbtastic.borrowedwings.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class CountdownSmootherTest {
	private static final double EPS = 1e-9;
	private static final double TICK = 0.05;
	private static final JsonObject SPEC = Spec.load("countdown.json");

	@Test
	void defaultsMatchSpec() {
		JsonObject d = SPEC.getAsJsonObject("defaults");
		CountdownSmoother s = new CountdownSmoother();
		assertEquals(d.get("deadZone").getAsDouble(), s.deadZone());
		assertEquals(d.get("snapAbsolute").getAsDouble(), s.snapAbsolute());
		assertEquals(d.get("snapRelative").getAsDouble(), s.snapRelative());
		assertEquals(d.get("blend").getAsDouble(), s.blend());
	}

	@TestFactory
	Stream<DynamicTest> scenarios() {
		List<DynamicTest> tests = new ArrayList<>();
		for (JsonElement el : SPEC.getAsJsonArray("scenarios")) {
			JsonObject sc = el.getAsJsonObject();
			tests.add(DynamicTest.dynamicTest(sc.get("name").getAsString(), () -> {
				CountdownSmoother s = new CountdownSmoother();
				int i = 0;
				for (JsonElement stepEl : sc.getAsJsonArray("steps")) {
					i++;
					JsonArray step = stepEl.getAsJsonArray();
					switch (step.get(0).getAsString()) {
						case "target" -> s.target(Spec.num(step.get(1)));
						case "tick" -> {
							for (int n = 0; n < step.get(1).getAsInt(); n++) {
								s.tick(TICK);
							}
						}
						case "expect" -> assertEquals(Spec.num(step.get(1)), s.display(), EPS, "Schritt " + i);
						default -> throw new IllegalArgumentException(step.toString());
					}
				}
			}));
		}
		return tests.stream();
	}

	@Test
	void noisyServerValuesGiveSteadyDisplay() {
		JsonObject sim = SPEC.getAsJsonObject("noiseSimulation");
		double truth = sim.get("start").getAsDouble();
		double noise = sim.get("noise").getAsDouble();
		int every = sim.get("updateEvery").getAsInt();
		double maxDev = sim.get("maxDeviation").getAsDouble();
		double maxJump = sim.get("maxJumpPerUpdate").getAsDouble();
		CountdownSmoother s = new CountdownSmoother();
		s.target(truth);
		int updates = 0;
		for (int tick = 1; tick <= sim.get("ticks").getAsInt(); tick++) {
			truth -= TICK;
			s.tick(TICK);
			if (tick % every == 0) {
				double before = s.display();
				updates++;
				s.target(truth + (updates % 2 == 0 ? noise : -noise));
				double jump = Math.abs(s.display() - before);
				if (jump > maxJump) {
					throw new AssertionError("Tick " + tick + ": Anzeige sprang um " + jump + " s");
				}
			}
			double dev = Math.abs(s.display() - truth);
			if (dev > maxDev) {
				throw new AssertionError("Tick " + tick + ": Abweichung " + dev + " s");
			}
		}
	}
}
