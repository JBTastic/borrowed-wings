# Gemeinsame Testfälle

Diese JSON-Dateien beschreiben das Verhalten der Mod unabhängig von der Sprache.
Die Java-Tests (`java/core`) und später die Rust-Tests (`rust/`) lesen dieselben Dateien.
Neue Fälle kommen zuerst hierher (Test-Driven Development).

| Datei | Inhalt |
|---|---|
| `costs.json` | Standardkosten und Kostenrechnung pro Tick |
| `xp.json` | XP-Formeln und exaktes XP-Konto |
| `resources.json` | Ressourcen-Modi, Leer-Erkennung, Startbedingungen |
| `flight.json` | Flugphasen: Start, Stopp, Warnungen, Sinkphase, Fallhöhe |
| `estimate.json` | Verbrauchsmessung und Restzeit |
| `combat.json` | Kampfsperre |
| `config.json` | Config-Datei: Standardwerte, Fehlerbehandlung |
| `hud.json` | HUD: Restzeit-Format und Warnstufe |
| `countdown.json` | geglätteter HUD-Countdown im Client |

Zahlen werden mit Toleranz 1e-9 verglichen. 1 Tick = 0,05 s.
