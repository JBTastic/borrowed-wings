mod common;

use borrowed_wings_core::{ResourceLimits, ResourceMode, resources};
use common::*;

const EPS: f64 = 1e-9;

fn label(c: &Value) -> String {
    format!("{} xp={} food={}", string(&c["mode"]), c["xp"], c["food"])
}

fn mode(c: &Value) -> ResourceMode {
    string(&c["mode"]).parse().unwrap()
}

#[test]
fn defaults_match_spec() {
    let spec = load("resources.json");
    let d = &spec["defaults"];
    let limits = ResourceLimits::new(
        int(&d["minStartXpPoints"]),
        int32(&d["minStartFood"]),
        int32(&d["foodFloor"]),
    )
    .unwrap();
    assert_eq!(limits, ResourceLimits::DEFAULT);
}

#[test]
fn plan() {
    let spec = load("resources.json");
    let xp_cost = num(&spec["planCosts"]["xp"]);
    let hunger_cost = num(&spec["planCosts"]["hunger"]);
    for c in array(&spec["plan"]) {
        let l = label(c);
        let charge = resources::plan(
            mode(c),
            int(&c["xp"]),
            int32(&c["food"]),
            &ResourceLimits::DEFAULT,
            xp_cost,
            hunger_cost,
        );
        let e = &c["expect"];
        assert_close(num(&e["xp"]), charge.xp, EPS, &format!("{l}: XP"));
        assert_close(
            num(&e["hunger"]),
            charge.hunger,
            EPS,
            &format!("{l}: hunger"),
        );
        assert_eq!(boolean(&e["empty"]), charge.empty, "{l}: empty");
    }
}

#[test]
fn can_start() {
    let spec = load("resources.json");
    for c in array(&spec["canStart"]) {
        let actual = resources::can_start(
            mode(c),
            int(&c["xp"]),
            int32(&c["food"]),
            &ResourceLimits::DEFAULT,
        );
        assert_eq!(boolean(&c["expect"]), actual, "{}", label(c));
    }
}

#[test]
fn invalid_limits() {
    let spec = load("resources.json");
    for c in array(&spec["invalidLimits"]) {
        let result = ResourceLimits::new(
            int(&c["minStartXpPoints"]),
            int32(&c["minStartFood"]),
            int32(&c["foodFloor"]),
        );
        assert!(result.is_err(), "{}", string(&c["name"]));
    }
}
