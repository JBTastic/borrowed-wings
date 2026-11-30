//! `/flight`: own status (all players). `/borrowedwings menu`: the config screen (all players).
//! `/borrowedwings ...`: administration (operator level 2): mode, costs, bans, reload config.
//! The Java mod's `FlightCommands`, `ConfigEdits` and `Units`.
use super::config::{ConfigManager, ConfigStore};
use super::flight::Controller;
use super::logic::{CostConfig, ModConfig, ResourceCosts, ResourceMode, Uuid, hud};
use super::texts::{failure, lit, tr};
use super::world::World;
use mod_api::{
    Command, CommandArgumentError, CommandArgumentKind, CommandArgumentType, CommandSender,
    CommandSuggestion, Text,
};
use std::sync::Mutex;

/// Vanilla: 4.0 exhaustion = 1 saturation point or half a drumstick.
const EXHAUSTION_PER_HALF_DRUMSTICK: f64 = 4.0;
const OP: u8 = 2;
/// Command argument types this mod registers (`borrowed_wings:<name>`).
pub const MODE_ARGUMENT: &str = "mode";
pub const AMOUNT_ARGUMENT: &str = "amount";

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Resource {
    Xp,
    Hunger,
}

impl Resource {
    const ALL: [Resource; 2] = [Resource::Xp, Resource::Hunger];

    fn word(self) -> &'static str {
        match self {
            Resource::Xp => "xp",
            Resource::Hunger => "hunger",
        }
    }

    fn unit_argument(self) -> &'static str {
        match self {
            Resource::Xp => "xpPoints",
            Resource::Hunger => "exhaustion",
        }
    }
}

/// Same names as the Java mod's `ConfigEdits.CostField`.
#[allow(clippy::enum_variant_names)]
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum CostField {
    PerSecond,
    PerBlockHorizontal,
    PerBlockUp,
}

impl CostField {
    const ALL: [CostField; 3] = [
        CostField::PerSecond,
        CostField::PerBlockHorizontal,
        CostField::PerBlockUp,
    ];

    fn key(self) -> &'static str {
        match self {
            CostField::PerSecond => "perSecond",
            CostField::PerBlockHorizontal => "perBlockHorizontal",
            CostField::PerBlockUp => "perBlockUp",
        }
    }
}

/// Every usage, as the Java mod's Brigadier tree has them.
pub fn usages() -> Vec<Command> {
    let mut out = vec![
        Command::new("flight"),
        Command::new("borrowedwings menu"),
        Command::op("borrowedwings reload", OP),
        Command::op("borrowedwings mode", OP),
        Command::op(
            &format!("borrowedwings mode <mode:borrowed_wings:{MODE_ARGUMENT}>"),
            OP,
        ),
        Command::op("borrowedwings cost", OP),
    ];
    for resource in Resource::ALL {
        let r = resource.word();
        out.push(Command::op(&format!("borrowedwings cost {r}"), OP));
        for field in CostField::ALL {
            let f = field.key();
            out.push(Command::op(&format!("borrowedwings cost {r} {f}"), OP));
            out.push(Command::op(
                &format!(
                    "borrowedwings cost {r} {f} <{}:borrowed_wings:{AMOUNT_ARGUMENT}>",
                    resource.unit_argument()
                ),
                OP,
            ));
        }
    }
    out.push(Command::op("borrowedwings ban <player:player>", OP));
    out.push(Command::op("borrowedwings unban <player:player>", OP));
    out.push(Command::op("borrowedwings bans", OP));
    out
}

/// A resolved argument value.
#[derive(Clone, Debug, PartialEq)]
pub enum Arg {
    Text(String),
    Player(u128),
}

/// Who runs the command and what it may reach.
pub struct Ctx<'a> {
    pub world: &'a dyn World,
    pub controller: &'a Mutex<Controller>,
    pub config: &'a ConfigManager,
    pub store: &'a dyn ConfigStore,
    /// The player running it (`None`: console, command block, function).
    pub player: Option<u128>,
    /// That player's client language (`de_de`): German clients get a decimal comma.
    pub language: Option<&'a str>,
}

