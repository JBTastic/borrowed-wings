//! Reads and writes the config file (JSON).
//!
//! Missing fields get their default value; invalid values fall back to the default with a
//! warning, so a typo never keeps the server from starting. Unknown fields are ignored.

use super::json::{self, Map, Value};

use super::config::ModConfig;
use super::costs::{CostConfig, ResourceCosts};
use super::jmath::double_to_string;
use super::resources::{ResourceLimits, ResourceMode};
use super::uuid::Uuid;

/// Parsed config plus one warning per rejected value.
#[derive(Debug, Clone, PartialEq)]
pub struct ParseResult {
    pub config: ModConfig,
    pub warnings: Vec<String>,
}

type Obj<'a> = Option<&'a Map<String, Value>>;

/// Parses the config file; never fails (problems become warnings).
pub fn parse(text: &str) -> ParseResult {
    let mut w = Vec::new();
    let root = match json::from_str::<Value>(text) {
        Ok(Value::Object(map)) => map,
        Ok(_) => {
            w.push("Config file is not valid JSON, using defaults (not a JSON object)".to_owned());
            return ParseResult {
                config: ModConfig::default(),
                warnings: w,
            };
        }
        Err(e) => {
            w.push(format!(
                "Config file is not valid JSON, using defaults ({e})"
            ));
            return ParseResult {
                config: ModConfig::default(),
                warnings: w,
            };
        }
    };
    let root = Some(&root);
    let d = ModConfig::default();

    let mode = read_mode(root, d.mode(), &mut w);

    let costs = object(root, "costs", "costs", &mut w);
    let xp = read_costs(
        object(costs, "xp", "costs.xp", &mut w),
        &d.costs().xp,
        "costs.xp",
        &mut w,
    );
    let hunger = read_costs(
        object(costs, "hunger", "costs.hunger", &mut w),
        &d.costs().hunger,
        "costs.hunger",
        &mut w,
    );

    let limits_obj = object(root, "limits", "limits", &mut w);
    let dl = d.limits();
    let min_xp = read_long(
        limits_obj,
        "minStartXpPoints",
        dl.min_start_xp_points(),
        "limits.minStartXpPoints",
        &mut w,
    );
    // `(int)` casts like in Java (truncating bits)
    let min_food = read_long(
        limits_obj,
        "minStartFood",
        i64::from(dl.min_start_food()),
        "limits.minStartFood",
        &mut w,
    ) as i32;
    let floor = read_long(
        limits_obj,
        "foodFloor",
        i64::from(dl.food_floor()),
        "limits.foodFloor",
        &mut w,
    ) as i32;
    let limits = ResourceLimits::new(min_xp, min_food, floor).unwrap_or_else(|e| {
        w.push(format!("limits invalid, using defaults: {e}"));
        *dl
    });

    let warnings = object(root, "warnings", "warnings", &mut w);
    let mut warn_first = read_double(
        warnings,
        "firstSeconds",
        d.warn_first_seconds(),
        "warnings.firstSeconds",
        &mut w,
    );
    let mut warn_second = read_double(
        warnings,
        "secondSeconds",
        d.warn_second_seconds(),
        "warnings.secondSeconds",
        &mut w,
    );
    if warn_second > warn_first {
        w.push("warnings: secondSeconds must be <= firstSeconds, using defaults".to_owned());
        warn_first = d.warn_first_seconds();
        warn_second = d.warn_second_seconds();
    }

    let mut sink = read_double(root, "sinkSeconds", d.sink_seconds(), "sinkSeconds", &mut w);

    let combat = object(root, "combat", "combat", &mut w);
    let lock = read_double(
        combat,
        "lockSeconds",
        d.combat_lock_seconds(),
        "combat.lockSeconds",
        &mut w,
    );
    let attack_locks = read_bool(
        combat,
        "attackLocks",
        d.attack_locks(),
        "combat.attackLocks",
        &mut w,
    );

    let restrictions = object(root, "restrictions", "restrictions", &mut w);
    let water = read_bool(
        restrictions,
        "water",
        d.block_in_water(),
        "restrictions.water",
        &mut w,
    );
    let lava = read_bool(
        restrictions,
        "lava",
        d.block_in_lava(),
        "restrictions.lava",
        &mut w,
    );
    let riding = read_bool(
        restrictions,
        "riding",
        d.block_while_riding(),
        "restrictions.riding",
        &mut w,
    );

    let banned = read_uuids(root, "bannedPlayers", &mut w);

    let hud = object(root, "hud", "hud", &mut w);
    let hud_enabled = read_bool(hud, "enabled", d.hud_enabled(), "hud.enabled", &mut w);

    let costs = CostConfig { xp, hunger };
    let build = |sink: f64| {
        ModConfig::new(
            mode,
            costs,
            limits,
            warn_first,
            warn_second,
            sink,
            lock,
            attack_locks,
            water,
            lava,
            riding,
            banned.clone(),
            hud_enabled,
        )
    };
    // Only an absurdly large sinkSeconds (ticks overflowing an int) can still be rejected here;
    // Java would throw in that case, we fall back to the default sink duration instead.
    let config = build(sink).unwrap_or_else(|e| {
        w.push(format!(
            "sinkSeconds invalid ({e}), using {}",
            double_to_string(d.sink_seconds())
        ));
        sink = d.sink_seconds();
        build(sink).expect("all other values are validated")
    });
    ParseResult {
        config,
        warnings: w,
    }
}

