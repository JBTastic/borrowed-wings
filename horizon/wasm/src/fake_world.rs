//! In-memory [`World`] for the tests: players with abilities, XP, food, a position and what the
//! mod did to them. XP is kept as vanilla does (level + progress); fluids per block.
use super::texts::plain;
use super::world::{Abilities, Experience, Fluid, Food, Status, World};
use mod_api::Text;
use std::collections::{BTreeMap, HashMap, HashSet};

#[derive(Clone, Debug)]
pub struct FakePlayer {
    pub name: String,
    pub entity: i32,
    pub creative: bool,
    pub abilities: Abilities,
    pub position: [f64; 3],
    pub eye_height: f64,
    pub on_ground: bool,
    pub passenger: bool,
    pub level: i32,
    pub points_into_level: i32,
    pub food: Food,
    pub has_mod: bool,
    // what happened
    pub ability_updates: u32,
    pub exhaustion_added: f64,
    pub action_bar: Vec<String>,
    pub plings: Vec<f32>,
    pub slow_falling: Option<i32>,
    pub statuses: Vec<Status>,
    pub fall_resets: u32,
    pub fall_damage: Vec<f32>,
    pub attributes: HashMap<String, f64>,
}

impl FakePlayer {
    pub fn new(name: &str, entity: i32) -> Self {
        Self {
            name: name.to_owned(),
            entity,
            creative: false,
            abilities: Abilities::default(),
            position: [0.5, 64.0, 0.5],
            eye_height: 1.62,
            on_ground: true,
            passenger: false,
            level: 30,
            points_into_level: 0,
            food: Food::default(),
            has_mod: true,
            ability_updates: 0,
            exhaustion_added: 0.0,
            action_bar: Vec::new(),
            plings: Vec::new(),
            slow_falling: None,
            statuses: Vec::new(),
            fall_resets: 0,
            fall_damage: Vec::new(),
            attributes: HashMap::new(),
        }
    }

    pub fn total_points(&self) -> i64 {
        super::logic::xp::total_points_for_level(self.level).unwrap()
            + i64::from(self.points_into_level)
    }

    pub fn set_total_points(&mut self, total: i64) {
        self.level = super::logic::xp::level_for_total_points(total).unwrap();
        self.points_into_level = super::logic::xp::points_into_level(total).unwrap() as i32;
    }
}

#[derive(Default)]
pub struct FakeWorld {
    pub players: BTreeMap<u128, FakePlayer>,
    pub water: HashSet<[i32; 3]>,
    pub lava: HashSet<[i32; 3]>,
    /// Entity ids of living non-player entities.
    pub living: HashSet<i32>,
    pub non_living: HashSet<i32>,
}

impl FakeWorld {
    pub fn join(&mut self, uuid: u128, name: &str) -> &mut FakePlayer {
        let entity = 100 + self.players.len() as i32;
        self.players
            .entry(uuid)
            .or_insert_with(|| FakePlayer::new(name, entity))
    }

    pub fn p(&mut self, uuid: u128) -> &mut FakePlayer {
        self.players.get_mut(&uuid).expect("joined")
    }
}

impl World for FakeWorld {
    fn players(&self) -> Vec<u128> {
        self.players.keys().copied().collect()
    }
    fn creative_or_spectator(&self, p: u128) -> bool {
        self.players[&p].creative
    }
    fn entity_id(&self, p: u128) -> Option<i32> {
        Some(self.players.get(&p)?.entity)
    }
    fn name(&self, p: u128) -> Option<String> {
        Some(self.players.get(&p)?.name.clone())
    }
    fn abilities(&self, p: u128) -> Option<Abilities> {
        Some(self.players.get(&p)?.abilities)
    }
    fn set_flight(&mut self, p: u128, may_fly: bool, flying: bool) {
        let pl = self.p(p);
        pl.abilities.may_fly = may_fly;
        pl.abilities.flying = flying;
        pl.ability_updates += 1;
    }
    fn position(&self, p: u128) -> Option<[f64; 3]> {
        Some(self.players.get(&p)?.position)
    }
    fn eye_position(&self, p: u128) -> Option<[f64; 3]> {
        let pl = self.players.get(&p)?;
        Some([
            pl.position[0],
            pl.position[1] + pl.eye_height,
            pl.position[2],
        ])
    }
    fn on_ground(&self, p: u128) -> bool {
        self.players[&p].on_ground
    }
    fn is_passenger(&self, p: u128) -> bool {
        self.players[&p].passenger
    }
    fn fluid_at(&self, _p: u128, block: [i32; 3], fluid: Fluid) -> bool {
        match fluid {
            Fluid::Water => self.water.contains(&block),
            Fluid::Lava => self.lava.contains(&block),
        }
    }
    fn experience(&self, p: u128) -> Option<Experience> {
        let pl = self.players.get(&p)?;
        let needed = super::logic::xp::points_for_next_level(pl.level).unwrap();
        Some(Experience {
            level: pl.level,
            progress: pl.points_into_level as f32 / needed as f32,
            needed,
        })
    }
    fn set_experience(&mut self, p: u128, level: i32, points: i32) {
        let pl = self.p(p);
        pl.level = level;
        pl.points_into_level = points;
    }
    fn food(&self, p: u128) -> Option<Food> {
        Some(self.players.get(&p)?.food)
    }
    fn add_exhaustion(&mut self, p: u128, amount: f32) {
        let pl = self.p(p);
        pl.exhaustion_added += f64::from(amount);
        // vanilla FoodData: at 4 exhaustion, take a saturation point, else a food point
        pl.food.exhaustion = (pl.food.exhaustion + amount).min(40.0);
        while pl.food.exhaustion > 4.0 {
            pl.food.exhaustion -= 4.0;
            if pl.food.saturation > 0.0 {
                pl.food.saturation = (pl.food.saturation - 1.0).max(0.0);
            } else {
                pl.food.level = (pl.food.level - 1).max(0);
            }
        }
    }
    fn reset_fall_distance(&mut self, p: u128) {
        self.p(p).fall_resets += 1;
    }
    fn action_bar(&mut self, p: u128, line: Text) {
        self.p(p).action_bar.push(plain(&line));
    }
    fn play_pling(&mut self, p: u128, pitch: f32) {
        self.p(p).plings.push(pitch);
    }
    fn add_slow_falling(&mut self, p: u128, ticks: i32) {
        self.p(p).slow_falling = Some(ticks);
    }
    fn remove_slow_falling(&mut self, p: u128) {
        self.p(p).slow_falling = None;
    }
    fn send_status(&mut self, p: u128, status: Status) -> bool {
        let pl = self.p(p);
        if !pl.has_mod {
            return false;
        }
        pl.statuses.push(status);
        true
    }
    fn is_living(&self, entity_id: i32) -> Option<bool> {
        if self.players.values().any(|p| p.entity == entity_id) || self.living.contains(&entity_id)
        {
            Some(true)
        } else if self.non_living.contains(&entity_id) {
            Some(false)
        } else {
            None
        }
    }
    fn attribute(&self, p: u128, id: &str) -> Option<f64> {
        self.players.get(&p)?.attributes.get(id).copied()
    }
    fn hurt_by_fall(&mut self, p: u128, amount: f32) {
        self.p(p).fall_damage.push(amount);
    }
}