/// Runs a command of this mod; `None` when the literals are not one of ours. The texts are the
/// lines for the source (failures in red).
pub fn execute(
    ctx: &Ctx<'_>,
    literals: &[String],
    arg: &dyn Fn(&str) -> Option<Arg>,
) -> Option<Vec<Text>> {
    let words: Vec<&str> = literals.iter().map(String::as_str).collect();
    let out = match words.as_slice() {
        ["flight"] => status(ctx),
        ["borrowedwings", "menu"] => vec![failure(tr(
            "command.borrowed_wings.menu_unavailable",
            "Borrowed Wings for Horizon has no config screen: use /borrowedwings mode, cost, ban and reload, or edit config/borrowed_wings.json",
            vec![],
        ))],
        ["borrowedwings", "reload"] => {
            let warnings = ctx.config.load(ctx.store);
            vec![tr(
                "command.borrowed_wings.reloaded",
                "Borrowed Wings config reloaded (%s warnings, see log)",
                vec![lit(warnings.len().to_string())],
            )]
        }
        ["borrowedwings", "mode"] => match arg("mode") {
            Some(Arg::Text(raw)) => set_mode(ctx, &raw),
            _ => show_mode(ctx),
        },
        ["borrowedwings", "cost"] => show_costs(ctx, None),
        ["borrowedwings", "cost", r] => show_costs(ctx, Some(resource(r)?)),
        ["borrowedwings", "cost", r, f] => {
            let (resource, field) = (resource(r)?, field(f)?);
            match arg(resource.unit_argument()) {
                Some(Arg::Text(v)) => set_cost(ctx, resource, field, v.parse().ok()?),
                _ => vec![header(resource), line(ctx, resource, field)],
            }
        }
        ["borrowedwings", "ban"] | ["borrowedwings", "unban"] => {
            let Some(Arg::Player(target)) = arg("player") else {
                return Some(Vec::new());
            };
            set_banned(ctx, target, words[1] == "ban")
        }
        ["borrowedwings", "bans"] => show_bans(ctx),
        _ => return None,
    };
    Some(out)
}

fn resource(word: &str) -> Option<Resource> {
    Resource::ALL.into_iter().find(|r| r.word() == word)
}

fn field(word: &str) -> Option<CostField> {
    CostField::ALL.into_iter().find(|f| f.key() == word)
}

fn status(ctx: &Ctx<'_>) -> Vec<Text> {
    let Some(player) = ctx.player else {
        return vec![failure(tr(
            "permissions.requires.player",
            "A player is required to run this command here",
            vec![],
        ))];
    };
    let c = ctx.config.get();
    let banned = c.banned_players().contains(&Uuid::from_u128(player));
    let (phase, hover) = {
        let mut controller = ctx.controller.lock().unwrap_or_else(|e| e.into_inner());
        controller.sync(ctx.config);
        (
            controller.phase_of(player),
            controller.hover_seconds(ctx.world, player),
        )
    };
    vec![tr(
        "command.borrowed_wings.status",
        "Borrowed Wings: mode %s, phase %s, hover time left %s%s",
        vec![
            lit(c.mode().name()),
            lit(phase.name()),
            lit(hud::format(hover)),
            lit(if banned { " (banned)" } else { "" }),
        ],
    )]
}

fn set_mode(ctx: &Ctx<'_>, raw: &str) -> Vec<Text> {
    let Ok(mode) = raw.to_uppercase().parse::<ResourceMode>() else {
        return vec![failure(unknown_mode(raw))];
    };
    ctx.config
        .set(with_mode(&ctx.config.get(), mode), ctx.store);
    vec![tr(
        "command.borrowed_wings.mode_set",
        "Flight now costs: %s",
        vec![lit(mode.name())],
    )]
}

fn unknown_mode(raw: &str) -> Text {
    tr(
        "command.borrowed_wings.unknown_mode",
        "Unknown mode: %s",
        vec![lit(raw)],
    )
}