/// Writes the config as pretty-printed JSON (2-space indent), all fields present, in the
/// field order of the Java writer. Built by hand (not with a derive) so the same code compiles
/// inside the Horizon mod, where only `serde_json` is available through `mod_api`.
pub fn write(c: &ModConfig) -> String {
    let mut out = JsonWriter::default();
    out.open('{');
    out.key("mode");
    out.string(c.mode().name());
    out.key("costs");
    out.open('{');
    for (name, costs) in [("xp", &c.costs().xp), ("hunger", &c.costs().hunger)] {
        out.key(name);
        write_costs(&mut out, costs);
    }
    out.close('}');
    out.key("limits");
    out.open('{');
    out.key("minStartXpPoints");
    out.raw(&c.limits().min_start_xp_points().to_string());
    out.key("minStartFood");
    out.raw(&c.limits().min_start_food().to_string());
    out.key("foodFloor");
    out.raw(&c.limits().food_floor().to_string());
    out.close('}');
    out.key("warnings");
    out.open('{');
    out.key("firstSeconds");
    out.number(c.warn_first_seconds());
    out.key("secondSeconds");
    out.number(c.warn_second_seconds());
    out.close('}');
    out.key("sinkSeconds");
    out.number(c.sink_seconds());
    out.key("combat");
    out.open('{');
    out.key("lockSeconds");
    out.number(c.combat_lock_seconds());
    out.key("attackLocks");
    out.raw(bool_text(c.attack_locks()));
    out.close('}');
    out.key("restrictions");
    out.open('{');
    out.key("water");
    out.raw(bool_text(c.block_in_water()));
    out.key("lava");
    out.raw(bool_text(c.block_in_lava()));
    out.key("riding");
    out.raw(bool_text(c.block_while_riding()));
    out.close('}');
    out.key("bannedPlayers");
    out.open('[');
    for id in c.banned_players() {
        out.item();
        out.string(&Uuid::to_string(id));
    }
    out.close(']');
    out.key("hud");
    out.open('{');
    out.key("enabled");
    out.raw(bool_text(c.hud_enabled()));
    out.close('}');
    out.close('}');
    out.text
}

fn write_costs(out: &mut JsonWriter, r: &ResourceCosts) {
    out.open('{');
    out.key("perSecond");
    out.number(r.per_second());
    out.key("perBlockHorizontal");
    out.number(r.per_block_horizontal());
    out.key("perBlockUp");
    out.number(r.per_block_up());
    out.close('}');
}

fn bool_text(b: bool) -> &'static str {
    if b { "true" } else { "false" }
}

/// Minimal pretty printer with the layout of `serde_json::to_string_pretty`: an empty
/// container stays on one line (`[]`), every entry on its own line, 2-space indent.
#[derive(Default)]
struct JsonWriter {
    text: String,
    /// Per open container: whether it has an entry yet.
    filled: Vec<bool>,
}

impl JsonWriter {
    fn open(&mut self, bracket: char) {
        self.text.push(bracket);
        self.filled.push(false);
    }

    fn close(&mut self, bracket: char) {
        let filled = self.filled.pop().expect("balanced");
        if filled {
            self.newline();
        }
        self.text.push(bracket);
    }

    /// Starts the next entry of the innermost container.
    fn item(&mut self) {
        let last = self.filled.last_mut().expect("inside a container");
        if *last {
            self.text.push(',');
        }
        *last = true;
        self.newline();
    }

    fn key(&mut self, key: &str) {
        self.item();
        self.string(key);
        self.text.push_str(": ");
    }

