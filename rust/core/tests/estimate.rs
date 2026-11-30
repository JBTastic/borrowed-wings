mod common;

use borrowed_wings_core::{MotionPredictor, ResourceCosts, ResourceMode, XpAccount, remaining};
use common::*;

const EPS: f64 = 1e-9;

fn values(c: &Value, key: &str) -> Vec<f64> {
    array(&c[key]).iter().map(num).collect()
}

#[test]
fn motion_defaults_match_spec() {
    let spec = load("estimate.json");
    let d = &spec["motion"]["defaults"];
    assert_eq!(int(&d["window"]) as usize, MotionPredictor::DEFAULT_WINDOW);
    assert_eq!(int(&d["minWindow"]) as usize, MotionPredictor::MIN_WINDOW);
    assert_eq!(
        num(&d["horizontalFriction"]),
        MotionPredictor::HORIZONTAL_FRICTION
    );
    assert_eq!(
        num(&d["verticalFriction"]),
        MotionPredictor::VERTICAL_FRICTION
    );
}

#[test]
fn motion() {
    let spec = load("estimate.json");
    for c in array(&spec["motion"]["cases"]) {
        let name = string(&c["name"]);
        let mut p = MotionPredictor::new();
        let h = values(c, "horizontal");
        let v = values(c, "vertical");
        for i in 0..h.len() {
            p.add(h[i], v[i]).unwrap();
        }
        assert_close(
            num(&c["expectHorizontal"]),
            p.horizontal(),
            EPS,
            &format!("{name}: horizontal"),
        );
        assert_close(
            num(&c["expectVertical"]),
            p.vertical(),
            EPS,
            &format!("{name}: vertical"),
        );
    }
}

#[test]
fn motion_rejects_invalid_input() {
    assert!(MotionPredictor::with_window(MotionPredictor::MIN_WINDOW - 1).is_err());
    let mut p = MotionPredictor::new();
    assert!(p.add(-1.0, 0.0).is_err());
    assert!(p.add(0.0, f64::NAN).is_err());
}

#[test]
fn hover_counts_down_evenly() {
    let spec = load("estimate.json");
    let sim = &spec["hoverSimulation"];
    let mut account = XpAccount::new(int(&sim["startPoints"])).unwrap();
    let mut motion = MotionPredictor::new();
    let costs = ResourceCosts::new(num(&sim["perSecond"]), 0.15, 0.25).unwrap();
    let warmup = int(&sim["warmupTicks"]);
    let min = num(&sim["minStepSeconds"]);
    let max = num(&sim["maxStepSeconds"]);
    let mut previous = f64::NAN;
    for tick in 0..warmup + int(&sim["ticks"]) {
        account.charge(costs.cost(0.05, 0.0, 0.0).unwrap()).unwrap();
        motion.add(0.0, 0.0).unwrap();
        let rate = motion.rate_per_second(&costs).unwrap();
        let remaining = remaining::seconds(ResourceMode::Xp, account.available(), 0.0, rate, 0.0);
        if tick > warmup {
            let step = previous - remaining;
            assert!(
                step >= min && step <= max,
                "Tick {tick}: remaining time dropped by {step} s (expected ~0.05)"
            );
        }
        previous = remaining;
    }
}

#[test]
fn hunger_available() {
    let spec = load("estimate.json");
    for c in array(&spec["hungerAvailable"]) {
        let actual = remaining::hunger_available(
            int32(&c["food"]),
            num(&c["saturation"]) as f32,
            num(&c["exhaustion"]) as f32,
            int32(&c["floor"]),
        );
        assert_close(num(&c["expect"]), actual, 1e-6, &c.to_string());
    }
}

#[test]
fn remaining_seconds() {
    let spec = load("estimate.json");
    for c in array(&spec["remaining"]) {
        let mode: ResourceMode = string(&c["mode"]).parse().unwrap();
        let actual = remaining::seconds(
            mode,
            num(&c["xp"]),
            num(&c["hunger"]),
            num(&c["xpRate"]),
            num(&c["hungerRate"]),
        );
        assert_close(num(&c["expect"]), actual, EPS, &c.to_string());
    }
}
