//! The Java game tests (`FlightGameTest`, `RestrictionGameTest`) as host tests on the
//! in-memory world: same scenarios, same expected numbers.
use super::*;
use crate::config::ConfigManager;
use crate::fake_world::FakeWorld;
use crate::logic::{ConfigDraft, ResourceMode, Uuid};

const P: u128 = 0x1234;

struct Sim {
    world: FakeWorld,
    controller: Controller,
    config: ConfigManager,
    tick: i64,
    banned: Vec<Uuid>,
}

impl Sim {
    fn new() -> Self {
        Self::with(|_| {})
    }

    fn with(edit: impl FnOnce(&mut ConfigDraft)) -> Self {
        let config = ConfigManager::default();
        let mut draft = ConfigDraft::of(&ModConfig::default());
        edit(&mut draft);
        config.apply(draft.to_config().unwrap());
        let mut world = FakeWorld::default();
        world.join(P, "Alex");
        Self {
            world,
            controller: Controller::default(),
            config,
            tick: 0,
            banned: Vec::new(),
        }
    }

    fn run(&mut self, ticks: u32) {
        for _ in 0..ticks {
            self.tick += 1;
            self.controller.sync(&self.config);
            self.controller
                .server_tick(&mut self.world, &self.banned, self.tick);
        }
    }

    /// Double jump: the client asks to fly (vanilla honours it when mayfly is set).
    fn take_off(&mut self) {
        self.run(1);
        let p = self.world.p(P);
        assert!(p.abilities.may_fly, "may fly before take-off");
        p.abilities.flying = true;
        p.on_ground = false;
    }

    fn p(&mut self) -> &mut crate::fake_world::FakePlayer {
        self.world.p(P)
    }
}

/// Hovering for 10 s costs 1.5 pts/s * 10 s = 15 XP points, exactly.
#[test]
fn hover_ten_seconds_costs_fifteen_xp() {
    let mut s = Sim::new();
    s.p().set_total_points(1395); // level 30
    s.take_off();
    s.run(200);
    assert_eq!(s.p().total_points(), 1380);
    assert_eq!(s.controller.phase_of(P), FlightPhase::Flying);
}

#[test]
fn with_enough_xp_flight_is_allowed() {
    let mut s = Sim::new();
    s.p().set_total_points(7);
    s.run(1);
    assert!(s.p().abilities.may_fly);
}

#[test]
fn without_xp_no_flight() {
    let mut s = Sim::new();
    s.p().set_total_points(6);
    s.run(1);
    assert!(!s.p().abilities.may_fly);
    s.p().abilities.flying = true; // a client that asks anyway
    s.run(1);
    assert!(!s.p().abilities.flying);
    assert_eq!(s.controller.phase_of(P), FlightPhase::Idle);
}

/// 7 points last about 93 ticks; then 3 s of sinking (slow falling), then free fall.
#[test]
fn empty_xp_sinks_then_falls() {
    let mut s = Sim::new();
    s.p().set_total_points(7);
    s.take_off();
    s.run(100);
    assert_eq!(s.p().total_points(), 0, "XP used up");
    assert_eq!(s.controller.phase_of(P), FlightPhase::Sinking);
    assert!(!s.p().abilities.flying && !s.p().abilities.may_fly);
    assert_eq!(s.p().slow_falling, Some(65), "sink ticks + 5");
    assert_eq!(
        s.p().action_bar.last().map(String::as_str),
        Some("Your wings give out!")
    );
    s.run(60);
    assert_eq!(s.controller.phase_of(P), FlightPhase::Idle);
    assert_eq!(s.p().slow_falling, None, "effect removed after sinking");
}

#[test]
fn warnings_at_ten_and_five_seconds() {
    let mut s = Sim::new();
    s.p().set_total_points(30); // 20 s of hovering
    s.take_off();
    s.run(400);
    let p = s.p();
    assert_eq!(p.action_bar[0], "Flight ends in 10 s");
    assert_eq!(p.action_bar[1], "Flight ends in 5 s");
    assert_eq!(p.plings[..2], [1.0, 0.6]);
}

#[test]
fn flying_resets_fall_distance() {
    let mut s = Sim::new();
    s.take_off();
    let before = s.p().fall_resets;
    s.run(5);
    assert_eq!(s.p().fall_resets, before + 5);
}

#[test]
fn not_flying_keeps_fall_distance() {
    let mut s = Sim::new();
    s.run(5);
    assert_eq!(s.p().fall_resets, 0);
}

