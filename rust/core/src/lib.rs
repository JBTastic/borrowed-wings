//! Pure game logic of Borrowed Wings, without any Minecraft dependency.
//!
//! This crate is a faithful port of the Java module `java/core`; both are tested against the
//! shared, language-independent cases in `spec/*.json`. Floating-point operations are performed
//! in the same order as in Java so that results match bit for bit (or within 1e-9).

// JSON library under a crate-local name: modules write `super::json`, so the same files also
// compile as a module of the Horizon mod (`horizon/src/core/`), where serde_json comes from mod_api.
use serde_json as json;

pub mod combat;
pub mod config;
pub mod config_codec;
pub mod costs;
pub mod countdown;
pub mod error;
pub mod flight;
pub mod hud;
mod jmath;
pub mod motion;
pub mod remaining;
pub mod resources;
pub mod uuid;
pub mod xp;

pub use combat::CombatLock;
pub use config::{ConfigDraft, ModConfig};
pub use config_codec::ParseResult;
pub use costs::{CostConfig, ResourceCosts};
pub use countdown::CountdownSmoother;
pub use error::InvalidArgument;
pub use flight::{FlightEvent, FlightInput, FlightOutput, FlightPhase, FlightRules, FlightSession};
pub use hud::Level;
pub use motion::MotionPredictor;
pub use resources::{Charge, ResourceLimits, ResourceMode};
pub use uuid::Uuid;
pub use xp::XpAccount;
