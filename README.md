# Borrowed Wings

Creative-Flug im Survival, der laufend etwas kostet: XP und/oder Hunger.
Doppelsprung wie im Kreativmodus, solange man es sich leisten kann.

- **Phase 1:** Java-Mod für Minecraft 26.3, nur Fabric (Ordner `java/`).
- **Phase 2 (später):** Rust-Port für den Horizon-Launcher (Ordner `rust/`).

## Features

- **Fliegen wie im Kreativmodus** (Doppelsprung, gleiche Geschwindigkeit), aber es kostet:
  - Grundbetrag pro Sekunde (auch beim Schweben) + Zuschlag pro Block seitwärts + pro Block aufwärts.
  - Bezahlen mit **XP-Punkten** (Standard), **Hunger**, erst XP dann Hunger, erst Hunger dann XP, oder beidem.
  - XP wird exakt in Punkten abgerechnet (keine Rundungsfehler wie bei Vanilla).
- **Mindestwerte zum Starten** (Standard: 1 Level bzw. Hunger 8).
- **Warnungen** bei 10 s und 5 s Restzeit (Text + Ton). Ist alles verbraucht: 3 s langsames Sinken, dann freier Fall.
- **Fallschaden:** im Flug keiner; der Flugstart setzt die Fallhöhe zurück (Abfangen kurz vor dem Boden geht).
- **Einschränkungen** (abschaltbar): kein Flug in Wasser, Lava, beim Reiten; 5 s Kampfsperre nach Schaden durch Mobs/Spieler (Fallschaden zählt nicht).
- **HUD:** Restflugzeit neben der Hotbar (weiß/gelb/rot).
- **Config-Oberfläche** (YACL, über Mod Menu erreichbar) und Datei `config/borrowed_wings.json`.
- Kreativ- und Zuschauermodus bleiben unberührt.

Standardkosten: 1,5 XP-Punkte/s beim Schweben, +0,15 pro Block seitwärts, +0,25 pro Block aufwärts.
Level 30 reicht damit für ca. 15 min Schweben oder ca. 7 min Reisen (Herleitung in [docs/PLAN.md](docs/PLAN.md)).

## Installation

Benötigt **Fabric Loader**, **Fabric API** und **YACL** (YetAnotherConfigLib); **Mod Menu** ist optional.
Die Mod muss **auf dem Client und auf dem Server** installiert sein (im Einzelspieler einfach in den `mods`-Ordner).
Ohne Mod auf dem Client kann man auf einem Server trotzdem fliegen, sieht aber keine HUD-Anzeige.

## Befehle

| Befehl | Wer | Wirkung |
|---|---|---|
| `/flight` | alle | eigener Status: Modus, Phase, Schwebezeit übrig |
| `/borrowedwings menu` | alle | Config-Oberfläche öffnen (Client-Mod nötig) |
| `/borrowedwings mode` | OP | aktueller Modus, Standard und erlaubte Werte |
| `/borrowedwings mode <XP\|HUNGER\|XP_THEN_HUNGER\|HUNGER_THEN_XP\|BOTH>` | OP | womit bezahlt wird |
| `/borrowedwings cost` | OP | alle Kosten: aktuell und Standard, mit Einheiten |
| `/borrowedwings cost xp [<feld>]` / `cost hunger [<feld>]` | OP | Kosten einer Ressource bzw. eines Felds anzeigen |
| `/borrowedwings cost xp <feld> <xpPoints>` | OP | XP-Kosten setzen (in XP-Punkten) |
| `/borrowedwings cost hunger <feld> <exhaustion>` | OP | Hunger-Kosten setzen (in Erschöpfung) |
| `/borrowedwings ban <spieler>` / `unban <spieler>` | OP | Spieler darf nicht (mehr) fliegen |
| `/borrowedwings bans` | OP | Liste der gesperrten Spieler |
| `/borrowedwings reload` | OP | Config-Datei neu laden |

Felder: `perSecond` (immer beim Fliegen, auch beim Schweben), `perBlockHorizontal` (pro Block
seitwärts), `perBlockUp` (pro Block aufwärts; Sinken kostet nichts extra).

Einheiten:
- **XP-Punkte**: Erfahrungspunkte. Level 1 kostet 7 Punkte, höhere Level brauchen mehr
  (Level 30 = 1395 Punkte insgesamt).
- **Erschöpfung** (exhaustion), wie in Vanilla: **4,0 Erschöpfung = 1 Sättigungspunkt bzw. eine
  halbe Hungerkeule**. Zum Vergleich: Sprinten kostet 0,1 Erschöpfung pro Block.

Änderungen per Befehl werden sofort gespeichert.

## Entwicklung

```bash
cd java
./gradlew build                                    # JUnit + Server-Gametests
xvfb-run -a ./gradlew runClientGameTest            # Client-Gametests ohne Fenster
./gradlew runProductionClientGameTest              # fertige Jar in Produktionsumgebung starten
```

Fertige Jar: `java/build/libs/borrowed-wings-<version>.jar`.

Aufbau:

```
docs/   Plan, Fragen, Konzept (für beide Versionen)
spec/   gemeinsame Testfälle (JSON), gegen die Java- und Rust-Tests laufen
java/   Fabric-Mod (Gradle): core/ = reine Logik, src/ = Mod, src/gametest/ = Spiel-Tests
rust/   Horizon-Mod (cargo), kommt in Phase 2
```

Ein Branch `main`. Ein gemeinsames Release-Tag `vX.Y.Z` pro Release; jeder Release enthält die
Fabric-Jar und, sobald es sie gibt, die Horizon-Mod (`.hmod`). Releases baut GitHub Actions
automatisch beim Pushen eines Tags (`.github/workflows/release.yml`).

- [docs/PLAN.md](docs/PLAN.md): Konzept, Architektur, Meilensteine, Veröffentlichung
- [docs/FRAGEN.md](docs/FRAGEN.md): Entscheidungen
- [docs/REFERENZEN.md](docs/REFERENZEN.md): ähnliche Mods
- [docs/TESTEN.md](docs/TESTEN.md): automatisches Testen (Fabric und Horizon)

## Credits / Inspiration

Builder's Dream (Lothrazar), HyskExpFly (YkinLing), Flight Mod (ewewukek, MIT),
Survival Fly (Dillon8775). Es wird kein Code aus Survival Fly (All Rights Reserved)
übernommen.

Lizenz: MIT (siehe [LICENSE](LICENSE)).
