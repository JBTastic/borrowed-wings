mod common;

use borrowed_wings_core::{FlightRules, Level, hud};
use common::*;

#[test]
fn format() {
    let spec = load("hud.json");
    for c in array(&spec["format"]) {
        assert_eq!(
            string(&c["expect"]),
            hud::format(num(&c["seconds"])),
            "{}",
            c["seconds"]
        );
    }
}

#[test]
fn level() {
    let spec = load("hud.json");
    for c in array(&spec["level"]) {
        let expected: Level = string(&c["expect"]).parse().unwrap();
        assert_eq!(
            expected,
            hud::level(num(&c["seconds"]), &FlightRules::DEFAULT),
            "{}",
            c["seconds"]
        );
    }
}