    fn newline(&mut self) {
        self.text.push('\n');
        for _ in 0..self.filled.len() {
            self.text.push_str("  ");
        }
    }

    fn string(&mut self, s: &str) {
        self.text
            .push_str(&json::to_string(s).expect("a string is always serializable"));
    }

    /// Same number format as serde_json (shortest round trip, `.0` for whole numbers).
    fn number(&mut self, v: f64) {
        self.text.push_str(
            &json::to_string(&v).expect("config numbers are finite and always serializable"),
        );
    }

    fn raw(&mut self, s: &str) {
        self.text.push_str(s);
    }
}

fn get<'a>(o: Obj<'a>, key: &str) -> Option<&'a Value> {
    o.and_then(|m| m.get(key))
}

/// Nested object; a missing key or a non-object (warning) gives an empty object.
fn object<'a>(parent: Obj<'a>, key: &str, path: &str, w: &mut Vec<String>) -> Obj<'a> {
    match get(parent, key) {
        None => None,
        Some(Value::Object(m)) => Some(m),
        Some(_) => {
            w.push(format!("{path} must be an object, using defaults"));
            None
        }
    }
}

fn read_mode(o: Obj<'_>, def: ResourceMode, w: &mut Vec<String>) -> ResourceMode {
    let Some(e) = get(o, "mode") else {
        return def;
    };
    if let Some(mode) = e.as_str().and_then(|s| s.parse().ok()) {
        return mode;
    }
    w.push(format!(
        "mode invalid ({e}), allowed: XP, HUNGER, XP_THEN_HUNGER, HUNGER_THEN_XP, BOTH"
    ));
    def
}

fn read_costs(o: Obj<'_>, def: &ResourceCosts, path: &str, w: &mut Vec<String>) -> ResourceCosts {
    let per_second = read_double(
        o,
        "perSecond",
        def.per_second(),
        &format!("{path}.perSecond"),
        w,
    );
    let per_block_horizontal = read_double(
        o,
        "perBlockHorizontal",
        def.per_block_horizontal(),
        &format!("{path}.perBlockHorizontal"),
        w,
    );
    let per_block_up = read_double(
        o,
        "perBlockUp",
        def.per_block_up(),
        &format!("{path}.perBlockUp"),
        w,
    );
    ResourceCosts::new(per_second, per_block_horizontal, per_block_up)
        .expect("read_double only returns finite values >= 0")
}

/// Finite number `>= 0`.
fn read_double(o: Obj<'_>, key: &str, def: f64, path: &str, w: &mut Vec<String>) -> f64 {
    let Some(e) = get(o, key) else {
        return def;
    };
    if let Some(v) = e.as_number().and_then(|n| n.as_f64())
        && v.is_finite()
        && v >= 0.0
    {
        return v;
    }
    w.push(format!(
        "{path} must be a number >= 0 (was {e}), using {}",
        double_to_string(def)
    ));
    def
}

/// Whole number with magnitude below 1e15 (`7.0` is accepted).
fn read_long(o: Obj<'_>, key: &str, def: i64, path: &str, w: &mut Vec<String>) -> i64 {
    let Some(e) = get(o, key) else {
        return def;
    };
    if let Some(v) = e.as_number().and_then(|n| n.as_f64())
        && v == v.round_ties_even()
        && v.abs() < 1e15
    {
        return v as i64;
    }
    w.push(format!(
        "{path} must be a whole number (was {e}), using {def}"
    ));
    def
}

fn read_bool(o: Obj<'_>, key: &str, def: bool, path: &str, w: &mut Vec<String>) -> bool {
    let Some(e) = get(o, key) else {
        return def;
    };
    if let Some(b) = e.as_bool() {
        return b;
    }
    w.push(format!(
        "{path} must be true or false (was {e}), using {def}"
    ));
    def
}

/// List of UUID strings; invalid entries are skipped with a warning, duplicates dropped.
fn read_uuids(o: Obj<'_>, key: &str, w: &mut Vec<String>) -> Vec<Uuid> {
    let mut out = Vec::new();
    let Some(e) = get(o, key) else {
        return out;
    };
    let Some(items) = e.as_array() else {
        w.push(format!("{key} must be a list, ignoring it"));
        return out;
    };
    for item in items {
        match item.as_str().map(Uuid::parse) {
            Some(Ok(id)) => {
                if !out.contains(&id) {
                    out.push(id);
                }
            }
            _ => w.push(format!("{key}: ignoring invalid UUID {item}")),
        }
    }
    out
}
