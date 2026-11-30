mod common;

use borrowed_wings_core::CountdownSmoother;
use common::*;

const EPS: f64 = 1e-9;
const TICK: f64 = 0.05;

#[test]
fn defaults_match_spec() {
    let spec = load("countdown.json");
    let d = &spec["defaults"];
    let s = CountdownSmoother::new();
    assert_eq!(num(&d["deadZone"]), s.dead_zone());
    assert_eq!(num(&d["snapAbsolute"]), s.snap_absolute());
    assert_eq!(num(&d["snapRelative"]), s.snap_relative());
    assert_eq!(num(&d["correctionPerSecond"]), s.correction_per_second());
}

#[test]
fn scenarios() {
    let spec = load("countdown.json");
    for sc in array(&spec["scenarios"]) {
        let name = string(&sc["name"]);
        let mut s = CountdownSmoother::new();
        for (i, step) in array(&sc["steps"]).iter().enumerate() {
            match string(&step[0]) {
                "target" => s.target(num(&step[1])),
                "tick" => {
                    for _ in 0..int(&step[1]) {
                        s.tick(TICK);
                    }
                }
                "expect" => assert_close(
                    num(&step[1]),
                    s.display(),
                    EPS,
                    &format!("{name}: step {}", i + 1),
                ),
                other => panic!("{name}: unknown step {other}"),
            }
        }
    }
}

#[test]
fn noisy_server_values_give_steady_display() {
    let spec = load("countdown.json");
    let sim = &spec["noiseSimulation"];
    let mut truth = num(&sim["start"]);
    let noise = num(&sim["noise"]);
    let every = int(&sim["updateEvery"]);
    let max_dev = num(&sim["maxDeviation"]);
    let min_step = num(&sim["minStepPerTick"]);
    let max_step = num(&sim["maxStepPerTick"]);
    let mut s = CountdownSmoother::new();
    s.target(truth);
    let mut updates = 0;
    for tick in 1..=int(&sim["ticks"]) {
        truth -= TICK;
        let before = s.display();
        s.tick(TICK);
        if tick % every == 0 {
            updates += 1;
            s.target(truth + if updates % 2 == 0 { noise } else { -noise });
        }
        let step = before - s.display();
        assert!(
            step >= min_step - EPS && step <= max_step + EPS,
            "Tick {tick}: display dropped by {step} s"
        );
        let dev = (s.display() - truth).abs();
        assert!(dev <= max_dev, "Tick {tick}: deviation {dev} s");
    }
}

#[test]
fn settles_after_behavior_change() {
    let spec = load("countdown.json");
    let sim = &spec["settleSimulation"];
    let every = int(&sim["updateEvery"]);
    let settle = int(&sim["settleTicks"]);
    let limit = num(&spec["defaults"]["deadZone"]) + 0.1;
    for c in array(&sim["cases"]) {
        let start = num(&c["start"]);
        let mut truth = num(&c["truth"]);
        let mut s = CountdownSmoother::new();
        s.target(start);
        s.target(truth);
        for tick in 1..=settle {
            truth -= TICK;
            s.tick(TICK);
            if tick % every == 0 {
                s.target(truth);
            }
        }
        let dev = (s.display() - truth).abs();
        assert!(
            dev <= limit,
            "{start} -> {}: after {settle} ticks still {dev} s off",
            num(&c["truth"])
        );
    }
}
