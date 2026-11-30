package io.github.jbtastic.borrowedwings.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

class EstimateTest {
	private static final double EPS = 1e-9;
	private static final JsonObject SPEC = Spec.load("estimate.json");

	private static List<JsonObject> list(String key) {
		List<JsonObject> out = new ArrayList<>();
		for (JsonElement e : SPEC.getAsJsonArray(key)) {
			out.add(e.getAsJsonObject());
		}
		return out;
	}

	private static List<Double> values(JsonObject c, String key) {
		List<Double> out = new ArrayList<>();
		for (JsonElement e : c.getAsJsonArray(key)) {
			out.add(e.getAsDouble());
		}
		return out;
	}

	@org.junit.jupiter.api.Test
	void motionDefaultsMatchSpec() {
		JsonObject d = SPEC.getAsJsonObject("motion").getAsJsonObject("defaults");
		assertEquals(d.get("window").getAsInt(), MotionPredictor.DEFAULT_WINDOW);
		assertEquals(d.get("minWindow").getAsInt(), MotionPredictor.MIN_WINDOW);
		assertEquals(d.get("horizontalFriction").getAsDouble(), MotionPredictor.HORIZONTAL_FRICTION);
		assertEquals(d.get("verticalFriction").getAsDouble(), MotionPredictor.VERTICAL_FRICTION);
	}

	@TestFactory
	Stream<DynamicTest> motion() {
		List<DynamicTest> tests = new ArrayList<>();
		for (JsonElement el : SPEC.getAsJsonObject("motion").getAsJsonArray("cases")) {
			JsonObject c = el.getAsJsonObject();
			tests.add(DynamicTest.dynamicTest(c.get("name").getAsString(), () -> {
				MotionPredictor p = new MotionPredictor();
				List<Double> h = values(c, "horizontal");
				List<Double> v = values(c, "vertical");
				for (int i = 0; i < h.size(); i++) {
					p.add(h.get(i), v.get(i));
				}
				assertEquals(Spec.num(c.get("expectHorizontal")), p.horizontal(), EPS, "horizontal");
				assertEquals(Spec.num(c.get("expectVertical")), p.vertical(), EPS, "vertical");
			}));
		}
		return tests.stream();
	}

	@org.junit.jupiter.api.Test
	void hoverCountsDownEvenly() {
		JsonObject sim = SPEC.getAsJsonObject("hoverSimulation");
		XpAccount account = new XpAccount(sim.get("startPoints").getAsLong());
		MotionPredictor motion = new MotionPredictor();
		ResourceCosts costs = new ResourceCosts(sim.get("perSecond").getAsDouble(), 0.15, 0.25);
		int warmup = sim.get("warmupTicks").getAsInt();
		double min = sim.get("minStepSeconds").getAsDouble();
		double max = sim.get("maxStepSeconds").getAsDouble();
		double previous = Double.NaN;
		for (int tick = 0; tick < warmup + sim.get("ticks").getAsInt(); tick++) {
			account.charge(CostModel.cost(costs, 0.05, 0, 0));
			motion.add(0, 0);
			double remaining = Remaining.seconds(ResourceMode.XP, account.available(), 0, motion.ratePerSecond(costs), 0);
			if (tick > warmup) {
				double step = previous - remaining;
				if (step < min || step > max) {
					throw new AssertionError("Tick " + tick + ": remaining time dropped by " + step + " s (expected ~0.05)");
				}
			}
			previous = remaining;
		}
	}

	@TestFactory
	Stream<DynamicTest> hungerAvailable() {
		return list("hungerAvailable").stream().map(c -> DynamicTest.dynamicTest(c.toString(), () -> assertEquals(
				Spec.num(c.get("expect")),
				Remaining.hungerAvailable(c.get("food").getAsInt(), c.get("saturation").getAsFloat(),
						c.get("exhaustion").getAsFloat(), c.get("floor").getAsInt()),
				1e-6)));
	}

	@TestFactory
	Stream<DynamicTest> remaining() {
		return list("remaining").stream().map(c -> DynamicTest.dynamicTest(c.toString(), () -> assertEquals(
				Spec.num(c.get("expect")),
				Remaining.seconds(ResourceMode.valueOf(c.get("mode").getAsString()), c.get("xp").getAsDouble(),
						c.get("hunger").getAsDouble(), c.get("xpRate").getAsDouble(), c.get("hungerRate").getAsDouble()),
				EPS)));
	}
}
