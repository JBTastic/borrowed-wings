//! The Java `CommandGameTest` and `CommandDisplayGameTest` on the in-memory world.
use super::*;
use crate::config::tests::MemoryStore;
use crate::config::{ConfigManager, file_text};
use crate::fake_world::FakeWorld;
use crate::texts::plain;

const ALEX: u128 = 1;
const BOB: u128 = 2;

struct Setup {
    world: FakeWorld,
    controller: Mutex<Controller>,
    config: ConfigManager,
    store: MemoryStore,
}

impl Setup {
    fn new() -> Self {
        let mut world = FakeWorld::default();
        world.join(ALEX, "Alex");
        world.join(BOB, "Bob");
        let s = Self {
            world,
            controller: Mutex::default(),
            config: ConfigManager::default(),
            store: MemoryStore::default(),
        };
        s.config.load(&s.store);
        s
    }

    fn run_as(&self, player: Option<u128>, language: Option<&str>, line: &str) -> Vec<String> {
        let ctx = Ctx {
            world: &self.world,
            controller: &self.controller,
            config: &self.config,
            store: &self.store,
            player,
            language,
        };
        // split like the dispatcher: literal words, then the arguments by usage
        let words: Vec<String> = line.split(' ').map(str::to_owned).collect();
        let (literals, value) = split(&words);
        let name = argument_name(&literals);
        let arg = |n: &str| -> Option<Arg> {
            let v = value.clone()?;
            if Some(n) != name.as_deref() {
                return None;
            }
            Some(match v.as_str() {
                "@alex" => Arg::Player(ALEX),
                "@bob" => Arg::Player(BOB),
                _ => Arg::Text(v),
            })
        };
        execute(&ctx, &literals, &arg)
            .expect("one of ours")
            .iter()
            .map(plain)
            .collect()
    }

    fn run(&self, line: &str) -> Vec<String> {
        self.run_as(None, None, line)
    }
}

/// The literal words of a usage and its one argument value, if any.
fn split(words: &[String]) -> (Vec<String>, Option<String>) {
    let literal_count = match words.get(1).map(String::as_str) {
        Some("mode") | Some("ban") | Some("unban") => 2,
        Some("cost") => 4,
        _ => words.len(),
    }
    .min(words.len());
    (
        words[..literal_count].to_vec(),
        words.get(literal_count).cloned(),
    )
}

fn argument_name(literals: &[String]) -> Option<String> {
    match literals.get(1).map(String::as_str) {
        Some("mode") => Some("mode".into()),
        Some("ban") | Some("unban") => Some("player".into()),
        Some("cost") => match literals.get(2).map(String::as_str) {
            Some("xp") => Some("xpPoints".into()),
            Some("hunger") => Some("exhaustion".into()),
            _ => None,
        },
        _ => None,
    }
}

#[test]
fn usages_match_the_java_tree() {
    let all: Vec<(String, u8)> = usages().into_iter().map(|c| (c.usage, c.level)).collect();
    assert!(all.contains(&("flight".into(), 0)));
    assert!(all.contains(&("borrowedwings menu".into(), 0)));
    assert!(all.contains(&("borrowedwings reload".into(), 2)));
    assert!(all.contains(&("borrowedwings mode <mode:borrowed_wings:mode>".into(), 2)));
    assert!(all.contains(&(
        "borrowedwings cost hunger perBlockUp <exhaustion:borrowed_wings:amount>".into(),
        2
    )));
    assert!(all.contains(&("borrowedwings ban <player:player>".into(), 2)));
    assert!(all.contains(&("borrowedwings bans".into(), 2)));
    assert_eq!(all.len(), 6 + 2 * (1 + 3 * 2) + 3);
}

