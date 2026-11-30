//! The hooks through Horizon's own test harness (`mod_api::testing`): the game's dispatch
//! functions build each event as the game does and call this mod.
use super::*;
use crate::config::tests::MemoryStore;
use crate::fake_world::FakeWorld;
use crate::texts::plain;
use mod_api::testing::{FakeHost, with_mods};
use mod_api::{
    CommandArgument, CommandInvocation, ModEntry, PermissionLevel, dispatch_register_commands,
    dispatch_register_configs, dispatch_register_gui_layers, dispatch_run_mod_command,
};
use std::sync::Arc;

fn with_mod<R>(store: Arc<MemoryStore>, f: impl FnOnce() -> R) -> R {
    let m = Mod {
        store: Some(store),
        ..Mod::default()
    };
    with_mods(
        Arc::from([ModEntry::new(MOD_ID, Box::new(m) as Box<dyn Hooks>)]),
        f,
    )
}

fn console() -> CommandSource {
    CommandSource::Console {
        permission: PermissionLevel::Owners,
    }
}

fn invocation(host: &FakeHost, literals: &[&str], args: Vec<CommandArgument>) -> CommandInvocation {
    CommandInvocation::new(
        literals.iter().map(|s| (*s).to_owned()).collect(),
        args,
        host.level.level().dimension(),
        [0.0, 64.0, 0.0],
    )
}

#[test]
fn registers_every_command() {
    with_mod(Arc::default(), || {
        let mut host = FakeHost::new();
        let mut commands = Vec::new();
        dispatch_register_commands(&mut host, &mut commands);
        assert_eq!(commands, commands::usages());
    });
}

#[test]
fn mode_command_changes_and_saves_the_config() {
    let store = Arc::new(MemoryStore::default());
    with_mod(store.clone(), || {
        let mut host = FakeHost::new();
        let command = invocation(
            &host,
            &["borrowedwings", "mode"],
            vec![CommandArgument::new(
                "mode".into(),
                CommandArgumentValue::Custom {
                    kind: "borrowed_wings:mode".into(),
                    value: "HUNGER".into(),
                },
            )],
        );
        let mut ran = false;
        dispatch_run_mod_command(&mut host, &console(), &command, &mut ran);
        assert!(ran, "handled");
        let lines: Vec<String> = host.commands.feedback.iter().map(plain).collect();
        assert_eq!(lines, ["Flight now costs: HUNGER"]);
    });
    let saved = store.text().expect("saved");
    assert!(saved.contains(r#""mode": "HUNGER""#), "{saved}");
}

#[test]
fn cost_command_takes_the_amount() {
    let store = Arc::new(MemoryStore::default());
    with_mod(store.clone(), || {
        let mut host = FakeHost::new();
        let command = invocation(
            &host,
            &["borrowedwings", "cost", "hunger", "perSecond"],
            vec![CommandArgument::new(
                "exhaustion".into(),
                CommandArgumentValue::Custom {
                    kind: "borrowed_wings:amount".into(),
                    value: "0.5".into(),
                },
            )],
        );
        let mut ran = false;
        dispatch_run_mod_command(&mut host, &console(), &command, &mut ran);
        let lines: Vec<String> = host.commands.feedback.iter().map(plain).collect();
        assert_eq!(
            lines,
            ["Hunger cost per second: 0.5 exhaustion (= 0.13 half drumsticks)"]
        );
    });
    assert!(store.text().unwrap().contains(r#""perSecond": 0.5"#));
}

#[test]
fn other_mods_commands_are_left_alone() {
    with_mod(Arc::default(), || {
        let mut host = FakeHost::new();
        let command = invocation(&host, &["warp"], Vec::new());
        let mut ran = false;
        dispatch_run_mod_command(&mut host, &console(), &command, &mut ran);
        assert!(!ran);
        assert!(host.commands.feedback.is_empty());
    });
}

#[test]
fn registers_the_config_file() {
    with_mod(Arc::default(), || {
        let mut host = FakeHost::new();
        let mut configs = Vec::new();
        dispatch_register_configs(HostSide::Server(&mut host), &mut configs);
        assert_eq!(configs.len(), 1);
        assert_eq!(configs[0].mod_id, "borrowed_wings");
        assert_eq!(configs[0].file, "borrowed_wings.json");
        assert_eq!(configs[0].kind, ConfigKind::Common);
        assert_eq!(
            configs[0].default,
            config::file_text(&logic::ModConfig::default())
        );
    });
}

#[test]
fn hud_layer_above_the_hotbar() {
    with_mod(Arc::default(), || {
        // The game makes the registration context; its constructor is not public API.
        use mod_api::__private::game::RegistrationContextNew;
        let mut layers = Vec::new();
        dispatch_register_gui_layers(&RegistrationContext::new(), &mut layers);
        assert_eq!(
            layers,
            [GuiLayer {
                id: "borrowed_wings:flight_time".into(),
                placement: GuiLayerPlacement::Above("minecraft:hotbar".into()),
            }]
        );
    });
}

#[test]
fn config_file_from_the_game_is_applied() {
    let m = Mod::default();
    m.config_file(
        "borrowed_wings",
        "borrowed_wings.json",
        r#"{"mode": "BOTH"}"#,
    );
    assert_eq!(m.config.get().mode(), logic::ResourceMode::Both);
    m.config_file("other_mod", "borrowed_wings.json", r#"{"mode": "XP"}"#);
    m.config_file("borrowed_wings", "other.json", r#"{"mode": "XP"}"#);
    assert_eq!(m.config.get().mode(), logic::ResourceMode::Both);
}

/// A hit by a living entity locks; a hit whose cause is not living (or the player themselves)
/// does not.
#[test]
fn hits_lock_flight_at_the_end_of_the_tick() {
    let m = Mod::default();
    let mut world = FakeWorld::default();
    let entity = world.join(7, "Alex").entity;
    world.living.insert(500);
    world.non_living.insert(600);
    m.end_of_tick(&mut world);
    assert!(world.p(7).abilities.may_fly);

    for causing in [600, entity] {
        lock(&m.hits).push(Hit {
            victim: entity,
            causing,
            tick: m.tick.load(Ordering::Relaxed),
        });
        m.end_of_tick(&mut world);
        assert!(world.p(7).abilities.may_fly, "not locked by {causing}");
    }

    lock(&m.hits).push(Hit {
        victim: entity,
        causing: 500,
        tick: m.tick.load(Ordering::Relaxed),
    });
    m.end_of_tick(&mut world);
    assert!(!world.p(7).abilities.may_fly, "locked");
    for _ in 0..99 {
        m.end_of_tick(&mut world);
    }
    assert!(world.p(7).abilities.may_fly, "free after 5 s");
}

#[test]
fn status_payload_has_the_java_wire_layout() {
    let body = mod_api::encode_payload(
        &net::StatusPayload {
            phase: mod_api::VarInt(1),
            remaining_seconds: 1.5,
            warn_first: 10.0,
            warn_second: 5.0,
        },
        1024,
    )
    .unwrap();
    let mut expected = vec![1u8];
    for f in [1.5f32, 10.0, 5.0] {
        expected.extend(f.to_be_bytes());
    }
    assert_eq!(body, expected);
}