fn show_mode(ctx: &Ctx<'_>) -> Vec<Text> {
    let allowed = ResourceMode::ALL.map(ResourceMode::name).join(", ");
    vec![tr(
        "command.borrowed_wings.mode_show",
        "Mode: %s (default %s). Allowed: %s",
        vec![
            lit(ctx.config.get().mode().name()),
            lit(ModConfig::default().mode().name()),
            lit(allowed),
        ],
    )]
}

fn field_name(field: CostField) -> Text {
    let fallback = match field {
        CostField::PerSecond => "per second",
        CostField::PerBlockHorizontal => "per block sideways",
        CostField::PerBlockUp => "per block upwards",
    };
    tr(
        &format!("command.borrowed_wings.field.{}", field.key()),
        fallback,
        vec![],
    )
}

/// Amount with unit, e.g. "2 XP points" or "0.15 exhaustion (= 0.04 half drumsticks)".
fn amount(ctx: &Ctx<'_>, resource: Resource, value: f64) -> Text {
    let german = ctx.language.is_some_and(|l| l.starts_with("de"));
    match resource {
        Resource::Xp => tr(
            "command.borrowed_wings.unit.xp",
            "%s XP points",
            vec![lit(format_units(value, german))],
        ),
        Resource::Hunger => tr(
            "command.borrowed_wings.unit.exhaustion",
            "%s exhaustion (= %s half drumsticks)",
            vec![
                lit(format_units(value, german)),
                lit(format_units(value / EXHAUSTION_PER_HALF_DRUMSTICK, german)),
            ],
        ),
    }
}

fn value(c: &ModConfig, resource: Resource, field: CostField) -> f64 {
    let costs = match resource {
        Resource::Xp => &c.costs().xp,
        Resource::Hunger => &c.costs().hunger,
    };
    match field {
        CostField::PerSecond => costs.per_second(),
        CostField::PerBlockHorizontal => costs.per_block_horizontal(),
        CostField::PerBlockUp => costs.per_block_up(),
    }
}

fn header(resource: Resource) -> Text {
    match resource {
        Resource::Xp => tr(
            "command.borrowed_wings.cost_header.xp",
            "XP costs (experience points; level 1 = 7 points, higher levels need more):",
            vec![],
        ),
        Resource::Hunger => tr(
            "command.borrowed_wings.cost_header.hunger",
            "Hunger costs (exhaustion like vanilla: 4.0 = 1 saturation point or half a drumstick; sprinting costs 0.1 per block):",
            vec![],
        ),
    }
}

fn line(ctx: &Ctx<'_>, resource: Resource, field: CostField) -> Text {
    tr(
        "command.borrowed_wings.cost_line",
        "  %s: %s (default %s)",
        vec![
            field_name(field),
            amount(ctx, resource, value(&ctx.config.get(), resource, field)),
            amount(ctx, resource, value(&ModConfig::default(), resource, field)),
        ],
    )
}

/// Without a value: current costs + defaults, for one or both resources.
fn show_costs(ctx: &Ctx<'_>, only: Option<Resource>) -> Vec<Text> {
    let mut out = Vec::new();
    for resource in Resource::ALL {
        if only.is_some_and(|o| o != resource) {
            continue;
        }
        out.push(header(resource));
        for field in CostField::ALL {
            out.push(line(ctx, resource, field));
        }
    }
    out.push(tr(
        "command.borrowed_wings.cost_usage",
        "Change: /borrowedwings cost xp <field> <xpPoints> or /borrowedwings cost hunger <field> <exhaustion>",
        vec![],
    ));
    out
}

fn set_cost(ctx: &Ctx<'_>, resource: Resource, field: CostField, v: f64) -> Vec<Text> {
    let Some(updated) = with_cost(&ctx.config.get(), resource, field, v) else {
        return Vec::new();
    };
    ctx.config.set(updated, ctx.store);
    let (key, fallback) = match resource {
        Resource::Xp => ("command.borrowed_wings.cost_set.xp", "XP cost %s: %s"),
        Resource::Hunger => (
            "command.borrowed_wings.cost_set.hunger",
            "Hunger cost %s: %s",
        ),
    };
    vec![tr(
        key,
        fallback,
        vec![field_name(field), amount(ctx, resource, v)],
    )]
}

