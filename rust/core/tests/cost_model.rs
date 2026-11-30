mod common;

use borrowed_wings_core::{CostConfig, InvalidArgument, ResourceCosts};
use common::*;

const EPS: f64 = 1e-9;

fn costs(o: &Value) -> Result<ResourceCosts, InvalidArgument> {
    ResourceCosts::new(
        num(&o["perSecond"]),
        num(&o["perBlockHorizontal"]),
        num(&o["perBlockUp"]),
    )
}

fn costs_of(e: &Value) -> ResourceCosts {
    match e {
        Value::String(s) => match s.as_str() {
            "xp" => CostConfig::DEFAULT.xp,
            "hunger" => CostConfig::DEFAULT.hunger,
            other => panic!("{other}"),
        },
        _ => costs(e).unwrap(),
    }
}

fn cost(c: &Value) -> Result<f64, InvalidArgument> {
    costs_of(&c["costs"]).cost(num(&c["seconds"]), num(&c["horizontal"]), num(&c["dy"]))
}

#[test]
fn defaults_match_spec() {
    let spec = load("costs.json");
    let d = &spec["defaults"];
    assert_eq!(costs(&d["xp"]).unwrap(), CostConfig::DEFAULT.xp);
    assert_eq!(costs(&d["hunger"]).unwrap(), CostConfig::DEFAULT.hunger);
}

#[test]
fn cases() {
    let spec = load("costs.json");
    for c in array(&spec["cases"]) {
        assert_close(num(&c["expect"]), cost(c).unwrap(), EPS, string(&c["name"]));
    }
}

#[test]
fn invalid_inputs() {
    let spec = load("costs.json");
    for c in array(&spec["invalid"]) {
        assert!(cost(c).is_err(), "{}", string(&c["name"]));
    }
}

#[test]
fn invalid_configs() {
    let spec = load("costs.json");
    for c in array(&spec["invalidConfig"]) {
        assert!(costs(&c["costs"]).is_err(), "{}", string(&c["name"]));
    }
}
