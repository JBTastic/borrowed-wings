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
		assertEquals(d.get("correctionPerSecond").getAsDouble(), s.correctionPerSecond());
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
						case "expect" -> assertEquals(Spec.num(step.get(1)), s.display(), EPS, "Step " + i);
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
		double minStep = sim.get("minStepPerTick").getAsDouble();
		double maxStep = sim.get("maxStepPerTick").getAsDouble();
		CountdownSmoother s = new CountdownSmoother();
		s.target(truth);
		int updates = 0;
		for (int tick = 1; tick <= sim.get("ticks").getAsInt(); tick++) {
			truth -= TICK;
			double before = s.display();
			s.tick(TICK);
			if (tick % every == 0) {
				updates++;
				s.target(truth + (updates % 2 == 0 ? noise : -noise));
			}
			double step = before - s.display();
			if (step < minStep - EPS || step > maxStep + EPS) {
				throw new AssertionError("Tick " + tick + ": display dropped by " + step + " s");
			}
			double dev = Math.abs(s.display() - truth);
			if (dev > maxDev) {
				throw new AssertionError("Tick " + tick + ": deviation " + dev + " s");
			}
		}
	}

	@TestFactory
	Stream<DynamicTest> settlesAfterBehaviorChange() {
		JsonObject sim = SPEC.getAsJsonObject("settleSimulation");
		int every = sim.get("updateEvery").getAsInt();
		int settle = sim.get("settleTicks").getAsInt();
		double limit = SPEC.getAsJsonObject("defaults").get("deadZone").getAsDouble() + 0.1;
		List<DynamicTest> tests = new ArrayList<>();
		for (JsonElement el : sim.getAsJsonArray("cases")) {
			JsonObject c = el.getAsJsonObject();
			double start = c.get("start").getAsDouble();
			double truth0 = c.get("truth").getAsDouble();
			tests.add(DynamicTest.dynamicTest(start + " -> " + truth0, () -> {
				CountdownSmoother s = new CountdownSmoother();
				s.target(start);
				double truth = truth0;
				s.target(truth);
				for (int tick = 1; tick <= settle; tick++) {
					truth -= TICK;
					s.tick(TICK);
					if (tick % every == 0) {
						s.target(truth);
					}
				}
				double dev = Math.abs(s.display() - truth);
				if (dev > limit) {
					throw new AssertionError("after " + settle + " ticks still " + dev + " s off");
				}
			}));
		}
		return tests.stream();
	}
}