fn show_bans(ctx: &Ctx<'_>) -> Vec<Text> {
    let config = ctx.config.get();
    let banned = config.banned_players();
    if banned.is_empty() {
        return vec![tr(
            "command.borrowed_wings.bans_none",
            "Nobody is banned from flying",
            vec![],
        )];
    }
    let names: Vec<String> = banned
        .iter()
        .map(|id| {
            ctx.world
                .name(id.as_u128())
                .unwrap_or_else(|| id.to_string())
        })
        .collect();
    vec![tr(
        "command.borrowed_wings.bans_list",
        "Banned from flying: %s",
        vec![lit(names.join(", "))],
    )]
}

fn set_banned(ctx: &Ctx<'_>, target: u128, banned: bool) -> Vec<Text> {
    ctx.config.set(
        with_banned(&ctx.config.get(), Uuid::from_u128(target), banned),
        ctx.store,
    );
    let name = ctx.world.name(target).unwrap_or_default();
    vec![if banned {
        tr(
            "command.borrowed_wings.banned",
            "%s may no longer fly",
            vec![lit(name)],
        )
    } else {
        tr(
            "command.borrowed_wings.unbanned",
            "%s may fly again",
            vec![lit(name)],
        )
    }]
}

// ConfigEdits: small changes to an (immutable) config.

fn rebuild(
    c: &ModConfig,
    mode: ResourceMode,
    costs: CostConfig,
    banned: Vec<Uuid>,
) -> Option<ModConfig> {
    ModConfig::new(
        mode,
        costs,
        *c.limits(),
        c.warn_first_seconds(),
        c.warn_second_seconds(),
        c.sink_seconds(),
        c.combat_lock_seconds(),
        c.attack_locks(),
        c.block_in_water(),
        c.block_in_lava(),
        c.block_while_riding(),
        banned,
        c.hud_enabled(),
    )
    .ok()
}

pub fn with_mode(c: &ModConfig, mode: ResourceMode) -> ModConfig {
    rebuild(c, mode, *c.costs(), c.banned_players().to_vec()).expect("only the mode changes")
}

pub fn with_cost(
    c: &ModConfig,
    resource: Resource,
    field: CostField,
    value: f64,
) -> Option<ModConfig> {
    let old = match resource {
        Resource::Xp => c.costs().xp,
        Resource::Hunger => c.costs().hunger,
    };
    let pick = |f: CostField, current: f64| if f == field { value } else { current };
    let updated = ResourceCosts::new(
        pick(CostField::PerSecond, old.per_second()),
        pick(CostField::PerBlockHorizontal, old.per_block_horizontal()),
        pick(CostField::PerBlockUp, old.per_block_up()),
    )
    .ok()?;
    let costs = match resource {
        Resource::Xp => CostConfig {
            xp: updated,
            hunger: c.costs().hunger,
        },
        Resource::Hunger => CostConfig {
            xp: c.costs().xp,
            hunger: updated,
        },
    };
    rebuild(c, c.mode(), costs, c.banned_players().to_vec())
}

pub fn with_banned(c: &ModConfig, id: Uuid, banned: bool) -> ModConfig {
    let mut list: Vec<Uuid> = c
        .banned_players()
        .iter()
        .copied()
        .filter(|u| *u != id)
        .collect();
    if banned {
        list.push(id);
    }
    rebuild(c, c.mode(), *c.costs(), list).expect("only the ban list changes")
}

