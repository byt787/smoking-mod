# Rauchen – Smoking Mod for Minecraft

Smoke in Minecraft with your own visible hand, a lighter, smoke rings and emotes. The mod is **client-side only**: it registers no items or blocks, and other players don't see any of it.

![Preview](docs/vorschau.gif)

## Installation

| Requirement | Version |
| --- | --- |
| Minecraft Java Edition | 26.2 |
| [Fabric Loader](https://fabricmc.net/use/installer/) | 0.19.3 or newer |
| [Fabric API](https://modrinth.com/mod/fabric-api) | the build for 26.2 |

[Build the mod](#building) to get `rauchen-2.0.0.jar`, put it in `.minecraft/mods` together with Fabric API, and start the Fabric profile.

## Controls

| Key | Action |
| --- | --- |
| **R** | Light up or take out |
| **Hold R** | Take a drag, release to exhale |
| **Sneak + R** | Flick away or put away |
| **N** | Open the smoke box to pick a type and color |
| **K** | Open the emotes, then click one or press 1 to 8 |

You can rebind every key in the controls menu.

**Smoke rings:** hold R for about two seconds. When you hear a click and see "Release now for smoke rings!", you have half a second to let go.

## Features

![Smoke box](docs/schachtel.png)

- **Five types:** cigarette, cigar, pipe, vape and hookah. Cigarettes, cigars and pipes burn down, and the hookah stands next to you in the world.
- **Nine colors** for the smoke, lighter, vape and hookah, including rainbow.
- **Animations** in first person with your own skin, and in third person (F5).
- **Ash and sparks:** ash is tapped off after a drag. Flicked butts fly, bounce off walls and keep smoldering on the ground.
- **Eight emotes:** wave, dab, cheer, facepalm, dance, sit, salute and chill. Moving cancels them.
- With an item in your off hand, the cigarette stays in your mouth and your hand only comes up for a drag.
- The game text is available in English and German.

![Types](docs/sorten.png)

## Building

You need Java 25.

```sh
./gradlew build                 # the mod ends up in build/libs
./gradlew runClient             # start Minecraft with the mod
./gradlew runClientGameTest     # automated test in the real client, with screenshots
```

`python3 tools/assets.py` generates the models, textures and language files. It needs Pillow.

## License

[MIT](LICENSE)
