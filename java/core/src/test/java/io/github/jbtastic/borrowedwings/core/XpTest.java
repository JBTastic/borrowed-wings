package io.github.jbtastic.borrowedwings.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;

class XpTest {
	private static final double EPS = 1e-9;
	private static final JsonObject SPEC = Spec.load("xp.json");

	private static List<JsonObject> list(String key) {
		List<JsonObject> out = new ArrayList<>();
		for (JsonElement e : SPEC.getAsJsonArray(key)) {
			out.add(e.getAsJsonObject());
		}
		return out;
	}

	@TestFactory
	Stream<DynamicTest> pointsForNextLevel() {
		return list("pointsForNextLevel").stream().map(c -> DynamicTest.dynamicTest("Level " + c.get("level"),
				() -> assertEquals(c.get("expect").getAsInt(), XpMath.pointsForNextLevel(c.get("level").getAsInt()))));
	}

	@TestFactory
	Stream<DynamicTest> totalPointsForLevel() {
		return list("totalPointsForLevel").stream().map(c -> DynamicTest.dynamicTest("Level " + c.get("level"),
				() -> assertEquals(c.get("expect").getAsLong(), XpMath.totalPointsForLevel(c.get("level").getAsInt()))));
	}

	@TestFactory
	Stream<DynamicTest> levelForTotalPoints() {
		return list("levelForTotalPoints").stream().map(c -> DynamicTest.dynamicTest("Punkte " + c.get("total"), () -> {
			long total = c.get("total").getAsLong();
			assertEquals(c.get("level").getAsInt(), XpMath.levelForTotalPoints(total), "Level");
			assertEquals(c.get("intoLevel").getAsLong(), XpMath.pointsIntoLevel(total), "Punkte im Level");
		}));
	}

	@Test
	void totalIsSumOfStepsAndRoundTrips() {
		long sum = 0;
		for (int level = 0; level <= 300; level++) {
			assertEquals(sum, XpMath.totalPointsForLevel(level), "Summe bis Level " + level);
			assertEquals(level, XpMath.levelForTotalPoints(sum), "Rueckrechnung Level " + level);
			assertEquals(level - (level == 0 ? 0 : 1), XpMath.levelForTotalPoints(Math.max(0, sum - 1)), "knapp darunter");
			sum += XpMath.pointsForNextLevel(level);
		}
	}

	@Test
	void negativeInputsRejected() {
		for (JsonElement e : SPEC.getAsJsonArray("invalidLevels")) {
			int level = e.getAsInt();
			assertThrows(IllegalArgumentException.class, () -> XpMath.pointsForNextLevel(level));
			assertThrows(IllegalArgumentException.class, () -> XpMath.totalPointsForLevel(level));
		}
		assertThrows(IllegalArgumentException.class, () -> XpMath.levelForTotalPoints(-1));
	}

	private static boolean apply(XpAccount account, JsonArray charges) {
		boolean last = true;
		for (JsonElement ch : charges) {
			JsonArray pair = ch.getAsJsonArray();
			double cost = Spec.num(pair.get(0));
			int times = pair.get(1).getAsInt();
			for (int i = 0; i < times; i++) {
				last = account.charge(cost);
			}
		}
		return last;
	}

	@TestFactory
	Stream<DynamicTest> accounts() {
		return list("accounts").stream().map(c -> DynamicTest.dynamicTest(c.get("name").getAsString(), () -> {
			XpAccount account = new XpAccount(c.get("start").getAsLong());
			boolean lastPaid = apply(account, c.getAsJsonArray("charges"));
			assertEquals(c.get("points").getAsLong(), account.points(), "Punkte");
			assertEquals(Spec.num(c.get("fraction")), account.pendingFraction(), EPS, "Bruchteil");
			assertEquals(c.get("lastPaid").getAsBoolean(), lastPaid, "letzte Zahlung");
			assertEquals(c.get("empty").getAsBoolean(), account.isEmpty(), "leer");
			assertEquals(Spec.num(c.get("available")), account.available(), EPS, "verfuegbar");
		}));
	}

	@TestFactory
	Stream<DynamicTest> invalidAccounts() {
		return list("invalidAccounts").stream().map(c -> DynamicTest.dynamicTest(c.get("name").getAsString(),
				() -> assertThrows(IllegalArgumentException.class, () -> {
					XpAccount account = new XpAccount(c.get("start").getAsLong());
					apply(account, c.getAsJsonArray("charges"));
				})));
	}
}
