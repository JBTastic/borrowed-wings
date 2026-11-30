mod common;

use borrowed_wings_core::{ModConfig, config_codec};
use common::*;

fn path<'a>(root: &'a Value, dotted: &str) -> &'a Value {
    let mut cur = root;
    for part in dotted.split('.') {
        cur = cur
            .as_object()
            .and_then(|o| o.get(part))
            .unwrap_or_else(|| panic!("Path missing in written JSON: {dotted}"));
    }
    cur
}

fn assert_same_value(expected: &Value, actual: &Value, where_: &str) {
    if expected.is_number() {
        assert_close(num(expected), num(actual), 1e-9, where_);
    } else {
        assert_eq!(expected, actual, "{where_}");
    }
}

fn compare_deep(expected: &Value, actual: Option<&Value>, where_: &str) {
    let actual = actual.unwrap_or_else(|| panic!("missing: {where_}"));
    if let Some(obj) = expected.as_object() {
        for (k, v) in obj {
            compare_deep(
                v,
                actual.as_object().and_then(|a| a.get(k)),
                &format!("{where_}.{k}"),
            );
        }
    } else {
        assert_same_value(expected, actual, where_);
    }
}

fn written(config: &ModConfig) -> Value {
    serde_json::from_str(&config_codec::write(config)).expect("written config is valid JSON")
}

#[test]
fn defaults_written_match_spec() {
    let spec = load("config.json");
    let w = written(&ModConfig::default());
    for (key, value) in spec["defaults"].as_object().unwrap() {
        compare_deep(value, w.get(key), key);
    }
}

#[test]
fn cases() {
    let spec = load("config.json");
    for c in array(&spec["cases"]) {
        let name = string(&c["name"]);
        let result = config_codec::parse(string(&c["json"]));
        assert_eq!(
            int(&c["warnings"]) as usize,
            result.warnings.len(),
            "{name}: warnings: {:?}",
            result.warnings
        );
        let w = written(&result.config);
        for (key, value) in c["expect"].as_object().unwrap() {
            assert_same_value(value, path(&w, key), &format!("{name}: {key}"));
        }
        // Round trip: the written file yields the same config without warnings
        let again = config_codec::parse(&config_codec::write(&result.config));
        assert_eq!(result.config, again.config, "{name}: round trip");
        assert!(
            again.warnings.is_empty(),
            "{name}: round trip without warnings: {:?}",
            again.warnings
        );
    }
}

#[test]
fn derived() {
    let spec = load("config.json");
    for c in array(&spec["derived"]) {
        let name = string(&c["name"]);
        let config = config_codec::parse(string(&c["json"])).config;
        assert_eq!(
            int32(&c["sinkTicks"]),
            config.rules().sink_ticks(),
            "{name}: sink ticks"
        );
        assert_eq!(
            int32(&c["combatLockTicks"]),
            config.combat_lock_ticks(),
            "{name}: combat lock ticks"
        );
    }
}
