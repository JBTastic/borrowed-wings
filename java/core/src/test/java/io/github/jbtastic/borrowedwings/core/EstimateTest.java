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

	@TestFactory
	Stream<DynamicTest> rates() {
		return list("rates").stream().map(c -> DynamicTest.dynamicTest(c.get("name").getAsString(), () -> {
			RateEstimator est = new RateEstimator(c.get("window").getAsInt());
			for (JsonElement s : c.getAsJsonArray("samples")) {
				double v = s.getAsJsonArray().get(0).getAsDouble();
				int n = s.getAsJsonArray().get(1).getAsInt();
				for (int i = 0; i < n; i++) {
					est.add(v);
				}
			}
			assertEquals(Spec.num(c.get("expect")), est.ratePerSecond(), EPS);
		}));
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