#[test]
fn admin_commands() {
    let s = Setup::new();
    assert_eq!(
        s.run("borrowedwings mode hunger"),
        ["Flight now costs: HUNGER"]
    );
    assert_eq!(s.config.get().mode(), ResourceMode::Hunger);
    assert_eq!(
        s.run("borrowedwings cost xp perSecond 3"),
        ["XP cost per second: 3 XP points"]
    );
    assert_eq!(s.config.get().costs().xp.per_second(), 3.0);
    s.run("borrowedwings cost hunger perBlockUp 0.5");
    assert_eq!(s.config.get().costs().hunger.per_block_up(), 0.5);
    // is saved
    assert_eq!(s.store.text(), Some(file_text(&s.config.get())));
    // reload reads the file
    *s.store.0.lock().unwrap() = Some(r#"{"mode": "BOTH"}"#.into());
    assert_eq!(
        s.run("borrowedwings reload"),
        ["Borrowed Wings config reloaded (0 warnings, see log)"]
    );
    assert_eq!(s.config.get().mode(), ResourceMode::Both);
}

#[test]
fn unknown_mode_is_refused() {
    let s = Setup::new();
    assert_eq!(s.run("borrowedwings mode gold"), ["Unknown mode: gold"]);
    assert_eq!(s.config.get().mode(), ResourceMode::Xp);
    assert_eq!(
        ModeArgument.parse("gold").unwrap_err().message().clone(),
        unknown_mode("gold")
    );
    assert_eq!(
        ModeArgument.parse("xp_then_hunger").unwrap(),
        "XP_THEN_HUNGER"
    );
    let suggestions: Vec<String> = ModeArgument
        .suggest(None, "h")
        .into_iter()
        .map(|s| s.text)
        .collect();
    assert_eq!(suggestions, ["HUNGER", "HUNGER_THEN_XP"]);
}

#[test]
fn show_mode() {
    let s = Setup::new();
    assert_eq!(
        s.run("borrowedwings mode"),
        ["Mode: XP (default XP). Allowed: XP, HUNGER, XP_THEN_HUNGER, HUNGER_THEN_XP, BOTH"]
    );
}

#[test]
fn cost_display_with_units_and_defaults() {
    let s = Setup::new();
    let lines = s.run("borrowedwings cost");
    assert_eq!(lines.len(), 9);
    assert_eq!(
        lines[0],
        "XP costs (experience points; level 1 = 7 points, higher levels need more):"
    );
    assert_eq!(
        lines[1],
        "  per second: 1.5 XP points (default 1.5 XP points)"
    );
    assert_eq!(
        lines[6],
        "  per block sideways: 0.1 exhaustion (= 0.03 half drumsticks) (default 0.1 exhaustion (= 0.03 half drumsticks))"
    );
    assert!(lines[8].starts_with("Change: /borrowedwings cost xp"));
    assert_eq!(s.run("borrowedwings cost hunger").len(), 5);
    assert_eq!(
        s.run("borrowedwings cost xp perBlockUp"),
        [
            "XP costs (experience points; level 1 = 7 points, higher levels need more):",
            "  per block upwards: 0.25 XP points (default 0.25 XP points)"
        ]
    );
}

#[test]
fn german_clients_get_a_decimal_comma() {
    let s = Setup::new();
    let lines = s.run_as(Some(ALEX), Some("de_de"), "borrowedwings cost xp perSecond");
    assert!(lines[1].contains("1,5 XP points"), "{}", lines[1]);
}

#[test]
fn flight_status_for_players_only() {
    let s = Setup::new();
    assert_eq!(
        s.run("flight"),
        ["A player is required to run this command here"]
    );
    // level 30 = 1395 points at 1.5 per second = 930 s
    assert_eq!(
        s.run_as(Some(ALEX), None, "flight"),
        ["Borrowed Wings: mode XP, phase IDLE, hover time left 15:30"]
    );
}

#[test]
fn ban_and_unban() {
    let s = Setup::new();
    assert_eq!(
        s.run("borrowedwings bans"),
        ["Nobody is banned from flying"]
    );
    assert_eq!(s.run("borrowedwings ban @alex"), ["Alex may no longer fly"]);
    assert_eq!(s.run("borrowedwings ban @bob"), ["Bob may no longer fly"]);
    assert_eq!(
        s.run("borrowedwings bans"),
        ["Banned from flying: Alex, Bob"]
    );
    assert!(s.run_as(Some(ALEX), None, "flight")[0].ends_with(" (banned)"));
    assert_eq!(s.run("borrowedwings unban @alex"), ["Alex may fly again"]);
    assert_eq!(s.config.get().banned_players(), [Uuid::from_u128(BOB)]);
}

#[test]
fn menu_explains_the_alternatives() {
    let s = Setup::new();
    let lines = s.run_as(Some(ALEX), None, "borrowedwings menu");
    assert!(lines[0].contains("no config screen"));
}

#[test]
fn other_commands_are_not_ours() {
    let s = Setup::new();
    let ctx = Ctx {
        world: &s.world,
        controller: &s.controller,
        config: &s.config,
        store: &s.store,
        player: None,
        language: None,
    };
    assert!(execute(&ctx, &["tp".to_owned()], &|_| None).is_none());
}

#[test]
fn amount_argument_like_brigadier_double_arg() {
    assert_eq!(AmountArgument.parse("0.5").unwrap(), "0.5");
    assert_eq!(AmountArgument.parse("3").unwrap(), "3.0");
    let low = AmountArgument.parse("-1").unwrap_err();
    assert_eq!(
        plain(low.message()),
        "Double must not be less than 0.0, found -1.0"
    );
    let big = AmountArgument.parse("1000.5").unwrap_err();
    assert_eq!(
        plain(big.message()),
        "Double must not be more than 1000.0, found 1000.5"
    );
    assert!(AmountArgument.parse("abc").is_err());
}

#[test]
fn units_like_java_big_decimal() {
    let cases = [
        (1.5, "1.5"),
        (0.15, "0.15"),
        (0.025, "0.03"),
        (0.075, "0.08"),
        (3.0, "3"),
        (0.0, "0"),
        (0.004, "0"),
        (0.005, "0.01"),
        (9.999, "10"),
        (999.995, "1000"),
        (100.0, "100"),
        (1e-7, "0"),
        (0.3 / 4.0, "0.08"),
        (0.1 / 4.0, "0.03"),
    ];
    for (v, expected) in cases {
        assert_eq!(format_units(v, false), expected, "{v}");
    }
    assert_eq!(format_units(1.25, true), "1,25");
}
