//! The written config file keeps its exact layout (field order, 2-space indent, number format),
//! independent of how the JSON is produced.
use borrowed_wings_core::*;

fn strip(s: &str) -> &str {
    s.strip_suffix('\n').unwrap_or(s)
}

#[test]
fn default_config_text() {
    assert_eq!(
        config_codec::write(&ModConfig::default()),
        strip(include_str!("golden/config_default.json"))
    );
}

#[test]
fn custom_config_text() {
    let c = ModConfig::new(
        ResourceMode::XpThenHunger,
        CostConfig {
            xp: ResourceCosts::new(0.1 + 0.2, 1e-7, 12.0).unwrap(),
            hunger: ResourceCosts::new(0.0, 1e20, 0.5).unwrap(),
        },
        ResourceLimits::new(12, 9, 0).unwrap(),
        10.0,
        5.0,
        3.25,
        0.0,
        true,
        false,
        true,
        false,
        vec![
            Uuid::parse("00000000-0000-0000-0000-000000000001").unwrap(),
            Uuid::parse("123e4567-e89b-12d3-a456-426614174000").unwrap(),
        ],
        false,
    )
    .unwrap();
    assert_eq!(
        config_codec::write(&c),
        strip(include_str!("golden/config_custom.json"))
    );
}
