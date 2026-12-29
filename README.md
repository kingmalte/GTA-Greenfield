# Greenfield Stories: Blutgeld

Ein Modpack im GTA-Stil für **Minecraft 1.21.1 (NeoForge)** auf der Karte [Greenfield v0.5.4](https://www.greenfieldmc.net).

Dein Bruder Danny ist tot, die Polizei nennt es einen Unfall. Du steigst in Greenfield aus dem Flugzeug, mit einem Handy, etwas Geld und seinem letzten Brief.

- **Story:** 19 Hauptmissionen in 4 Akten mit zwei Enden, dazu Rennen, Lieferungen, Auftragsziele und versteckte Tonbänder. Deutsch und Englisch, je nach Spracheinstellung (voreingestellt ist Deutsch).
- **Polizei:** 1 bis 5 Sterne. Zeugen melden Verbrechen, bei einem Stern wird verhaftet, ab zwei geschossen, ab vier kommt SWAT.
- **Autos:** elf Modelle zum Klauen, Kaufen, Reparieren und Umlackieren, Verkehr auf den Straßen, Karosserieschäden, Explosionen.
- **Waffen:** aus [TaCZ](https://modrinth.com/mod/timeless-and-classics-zero), gekauft in Waffenläden mit dem Geld der Stadt.
- **Stadtleben:** Passanten, Gangs, Läden, Kliniken, Raubüberfälle, ein Handy mit Karte, Taxi, Garage, Anwalt und Aufträgen.

## Installieren

1. **Modpack:** `Greenfield-Stories-<Version>.mrpack` in der Modrinth App, in Prism Launcher oder ATLauncher importieren. Empfohlen sind 6 GB Arbeitsspeicher.
2. **Storybound 0.3.0:** die JAR-Datei in den Ordner `mods` der Instanz legen. Ohne sie funktioniert die Stadt, aber es gibt keine Story. Das Projekt liegt auf [github.com/dzenthai/storybound](https://github.com/dzenthai/storybound). Stand Dezember 2026 gibt es dort noch kein fertiges Release, die offizielle Datei bekommst du dann vom Autor.
3. **Karte:** Spiel starten und im Hauptmenü auf **Greenfield-Karte einrichten** klicken. Der Knopf führt zur Download-Seite des Greenfield-Teams. Die heruntergeladene ZIP-Datei wählst du dort aus oder ziehst sie ins Fenster, der Rest geht automatisch.
4. Im Hauptmenü auf **Greenfield Stories spielen** klicken.

Die Karte stammt aus Minecraft 1.17. Fragt Minecraft beim ersten Öffnen nach einer Sicherung, kannst du sie überspringen, solange du die ZIP-Datei behältst.

**Warum sind Karte und Storybound nicht dabei?** Die Karte darf nur das Greenfield-Team verteilen. Von Storybound darf nur die veröffentlichte Originaldatei beiliegen, und eine öffentliche Download-Adresse für den Launcher gibt es noch nicht. Mit der Originaldatei lässt sich ein Pack bauen, das alles enthält, siehe [Bauen](#bauen).

## Steuerung

| Taste | |
|---|---|
| F | Ein- und aussteigen, Auto klauen |
| W A S D, Leertaste | Fahren, Handbremse |
| N | Hupe, im Streifenwagen die Sirene |
| P | Handy |
| H | Mit Personen reden |
| J | Tagebuch |
| Rechtsklick auf Verkäufer | Laden öffnen |
| Waffe auf Verkäufer richten | Überfall |

Die Waffentasten stehen unter *Optionen → Steuerung → TaCZ*.

**Gescheitert?** Nach Tod oder Verhaftung fragt das Handy, ob du es noch einmal versuchen willst. Später geht das über *Handy → Aufträge*. Hängt eine Mission, hilft derselbe Knopf.

## Zu mehreren spielen

Auf einem Server kommen dieselben Mods in `mods` (ohne Sodium, Iris, EntityCulling, ImmediatelyFast), dazu `config` aus dem Pack und die Karte als Welt. Erkennt der Server Greenfield nicht am Namen, schaltet `/streetlife setup` die Stadt ein. Eine Crew aus dem Story-Menü teilt sich Aufträge und Fortschritt.

Das Greenfield-Team verlangt, dass Server und Videos auf [www.greenfieldmc.net](https://www.greenfieldmc.net) verlinken.

## Einstellen

`config/streetlife-common.toml`: Zahl der Passanten, Autos und Polizisten, Schaden, Startgeld, Zeit bis zur Verhaftung. Spieler sind im Abenteuermodus, damit die Karte heil bleibt. Das lässt sich dort abschalten.

Befehle für Operatoren: `/streetlife` (`setup`, `off`, `status`, `money`, `wanted`, `gun`, `ammo`, `owncar`, `tp`, `fixcar`).

## Bauen

Nötig sind Java 21 und Python 3.

```bash
(cd mod && bash ./gradlew build)
```

```bash
python3 pack/build.py
```

Das Pack liegt danach in `dist/`. Mit `--storybound-jar <Datei>` kommt die offizielle, unveränderte Storybound-Datei mit hinein.

| Ordner | |
|---|---|
| `mod/` | Die Mod *Greenfield Streetlife*: Autos, Polizei, Menschen, Läden, Handy, Missionsbausteine |
| `story/campaign.py` | Die ganze Geschichte. `python3 story/campaign.py` schreibt daraus die Storybound-Dateien |
| `pack/` | Modliste, Einstellungen und das Bauskript |

Tests: `bash ./gradlew runGameTestServer` prüft Autos, Polizei und Missionen. `bash ./gradlew runValidateStory` prüft die Story (Storybound muss in `run/validate/mods` liegen).

## Rechte

Code und Story: MIT, siehe [LICENSE](LICENSE). Karte: © Greenfield-Team, [www.greenfieldmc.net](https://www.greenfieldmc.net). Storybound: © dzenthai. TaCZ und die übrigen Mods gehören ihren Autoren und werden vom Launcher von Modrinth geladen. Dieses Projekt gehört weder zu Rockstar Games noch zu Mojang oder zum Greenfield-Team.
