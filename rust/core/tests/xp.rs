mod common;

use borrowed_wings_core::XpAccount;
use borrowed_wings_core::xp;
use common::*;

const EPS: f64 = 1e-9;

#[test]
fn points_for_next_level() {
    let spec = load("xp.json");
    for c in array(&spec["pointsForNextLevel"]) {
        let level = int32(&c["level"]);
        assert_eq!(
            int32(&c["expect"]),
            xp::points_for_next_level(level).unwrap(),
            "Level {level}"
        );
    }
}

#[test]
fn total_points_for_level() {
    let spec = load("xp.json");
    for c in array(&spec["totalPointsForLevel"]) {
        let level = int32(&c["level"]);
        assert_eq!(
            int(&c["expect"]),
            xp::total_points_for_level(level).unwrap(),
            "Level {level}"
        );
    }
}

#[test]
fn level_for_total_points() {
    let spec = load("xp.json");
    for c in array(&spec["levelForTotalPoints"]) {
        let total = int(&c["total"]);
        assert_eq!(
            int32(&c["level"]),
            xp::level_for_total_points(total).unwrap(),
            "Points {total}: level"
        );
        assert_eq!(
            int(&c["intoLevel"]),
            xp::points_into_level(total).unwrap(),
            "Points {total}: points into level"
        );
    }
}

#[test]
fn total_is_sum_of_steps_and_round_trips() {
    let mut sum = 0i64;
    for level in 0..=300 {
        assert_eq!(
            sum,
            xp::total_points_for_level(level).unwrap(),
            "sum up to level {level}"
        );
        assert_eq!(
            level,
            xp::level_for_total_points(sum).unwrap(),
            "inverse for level {level}"
        );
        assert_eq!(
            level - if level == 0 { 0 } else { 1 },
            xp::level_for_total_points(0.max(sum - 1)).unwrap(),
            "just below level {level}"
        );
        sum += i64::from(xp::points_for_next_level(level).unwrap());
    }
}

#[test]
fn negative_inputs_rejected() {
    let spec = load("xp.json");
    for e in array(&spec["invalidLevels"]) {
        let level = int32(e);
        assert!(xp::points_for_next_level(level).is_err());
        assert!(xp::total_points_for_level(level).is_err());
    }
    assert!(xp::level_for_total_points(-1).is_err());
}

/// Applies all charges; returns the result of the last one (`Ok(true)` if there was none).
fn apply(
    account: &mut XpAccount,
    charges: &Value,
) -> Result<bool, borrowed_wings_core::InvalidArgument> {
    let mut last = true;
    for pair in array(charges) {
        let cost = num(&pair[0]);
        for _ in 0..int(&pair[1]) {
            last = account.charge(cost)?;
        }
    }
    Ok(last)
}

#[test]
fn accounts() {
    let spec = load("xp.json");
    for c in array(&spec["accounts"]) {
        let name = string(&c["name"]);
        let mut account = XpAccount::new(int(&c["start"])).unwrap();
        let last_paid = apply(&mut account, &c["charges"]).unwrap();
        assert_eq!(int(&c["points"]), account.points(), "{name}: points");
        assert_close(
            num(&c["fraction"]),
            account.pending_fraction(),
            EPS,
            &format!("{name}: fraction"),
        );
        assert_eq!(boolean(&c["lastPaid"]), last_paid, "{name}: last payment");
        assert_eq!(boolean(&c["empty"]), account.is_empty(), "{name}: empty");
        assert_close(
            num(&c["available"]),
            account.available(),
            EPS,
            &format!("{name}: available"),
        );
    }
}

#[test]
fn invalid_accounts() {
    let spec = load("xp.json");
    for c in array(&spec["invalidAccounts"]) {
        let result =
            XpAccount::new(int(&c["start"])).and_then(|mut a| apply(&mut a, &c["charges"]));
        assert!(result.is_err(), "{}", string(&c["name"]));
    }
}