/// 10 s at 5 blocks per second sideways: 15 + 50 * 0.15 = 22.5 points more or less, measured
/// as the Java test does: clearly more than hovering.
#[test]
fn horizontal_flight_costs_more() {
    let mut s = Sim::new();
    s.p().set_total_points(1395);
    s.take_off();
    for _ in 0..200 {
        s.p().position[0] += 0.25;
        s.run(1);
    }
    let used = 1395 - s.p().total_points();
    assert!((21..=24).contains(&used), "used {used}");
}

/// Teleports (more than 20 blocks in a tick) cost nothing.
#[test]
fn teleport_is_free() {
    let mut s = Sim::new();
    s.p().set_total_points(1395);
    s.take_off();
    s.run(1);
    let before = s.p().total_points();
    s.p().position[0] += 500.0;
    s.run(1);
    assert!(before - s.p().total_points() <= 1);
}

/// After landing (flight off) nothing more is charged.
#[test]
fn stopping_stops_charging() {
    let mut s = Sim::new();
    s.p().set_total_points(1395);
    s.take_off();
    s.run(40);
    s.p().abilities.flying = false;
    s.p().on_ground = true;
    s.run(1);
    let at_stop = s.p().total_points();
    s.run(100);
    assert_eq!(s.p().total_points(), at_stop);
    assert_eq!(s.controller.phase_of(P), FlightPhase::Idle);
}

/// XP from outside (orbs, commands) is taken over.
#[test]
fn outside_xp_changes_are_tracked() {
    let mut s = Sim::new();
    s.p().set_total_points(100);
    s.take_off();
    s.run(20); // 1.5 points
    s.p().set_total_points(500);
    s.run(20);
    let t = s.p().total_points();
    assert!((497..=499).contains(&t), "{t}");
}

#[test]
fn creative_is_ignored() {
    let mut s = Sim::new();
    s.p().creative = true;
    s.p().set_total_points(100);
    s.p().abilities.flying = true;
    s.p().abilities.may_fly = true;
    s.run(50);
    assert_eq!(s.p().total_points(), 100);
    assert_eq!(s.p().ability_updates, 0);
    assert!(s.p().statuses.is_empty());
}

#[test]
fn no_flight_in_water() {
    let mut s = Sim::new();
    s.world.water.insert([0, 64, 0]);
    s.run(1);
    assert!(!s.p().abilities.may_fly);
}

#[test]
fn flying_into_water_sinks() {
    let mut s = Sim::new();
    s.take_off();
    s.run(5);
    s.world.water.insert([0, 65, 0]); // the head's block (y 64 + 1.62)
    s.run(1);
    assert_eq!(s.controller.phase_of(P), FlightPhase::Sinking);
}

#[test]
fn water_allowed_when_disabled() {
    let mut s = Sim::with(|d| d.block_in_water = false);
    s.world.water.insert([0, 64, 0]);
    s.run(1);
    assert!(s.p().abilities.may_fly);
}

#[test]
fn no_flight_in_lava() {
    let mut s = Sim::new();
    s.world.lava.insert([0, 64, 0]);
    s.run(1);
    assert!(!s.p().abilities.may_fly);
}

#[test]
fn no_flight_while_riding() {
    let mut s = Sim::new();
    s.p().passenger = true;
    s.run(1);
    assert!(!s.p().abilities.may_fly);
}

#[test]
fn banned_players_cannot_fly() {
    let mut s = Sim::new();
    s.banned.push(Uuid::from_u128(P));
    s.run(1);
    assert!(!s.p().abilities.may_fly);
}

#[test]
fn hunger_mode_needs_minimum_food() {
    let mut s = Sim::with(|d| d.mode = ResourceMode::Hunger);
    s.p().food.level = 7;
    s.run(1);
    assert!(!s.p().abilities.may_fly);
    s.p().food.level = 8;
    s.run(1);
    assert!(s.p().abilities.may_fly);
}

/// Hunger mode: hovering for 10 s = 0.3 * 10 = 3.0 exhaustion, XP stays.
#[test]
fn hunger_mode_adds_exhaustion() {
    let mut s = Sim::with(|d| d.mode = ResourceMode::Hunger);
    s.p().set_total_points(1395);
    s.take_off();
    s.run(200);
    assert!((s.p().exhaustion_added - 3.0).abs() < 1e-4);
    assert_eq!(s.p().total_points(), 1395);
}

