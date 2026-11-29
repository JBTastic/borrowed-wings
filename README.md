# Borrowed Wings

Creative-Flug im Survival, der laufend etwas kostet (XP und/oder Hunger).

- **Phase 1:** Java-Mod für Minecraft 26.3, nur Fabric (Ordner `java/`).
- **Phase 2 (später):** Rust-Port für den Horizon-Launcher (Ordner `rust/`).

## Aufbau

```
docs/   Plan, Fragen, Konzept (für beide Versionen)
spec/   gemeinsame Testfälle (JSON), gegen die Java- und Rust-Tests laufen
java/   Fabric-Mod (Gradle)
rust/   Horizon-Mod (cargo), kommt in Phase 2
```

Ein Branch `main`. Ein gemeinsames Release-Tag `vX.Y.Z` pro Release; jeder Release enthält die
Fabric-Jar und, sobald es sie gibt, die Horizon-Mod (`.hmod`).

Status: M2 fertig: Flug funktioniert serverseitig (XP-Modus, Standardwerte). 130 JUnit-Tests gegen `spec/`, 13 Gametests.

```bash
cd java
./gradlew build                                   # JUnit + Server-Gametests
xvfb-run -a ./gradlew runClientGameTest           # Client-Gametest ohne Fenster
```

- [docs/PLAN.md](docs/PLAN.md): Konzept, Architektur, Meilensteine
- [docs/FRAGEN.md](docs/FRAGEN.md): offene Entscheidungen
- [docs/REFERENZEN.md](docs/REFERENZEN.md): ähnliche Mods
- [docs/TESTEN.md](docs/TESTEN.md): automatisches Testen (Fabric und Horizon)

## Credits / Inspiration

Builder's Dream (Lothrazar), HyskExpFly (YkinLing), Flight Mod (ewewukek, MIT),
Survival Fly (Dillon8775). Es wird kein Code aus Survival Fly (All Rights Reserved)
übernommen.
