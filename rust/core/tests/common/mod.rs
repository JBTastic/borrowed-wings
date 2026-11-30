//! Loads the shared spec files from `spec/` at the repository root.
#![allow(dead_code)]

use std::path::PathBuf;

pub use serde_json::Value;

pub fn load(file: &str) -> Value {
    let path = PathBuf::from(env!("CARGO_MANIFEST_DIR"))
        .join("../../spec")
        .join(file);
    let text = std::fs::read_to_string(&path)
        .unwrap_or_else(|e| panic!("Spec file not readable: {}: {e}", path.display()));
    serde_json::from_str(&text).unwrap_or_else(|e| panic!("Spec file invalid: {file}: {e}"))
}

/// Number that may also be given as a "NaN"/"Infinity" string.
pub fn num(v: &Value) -> f64 {
    match v {
        Value::String(s) => match s.as_str() {
            "NaN" => f64::NAN,
            "Infinity" => f64::INFINITY,
            "-Infinity" => f64::NEG_INFINITY,
            other => other
                .parse()
                .unwrap_or_else(|_| panic!("not a number: {other}")),
        },
        _ => v.as_f64().unwrap_or_else(|| panic!("not a number: {v}")),
    }
}

pub fn int(v: &Value) -> i64 {
    v.as_i64().unwrap_or_else(|| panic!("not an integer: {v}"))
}

pub fn int32(v: &Value) -> i32 {
    i32::try_from(int(v)).unwrap_or_else(|_| panic!("not an int: {v}"))
}

pub fn boolean(v: &Value) -> bool {
    v.as_bool().unwrap_or_else(|| panic!("not a boolean: {v}"))
}

pub fn string(v: &Value) -> &str {
    v.as_str().unwrap_or_else(|| panic!("not a string: {v}"))
}

pub fn array(v: &Value) -> &Vec<Value> {
    v.as_array().unwrap_or_else(|| panic!("not an array: {v}"))
}

/// Like JUnit's `assertEquals(double, double, delta)`: equal bits (NaN, infinity) or within delta.
pub fn assert_close(expected: f64, actual: f64, delta: f64, what: &str) {
    let ok = expected.to_bits() == actual.to_bits()
        || (expected.is_nan() && actual.is_nan())
        || (expected - actual).abs() <= delta;
    assert!(
        ok,
        "{what}: expected {expected}, got {actual} (delta {delta})"
    );
}