#[test]
fn xp_then_hunger_falls_back_to_hunger() {
    let mut s = Sim::with(|d| d.mode = ResourceMode::XpThenHunger);
    s.p().set_total_points(3);
    s.take_off();
    s.run(100);
    assert_eq!(s.p().total_points(), 0);
    assert!(s.p().exhaustion_added > 0.0);
    assert_eq!(s.controller.phase_of(P), FlightPhase::Flying);
}

/// A hit by a mob locks flight for 5 s (100 ticks).
#[test]
fn mob_damage_locks_flight() {
    let mut s = Sim::new();
    s.run(1);
    let tick = s.controller.tick();
    s.controller.damaged_by_entity(P, tick);
    s.run(1);
    assert!(!s.p().abilities.may_fly, "locked");
    s.run(98);
    assert!(!s.p().abilities.may_fly, "still locked in the 100th tick");
    s.run(1);
    assert!(s.p().abilities.may_fly, "free again after 100 ticks");
}

#[test]
fn attacking_locks_only_when_enabled() {
    let mut s = Sim::new();
    s.run(1);
    let tick = s.controller.tick();
    s.controller.attacked(P, tick);
    s.run(1);
    assert!(
        s.p().abilities.may_fly,
        "attacking does not lock by default"
    );

    let mut s = Sim::with(|d| d.attack_locks = true);
    s.run(1);
    let tick = s.controller.tick();
    s.controller.attacked(P, tick);
    s.run(1);
    assert!(!s.p().abilities.may_fly);
}

#[test]
fn status_on_phase_change_and_every_ten_ticks_while_flying() {
    let mut s = Sim::new();
    s.run(3);
    assert_eq!(s.p().statuses.len(), 1, "idle once");
    assert_eq!(s.p().statuses[0].phase, FlightPhase::Idle);
    s.take_off();
    s.run(30);
    let statuses = &s.p().statuses;
    assert_eq!(statuses[1].phase, FlightPhase::Flying);
    assert!(statuses.len() >= 4, "{}", statuses.len());
    assert_eq!(statuses[1].warn_first, 10.0);
    assert_eq!(statuses[1].warn_second, 5.0);
}

#[test]
fn no_status_without_the_mod_on_the_client() {
    let mut s = Sim::new();
    s.p().has_mod = false;
    s.take_off();
    s.run(30);
    assert!(s.p().statuses.is_empty());
    assert_eq!(
        s.controller.phase_of(P),
        FlightPhase::Flying,
        "flight works anyway"
    );
}

#[test]
fn new_config_applies_to_everyone_immediately() {
    let mut s = Sim::new();
    s.take_off();
    s.run(5);
    assert_eq!(s.controller.phase_of(P), FlightPhase::Flying);
    s.config.apply(ModConfig::default());
    s.controller.sync(&s.config);
    assert_eq!(s.controller.phase_of(P), FlightPhase::Idle, "state cleared");
}

#[test]
fn hover_seconds_for_flight_command() {
    let mut s = Sim::new();
    s.p().set_total_points(1395);
    let hover = s.controller.hover_seconds(&s.world, P);
    assert!((hover - 930.0).abs() < 1e-9, "{hover}");
}

#[test]
fn fall_damage_when_allowed_but_not_flying() {
    let mut s = Sim::new();
    s.p().abilities.may_fly = true;
    flyable_fall(&mut s.world, P, 10.0, 1.0);
    assert_eq!(s.p().fall_damage, [7.0]);
}

#[test]
fn no_fall_damage_while_flying_or_invulnerable() {
    let mut s = Sim::new();
    s.p().abilities.may_fly = true;
    s.p().abilities.flying = true;
    flyable_fall(&mut s.world, P, 10.0, 1.0);
    s.p().abilities.flying = false;
    s.p().abilities.invulnerable = true;
    flyable_fall(&mut s.world, P, 10.0, 1.0);
    assert!(s.p().fall_damage.is_empty());
}

#[test]
fn fall_damage_uses_attributes() {
    let mut s = Sim::new();
    s.p()
        .attributes
        .insert("minecraft:safe_fall_distance".into(), 5.0);
    flyable_fall(&mut s.world, P, 5.5, 1.0);
    assert!(s.p().fall_damage.is_empty(), "0.5 blocks too little");
    flyable_fall(&mut s.world, P, 8.0, 0.5);
    assert_eq!(s.p().fall_damage, [1.0]);
}

#[test]
fn warning_text_rounds_up() {
    assert_eq!(
        crate::texts::plain(&warning_text(4.01)),
        "Flight ends in 5 s"
    );
}
