mod common;

use borrowed_wings_core::CombatLock;
use common::*;

#[test]
fn defaults_match_spec() {
    let spec = load("combat.json");
    let d = &spec["defaults"];
    assert_eq!(int32(&d["lockTicks"]), CombatLock::DEFAULT_LOCK_TICKS);
    assert_eq!(boolean(&d["attackLocks"]), CombatLock::DEFAULT_ATTACK_LOCKS);
}

#[test]
fn cases() {
    let spec = load("combat.json");
    for c in array(&spec["cases"]) {
        let name = string(&c["name"]);
        let mut lock = CombatLock::new(int32(&c["lockTicks"]), boolean(&c["attackLocks"])).unwrap();
        array(&c["damaged"])
            .iter()
            .for_each(|t| lock.on_damaged_by_entity(int(t)));
        array(&c["attacked"])
            .iter()
            .for_each(|t| lock.on_attack(int(t)));
        for chk in array(&c["checks"]) {
            let tick = int(&chk[0]);
            assert_eq!(
                boolean(&chk[1]),
                lock.is_locked(tick),
                "{name}: tick {tick}"
            );
        }
    }
}

#[test]
fn negative_lock_ticks_rejected() {
    assert!(CombatLock::new(-1, false).is_err());
}