/// Numbers for command messages: at most 2 decimal places (half up), no trailing zeros, decimal
/// comma for German clients. Java: `BigDecimal.valueOf(v).setScale(2, HALF_UP)
/// .stripTrailingZeros().toPlainString()`.
pub fn format_units(value: f64, german: bool) -> String {
    // Rust's Display of f64 is the shortest round-trip decimal, as Java's Double.toString,
    // but never in exponent form, which suits a plain decimal string.
    let s = format!("{value}");
    let (negative, digits) = match s.strip_prefix('-') {
        Some(rest) => (true, rest),
        None => (false, s.as_str()),
    };
    let (int_part, frac_part) = digits.split_once('.').unwrap_or((digits, ""));
    // all digits, scaled by 100, as a decimal digit string, then rounded half up
    let mut frac: Vec<u8> = frac_part.bytes().map(|b| b - b'0').collect();
    frac.resize(frac.len().max(3), 0);
    let round_up = frac[2] >= 5;
    let mut kept: Vec<u8> = int_part.bytes().map(|b| b - b'0').collect();
    kept.extend_from_slice(&frac[..2]);
    if round_up {
        let mut i = kept.len();
        loop {
            if i == 0 {
                kept.insert(0, 1);
                break;
            }
            i -= 1;
            if kept[i] == 9 {
                kept[i] = 0;
            } else {
                kept[i] += 1;
                break;
            }
        }
    }
    let split = kept.len() - 2;
    let int: String = kept[..split].iter().map(|d| char::from(b'0' + d)).collect();
    let int = int.trim_start_matches('0');
    let int = if int.is_empty() { "0" } else { int };
    let frac: String = kept[split..].iter().map(|d| char::from(b'0' + d)).collect();
    let frac = frac.trim_end_matches('0');
    let mut out = String::new();
    if negative && (int != "0" || !frac.is_empty()) {
        out.push('-');
    }
    out.push_str(int);
    if !frac.is_empty() {
        out.push(if german { ',' } else { '.' });
        out.push_str(frac);
    }
    out
}

/// `<mode>`: a word, any case; an unknown mode is refused with the Java mod's message.
pub struct ModeArgument;

impl CommandArgumentType for ModeArgument {
    fn kind(&self) -> CommandArgumentKind {
        CommandArgumentKind::Word
    }

    fn parse(&self, input: &str) -> Result<String, CommandArgumentError> {
        input
            .to_uppercase()
            .parse::<ResourceMode>()
            .map(|m| m.name().to_owned())
            .map_err(|_| CommandArgumentError::new(unknown_mode(input)))
    }

    fn suggest(&self, _: Option<&CommandSender>, prefix: &str) -> Vec<CommandSuggestion> {
        ResourceMode::ALL
            .into_iter()
            .map(ResourceMode::name)
            .filter(|m| m.starts_with(&prefix.to_uppercase()))
            .map(CommandSuggestion::new)
            .collect()
    }
}

/// `<xpPoints>` / `<exhaustion>`: a decimal number from 0 to 1000, as Brigadier's
/// `DoubleArgumentType.doubleArg(0, 1000)` with its messages.
pub struct AmountArgument;

pub const AMOUNT_MIN: f64 = 0.0;
pub const AMOUNT_MAX: f64 = 1000.0;

impl CommandArgumentType for AmountArgument {
    fn kind(&self) -> CommandArgumentKind {
        CommandArgumentKind::Word
    }

    fn parse(&self, input: &str) -> Result<String, CommandArgumentError> {
        let numeric = !input.is_empty()
            && input
                .chars()
                .all(|c| c.is_ascii_digit() || c == '.' || c == '-');
        let Some(v) = numeric.then(|| input.parse::<f64>().ok()).flatten() else {
            return Err(CommandArgumentError::new(tr(
                "parsing.double.invalid",
                "Invalid double '%s'",
                vec![lit(input)],
            )));
        };
        if v < AMOUNT_MIN {
            return Err(CommandArgumentError::new(tr(
                "argument.double.low",
                "Double must not be less than %s, found %s",
                vec![lit(format!("{AMOUNT_MIN:?}")), lit(format!("{v:?}"))],
            )));
        }
        if v > AMOUNT_MAX {
            return Err(CommandArgumentError::new(tr(
                "argument.double.big",
                "Double must not be more than %s, found %s",
                vec![lit(format!("{AMOUNT_MAX:?}")), lit(format!("{v:?}"))],
            )));
        }
        Ok(format!("{v:?}"))
    }

    fn suggest(&self, _: Option<&CommandSender>, _: &str) -> Vec<CommandSuggestion> {
        Vec::new()
    }
}

#[cfg(test)]
#[path = "commands_tests.rs"]
mod tests;
