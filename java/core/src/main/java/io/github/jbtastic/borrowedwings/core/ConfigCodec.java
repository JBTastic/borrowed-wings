package io.github.jbtastic.borrowedwings.core;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Liest und schreibt die Config-Datei (JSON). Fehlende Felder bekommen den Standardwert;
 * ungueltige Werte fallen mit einer Warnung auf den Standard zurueck, damit ein Tippfehler
 * nie den Server am Starten hindert.
 */
public final class ConfigCodec {
	private ConfigCodec() {
	}

	public record Result(ModConfig config, List<String> warnings) {
		public Result {
			warnings = List.copyOf(warnings);
		}
	}

	public static Result parse(String json) {
		List<String> w = new ArrayList<>();
		JsonObject root;
		try {
			JsonElement parsed = JsonParser.parseString(json);
			if (!parsed.isJsonObject()) {
				throw new IllegalArgumentException("kein JSON-Objekt");
			}
			root = parsed.getAsJsonObject();
		} catch (RuntimeException e) {
			w.add("Config-Datei ist kein gueltiges JSON, nutze Standardwerte (" + e.getMessage() + ")");
			return new Result(ModConfig.DEFAULT, w);
		}
		ModConfig d = ModConfig.DEFAULT;

		ResourceMode mode = readMode(root, d.mode(), w);

		JsonObject costs = object(root, "costs", "costs", w);
		ResourceCosts xp = readCosts(object(costs, "xp", "costs.xp", w), d.costs().xp(), "costs.xp", w);
		ResourceCosts hunger = readCosts(object(costs, "hunger", "costs.hunger", w), d.costs().hunger(), "costs.hunger", w);

		JsonObject limitsObj = object(root, "limits", "limits", w);
		ResourceLimits limits;
		try {
			limits = new ResourceLimits(
					readLong(limitsObj, "minStartXpPoints", d.limits().minStartXpPoints(), "limits.minStartXpPoints", w),
					(int) readLong(limitsObj, "minStartFood", d.limits().minStartFood(), "limits.minStartFood", w),
					(int) readLong(limitsObj, "foodFloor", d.limits().foodFloor(), "limits.foodFloor", w));
		} catch (IllegalArgumentException e) {
			w.add("limits ungueltig, nutze Standardwerte: " + e.getMessage());
			limits = d.limits();
		}

		JsonObject warnings = object(root, "warnings", "warnings", w);
		double warnFirst = readDouble(warnings, "firstSeconds", d.warnFirstSeconds(), "warnings.firstSeconds", w);
		double warnSecond = readDouble(warnings, "secondSeconds", d.warnSecondSeconds(), "warnings.secondSeconds", w);
		if (warnSecond > warnFirst) {
			w.add("warnings: secondSeconds muss <= firstSeconds sein, nutze Standardwerte");
			warnFirst = d.warnFirstSeconds();
			warnSecond = d.warnSecondSeconds();
		}

		double sink = readDouble(root, "sinkSeconds", d.sinkSeconds(), "sinkSeconds", w);

		JsonObject combat = object(root, "combat", "combat", w);
		double lock = readDouble(combat, "lockSeconds", d.combatLockSeconds(), "combat.lockSeconds", w);
		boolean attackLocks = readBool(combat, "attackLocks", d.attackLocks(), "combat.attackLocks", w);

		JsonObject restrictions = object(root, "restrictions", "restrictions", w);
		boolean water = readBool(restrictions, "water", d.blockInWater(), "restrictions.water", w);
		boolean lava = readBool(restrictions, "lava", d.blockInLava(), "restrictions.lava", w);
		boolean riding = readBool(restrictions, "riding", d.blockWhileRiding(), "restrictions.riding", w);

		List<UUID> banned = readUuids(root, "bannedPlayers", w);

		JsonObject hud = object(root, "hud", "hud", w);
		boolean hudEnabled = readBool(hud, "enabled", d.hudEnabled(), "hud.enabled", w);

		ModConfig config = new ModConfig(mode, new CostConfig(xp, hunger), limits, warnFirst, warnSecond, sink, lock,
				attackLocks, water, lava, riding, banned, hudEnabled);
		return new Result(config, w);
	}

