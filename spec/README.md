# Shared test cases

These JSON files describe the behavior of the mod independently of the language.
The Java tests (`java/core`) and the Rust tests (`rust/core`) read the same files.
New cases go here first, then both implementations must pass them.

| File | Content |
|---|---|
| `costs.json` | Default costs and cost calculation per tick |
| `xp.json` | XP formulas and exact XP account |
| `resources.json` | Resource modes, empty detection, start conditions |
| `flight.json` | Flight phases: start, stop, warnings, sinking phase, fall distance |
| `estimate.json` | Consumption measurement and remaining time |
| `combat.json` | Combat lock |
| `config.json` | Config file: default values, error handling |
| `hud.json` | HUD: remaining time format and warning level |
| `countdown.json` | Smoothed HUD countdown on the client |

Numbers are compared with a tolerance of 1e-9. 1 tick = 0.05 s.
