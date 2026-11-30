//! Draft for the config screen: every field can be changed individually, validation on save.

use borrowed_wings_core::{ConfigDraft, ModConfig, ResourceMode, Uuid, config_codec};

#[test]
fn unchanged_draft_gives_same_config() {
    assert_eq!(
        ModConfig::default(),
        ConfigDraft::of(&ModConfig::default()).to_config().unwrap()
    );
}

#[test]
fn changes_are_applied() {
    let banned: Uuid = "3b241101-e2bb-4255-8caf-4136c566a962".parse().unwrap();
    let start = config_codec::parse(&format!("{{\"bannedPlayers\": [\"{banned}\"]}}")).config;
    let mut d = ConfigDraft::of(&start);
    d.mode = ResourceMode::Both;
    d.xp_per_second = 2.0;
    d.hunger_per_block_up = 0.4;
    d.min_start_food = 10;
    d.warn_first_seconds = 20.0;
    d.sink_seconds = 1.5;
    d.combat_lock_seconds = 0.0;
    d.block_in_lava = false;
    d.hud_enabled = false;
    let c = d.to_config().unwrap();
    assert_eq!(ResourceMode::Both, c.mode());
    assert_eq!(2.0, c.costs().xp.per_second());
    assert_eq!(0.4, c.costs().hunger.per_block_up());
    assert_eq!(10, c.limits().min_start_food());
    assert_eq!(20.0, c.warn_first_seconds());
    assert_eq!(30, c.rules().sink_ticks());
    assert_eq!(0, c.combat_lock_ticks());
    assert!(!c.block_in_lava());
    assert!(!c.hud_enabled());
    assert_eq!(&[banned], c.banned_players(), "banned players are kept");
}

#[test]
fn invalid_combination_is_rejected() {
    let mut d = ConfigDraft::of(&ModConfig::default());
    d.warn_second_seconds = 30.0; // larger than the first warning
    assert!(d.to_config().is_err());
    let mut e = ConfigDraft::of(&ModConfig::default());
    e.min_start_food = 6; // not above the floor of 6
    assert!(e.to_config().is_err());
    let mut f = ConfigDraft::of(&ModConfig::default());
    f.xp_per_block_horizontal = -1.0;
    assert!(f.to_config().is_err());
}
