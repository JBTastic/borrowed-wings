mod common;

use borrowed_wings_core::{FlightInput, FlightRules, FlightSession, InvalidArgument};
use common::*;

fn rules(o: &Value) -> Result<FlightRules, InvalidArgument> {
    FlightRules::new(
        num(&o["warnFirstSeconds"]),
        num(&o["warnSecondSeconds"]),
        int32(&o["sinkTicks"]),
        num(&o["rearmMargin"]),
    )
}

fn input(spec: &Value, overrides: &Value) -> FlightInput {
    let mut d = spec["inputDefaults"].as_object().unwrap().clone();
    for (k, v) in overrides.as_object().unwrap() {
        d.insert(k.clone(), v.clone());
    }
    FlightInput {
        flying_requested: boolean(&d["flying"]),
        can_start: boolean(&d["canStart"]),
        empty: boolean(&d["empty"]),
        remaining_seconds: num(&d["remaining"]),
        restricted: boolean(&d["restricted"]),
        on_ground: boolean(&d["onGround"]),
    }
}

#[test]
fn defaults_match_spec() {
    let spec = load("flight.json");
    assert_eq!(rules(&spec["defaults"]).unwrap(), FlightRules::DEFAULT);
}

#[test]
fn scenarios() {
    let spec = load("flight.json");
    for sc in array(&spec["scenarios"]) {
        let name = string(&sc["name"]);
        let mut session = FlightSession::new(FlightRules::DEFAULT);
        for (i, step) in array(&sc["steps"]).iter().enumerate() {
            let repeat = step.get("repeat").map_or(1, int);
            let input = input(&spec, &step["input"]);
            let mut events = Vec::new();
            let mut out = None;
            for _ in 0..repeat {
                let o = session.tick(&input);
                events.extend(o.events.iter().map(|e| e.name()));
                out = Some(o);
            }
            let out = out.unwrap();
            let e = &step["expect"];
            let at = format!("{name}: step {}", i + 1);
            assert_eq!(string(&e["phase"]), out.phase.name(), "{at}: phase");
            assert_eq!(boolean(&e["mayFly"]), out.may_fly, "{at}: mayFly");
            assert_eq!(
                boolean(&e["resetFall"]),
                out.reset_fall_distance,
                "{at}: reset fall distance"
            );
            let expected: Vec<&str> = array(&step["events"]).iter().map(string).collect();
            assert_eq!(expected, events, "{at}: events");
        }
    }
}

#[test]
fn invalid_rules() {
    let spec = load("flight.json");
    for c in array(&spec["invalidRules"]) {
        assert!(rules(c).is_err(), "{}", string(&c["name"]));
    }
}
