# Rauchen – Smoking Mod für Minecraft

Rauchen in Minecraft, mit eigener Hand, Feuerzeug, Rauchringen und Emotes. Die Mod läuft **nur auf deinem Client**: Sie registriert keine eigenen Items oder Blöcke, und andere Spieler sehen nichts davon.

![Vorschau](docs/vorschau.gif)

## Installation

| Braucht | Version |
| --- | --- |
| Minecraft Java Edition | 26.2 |
| [Fabric Loader](https://fabricmc.net/use/installer/) | 0.19.3 oder neuer |
| [Fabric API](https://modrinth.com/mod/fabric-api) | passend zu 26.2 |

Lege `rauchen-2.0.0.jar` und die Fabric API in den Ordner `.minecraft/mods` und starte das Fabric-Profil.

## Steuerung

| Taste | Aktion |
| --- | --- |
| **R** | Anzünden oder auspacken |
| **R halten** | Ziehen, beim Loslassen ausatmen |
| **Schleichen + R** | Wegschnippen oder einstecken |
| **N** | Schachtel öffnen: Sorte und Farbe wählen |
| **K** | Emotes öffnen, dann klicken oder 1 bis 8 drücken |

Alle Tasten lassen sich in den Steuerungs-Optionen ändern.

**Rauchringe:** Halte R etwa zwei Sekunden. Sobald es klickt und „Jetzt loslassen“ erscheint, hast du eine halbe Sekunde Zeit.

## Was drin ist

![Schachtel](docs/schachtel.png)

- **Fünf Sorten:** Zigarette, Zigarre, Pfeife, Vape und Shisha. Zigarette, Zigarre und Pfeife brennen ab, die Shisha steht neben dir in der Welt.
- **Neun Farben** für Rauch, Feuerzeug, Vape und Shisha, darunter Regenbogen.
- **Animationen** in der Ich-Perspektive mit deinem Skin und in der Außenansicht (F5).
- **Asche und Funken:** Asche wird nach dem Zug abgeklopft, weggeschnippte Stummel fliegen, prallen ab und glimmen am Boden nach.
- **Acht Emotes:** Winken, Dab, Jubeln, Facepalm, Tanzen, Sitzen, Salutieren und Chillen. Bewegen beendet sie.
- Mit einem Item in der Nebenhand bleibt die Zigarette im Mund, und die Hand kommt nur zum Ziehen hoch.

![Sorten](docs/sorten.png)

## Selbst bauen

Du brauchst Java 25.

```sh
./gradlew build                 # Mod liegt danach in build/libs
./gradlew runClient             # Minecraft mit der Mod starten
./gradlew runClientGameTest     # automatischer Test im echten Client, mit Bildern
```

Modelle, Texturen und Sprachdateien erzeugt `python3 tools/assets.py` (braucht Pillow).

## English

A client-side Fabric mod for Minecraft 26.2 that lets you smoke cigarettes, cigars, a pipe, a vape or a hookah. **R** lights up, holding **R** takes a drag, sneak + **R** flicks it away, **N** opens the smoke box and **K** opens the emotes. Release after about two seconds, on the click, to blow smoke rings. Other players don't see any of it.

## Lizenz

[MIT](LICENSE)