	public static String write(ModConfig c) {
		JsonObject root = new JsonObject();
		root.addProperty("mode", c.mode().name());
		JsonObject costs = new JsonObject();
		costs.add("xp", costs(c.costs().xp()));
		costs.add("hunger", costs(c.costs().hunger()));
		root.add("costs", costs);
		JsonObject limits = new JsonObject();
		limits.addProperty("minStartXpPoints", c.limits().minStartXpPoints());
		limits.addProperty("minStartFood", c.limits().minStartFood());
		limits.addProperty("foodFloor", c.limits().foodFloor());
		root.add("limits", limits);
		JsonObject warnings = new JsonObject();
		warnings.addProperty("firstSeconds", c.warnFirstSeconds());
		warnings.addProperty("secondSeconds", c.warnSecondSeconds());
		root.add("warnings", warnings);
		root.addProperty("sinkSeconds", c.sinkSeconds());
		JsonObject combat = new JsonObject();
		combat.addProperty("lockSeconds", c.combatLockSeconds());
		combat.addProperty("attackLocks", c.attackLocks());
		root.add("combat", combat);
		JsonObject restrictions = new JsonObject();
		restrictions.addProperty("water", c.blockInWater());
		restrictions.addProperty("lava", c.blockInLava());
		restrictions.addProperty("riding", c.blockWhileRiding());
		root.add("restrictions", restrictions);
		JsonArray banned = new JsonArray();
		c.bannedPlayers().forEach(id -> banned.add(id.toString()));
		root.add("bannedPlayers", banned);
		JsonObject hud = new JsonObject();
		hud.addProperty("enabled", c.hudEnabled());
		root.add("hud", hud);
		return new GsonBuilder().setPrettyPrinting().create().toJson(root);
	}

	private static JsonObject costs(ResourceCosts r) {
		JsonObject o = new JsonObject();
		o.addProperty("perSecond", r.perSecond());
		o.addProperty("perBlockHorizontal", r.perBlockHorizontal());
		o.addProperty("perBlockUp", r.perBlockUp());
		return o;
	}

	private static JsonObject object(JsonObject parent, String key, String path, List<String> w) {
		JsonElement e = parent.get(key);
		if (e == null) {
			return new JsonObject();
		}
		if (!e.isJsonObject()) {
			w.add(path + " muss ein Objekt sein, nutze Standardwerte");
			return new JsonObject();
		}
		return e.getAsJsonObject();
	}

	private static ResourceMode readMode(JsonObject o, ResourceMode def, List<String> w) {
		JsonElement e = o.get("mode");
		if (e == null) {
			return def;
		}
		if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isString()) {
			try {
				return ResourceMode.valueOf(e.getAsString());
			} catch (IllegalArgumentException ignored) {
				// unten Warnung
			}
		}
		w.add("mode ungueltig (" + e + "), erlaubt: XP, HUNGER, XP_THEN_HUNGER, HUNGER_THEN_XP, BOTH");
		return def;
	}

	private static ResourceCosts readCosts(JsonObject o, ResourceCosts def, String path, List<String> w) {
		return new ResourceCosts(
				readDouble(o, "perSecond", def.perSecond(), path + ".perSecond", w),
				readDouble(o, "perBlockHorizontal", def.perBlockHorizontal(), path + ".perBlockHorizontal", w),
				readDouble(o, "perBlockUp", def.perBlockUp(), path + ".perBlockUp", w));
	}

	/** Endliche Zahl &gt;= 0. */
	private static double readDouble(JsonObject o, String key, double def, String path, List<String> w) {
		JsonElement e = o.get(key);
		if (e == null) {
			return def;
		}
		if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
			double v = e.getAsDouble();
			if (Double.isFinite(v) && v >= 0) {
				return v;
			}
		}
		w.add(path + " muss eine Zahl >= 0 sein (war " + e + "), nutze " + def);
		return def;
	}

	private static long readLong(JsonObject o, String key, long def, String path, List<String> w) {
		JsonElement e = o.get(key);
		if (e == null) {
			return def;
		}
		if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isNumber()) {
			double v = e.getAsDouble();
			if (v == Math.rint(v) && Math.abs(v) < 1e15) {
				return (long) v;
			}
		}
		w.add(path + " muss eine ganze Zahl sein (war " + e + "), nutze " + def);
		return def;
	}

	private static boolean readBool(JsonObject o, String key, boolean def, String path, List<String> w) {
		JsonElement e = o.get(key);
		if (e == null) {
			return def;
		}
		if (e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean()) {
			return e.getAsBoolean();
		}
		w.add(path + " muss true oder false sein (war " + e + "), nutze " + def);
		return def;
	}

	private static List<UUID> readUuids(JsonObject o, String key, List<String> w) {
		JsonElement e = o.get(key);
		List<UUID> out = new ArrayList<>();
		if (e == null) {
			return out;
		}
		if (!e.isJsonArray()) {
			w.add(key + " muss eine Liste sein, wird ignoriert");
			return out;
		}
		for (JsonElement item : e.getAsJsonArray()) {
			try {
				if (!(item instanceof JsonPrimitive p) || !p.isString()) {
					throw new IllegalArgumentException("kein Text");
				}
				UUID id = UUID.fromString(p.getAsString());
				if (!out.contains(id)) {
					out.add(id);
				}
			} catch (IllegalArgumentException ex) {
				w.add(key + ": ungueltige UUID " + item + " wird ignoriert");
			}
		}
		return out;
	}
}
