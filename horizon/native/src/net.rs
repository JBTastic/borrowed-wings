//! Server to client: the flight status for the HUD, on the same channel and with the same body as
//! the Java mod's `FlightStatusPayload` (`borrowed_wings:status`: VarInt phase ordinal, then three
//! floats).
use super::client;
use super::logic::FlightPhase;
use mod_api::{PayloadCodec, PayloadId, Registrar, ToClient, VarInt};
use std::sync::OnceLock;

pub const STATUS_ID: &str = "borrowed_wings:status";

#[derive(PayloadCodec, Clone, Copy, Debug, PartialEq)]
pub struct StatusPayload {
    pub phase: VarInt,
    pub remaining_seconds: f32,
    pub warn_first: f32,
    pub warn_second: f32,
}

impl StatusPayload {
    /// The phase; an unknown ordinal (newer server) counts as idle.
    pub fn phase(&self) -> FlightPhase {
        match self.phase.0 {
            1 => FlightPhase::Flying,
            2 => FlightPhase::Sinking,
            _ => FlightPhase::Idle,
        }
    }
}

/// The send token, set once in `Hooks::register`.
pub static STATUS: OnceLock<ToClient<StatusPayload>> = OnceLock::new();

/// Declares the payload. Optional: players without the mod can still join and fly (they just
/// don't see the timer), as with the Java mod.
pub fn register(r: &mut dyn Registrar) {
    let mut payloads = r.payload_handlers();
    let mut view = payloads.registrar("1").optional();
    let token =
        view.play_to_client_typed::<StatusPayload>(PayloadId(STATUS_ID.into()), |value, _| {
            client::update(value);
            Ok(())
        });
    let _ = STATUS.set(token);
}
