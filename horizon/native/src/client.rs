//! Client side: the last flight status from the server, the smoothed countdown and the HUD
//! element next to the hotbar (the Java mod's `ClientFlightState` and `FlightHud`).
use super::logic::{CountdownSmoother, FlightPhase, FlightRules, Level, hud};
use super::net::StatusPayload;
use mod_api::DrawContext;
use std::sync::{LazyLock, Mutex, MutexGuard};

const SECONDS_PER_TICK: f64 = 0.05;
const WHITE: u32 = 0xFFFF_FFFF;
const YELLOW: u32 = 0xFFFF_FF55;
const RED: u32 = 0xFFFF_5555;
const HOTBAR_HALF_WIDTH: i32 = 91;
const GAP: i32 = 6;

/// Id of the HUD layer, drawn right above vanilla's hotbar.
pub const LAYER: &str = "borrowed_wings:flight_time";

#[derive(Debug, Default)]
pub struct ClientFlight {
    last: Option<StatusPayload>,
    smoother: CountdownSmoother,
}

impl ClientFlight {
    pub fn update(&mut self, payload: StatusPayload) {
        self.last = Some(payload);
        if payload.phase() == FlightPhase::Flying {
            self.smoother.target(f64::from(payload.remaining_seconds));
        } else {
            self.smoother.reset();
        }
    }

    /// Every client tick (not while the game is paused).
    pub fn tick(&mut self) {
        if self.last.is_some_and(|s| s.phase() == FlightPhase::Flying) {
            self.smoother.tick(SECONDS_PER_TICK);
        }
    }

    pub fn clear(&mut self) {
        self.last = None;
        self.smoother.reset();
    }

    /// The text and its colour, or nothing when not flying or sinking.
    pub fn hud_text(&self) -> Option<(String, u32)> {
        let s = self.last?;
        match s.phase() {
            FlightPhase::Idle => None,
            FlightPhase::Sinking => Some(("\u{2708} !".to_owned(), RED)),
            FlightPhase::Flying => {
                let seconds = self.smoother.display();
                let rules =
                    FlightRules::new(f64::from(s.warn_first), f64::from(s.warn_second), 0, 0.0)
                        .unwrap_or_default();
                let color = match hud::level(seconds, &rules) {
                    Level::Normal => WHITE,
                    Level::Warn => YELLOW,
                    Level::Critical => RED,
                };
                Some((format!("\u{2708} {}", hud::format(seconds)), color))
            }
        }
    }

    /// Remaining flight time next to the hotbar, on the side without the offhand slot.
    pub fn draw(&self, draw: &mut dyn DrawContext, hud_enabled: bool, main_hand_left: bool) {
        if !hud_enabled {
            return;
        }
        let Some((text, color)) = self.hud_text() else {
            return;
        };
        let [width, height] = draw.size();
        let center = width as i32 / 2;
        let offhand_left = !main_hand_left;
        let x = if offhand_left {
            center + HOTBAR_HALF_WIDTH + GAP
        } else {
            center - HOTBAR_HALF_WIDTH - GAP - draw.text_width(&text) as i32
        };
        let y = height as i32 - 15;
        draw.text(&text, [x as f32, y as f32], color, true);
    }
}

static CLIENT: LazyLock<Mutex<ClientFlight>> = LazyLock::new(Mutex::default);

pub fn state() -> MutexGuard<'static, ClientFlight> {
    CLIENT.lock().unwrap_or_else(|e| e.into_inner())
}

/// A status arrived from the server.
pub fn update(payload: StatusPayload) {
    state().update(payload);
}

#[cfg(test)]
mod tests {
    use super::*;
    use mod_api::VarInt;

    #[derive(Default)]
    struct Canvas {
        texts: Vec<(String, [f32; 2], u32, bool)>,
    }

    impl DrawContext for Canvas {
        fn size(&self) -> [f32; 2] {
            [427.0, 240.0]
        }
        fn text(&mut self, text: &str, at: [f32; 2], argb: u32, shadow: bool) {
            self.texts.push((text.to_owned(), at, argb, shadow));
        }
        fn text_width(&self, text: &str) -> f32 {
            6.0 * text.chars().count() as f32
        }
    }

    fn status(phase: i32, remaining: f32) -> StatusPayload {
        StatusPayload {
            phase: VarInt(phase),
            remaining_seconds: remaining,
            warn_first: 10.0,
            warn_second: 5.0,
        }
    }

    #[test]
    fn nothing_while_idle_or_hidden() {
        let mut c = ClientFlight::default();
        let mut canvas = Canvas::default();
        c.draw(&mut canvas, true, false);
        c.update(status(0, 0.0));
        c.draw(&mut canvas, true, false);
        c.update(status(1, 100.0));
        c.draw(&mut canvas, false, false);
        assert!(canvas.texts.is_empty());
    }

    #[test]
    fn right_of_the_hotbar_for_right_handers() {
        let mut c = ClientFlight::default();
        c.update(status(1, 83.0));
        let mut canvas = Canvas::default();
        c.draw(&mut canvas, true, false);
        assert_eq!(
            canvas.texts,
            [("\u{2708} 1:23".to_owned(), [310.0, 225.0], WHITE, true)]
        );
    }

    #[test]
    fn left_of_the_hotbar_for_left_handers() {
        let mut c = ClientFlight::default();
        c.update(status(1, 83.0));
        let mut canvas = Canvas::default();
        c.draw(&mut canvas, true, true);
        // 213 - 91 - 6 - 6 * 6
        assert_eq!(canvas.texts[0].1, [80.0, 225.0]);
    }

    #[test]
    fn colours_follow_the_warnings() {
        let mut c = ClientFlight::default();
        c.update(status(1, 8.0));
        assert_eq!(c.hud_text().unwrap().1, YELLOW);
        c.clear();
        c.update(status(1, 4.0));
        assert_eq!(c.hud_text().unwrap().1, RED);
        c.update(status(2, 0.0));
        assert_eq!(c.hud_text().unwrap(), ("\u{2708} !".to_owned(), RED));
    }

    #[test]
    fn counts_down_between_updates() {
        let mut c = ClientFlight::default();
        c.update(status(1, 60.0));
        for _ in 0..21 {
            c.tick();
        }
        assert_eq!(c.hud_text().unwrap().0, "\u{2708} 0:59");
    }
}
