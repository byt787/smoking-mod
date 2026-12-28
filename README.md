# Rauchen – Smoking Mod for Minecraft

Smoke in Minecraft with your own visible hand, a lighter, smoke tricks and emotes, and share it with friends. Non-smokers get soap bubbles, lollipops and snacks. The mod is **purely visual**: it registers no items or blocks and changes nothing about the gameplay. Everyone who has the mod sees what the others are smoking, and the server doesn't need it.

![Preview](docs/vorschau.gif)

## Installation

| Requirement | Version |
| --- | --- |
| Minecraft Java Edition | 26.2 |
| [Fabric Loader](https://fabricmc.net/use/installer/) | 0.19.3 or newer |
| [Fabric API](https://modrinth.com/mod/fabric-api) | the build for 26.2 |

Download [`rauchen-4.0.0.jar`](https://github.com/byt787/smoking-mod/raw/main/download/rauchen-4.0.0.jar) (or [build it yourself](#building)), put it in `.minecraft/mods` together with Fabric API, and start the Fabric profile. Remove the jar of an older version first.

Everyone who wants to see each other needs the same version of the mod. Older jars are in [`download`](download).

## Controls

| Key | Action |
| --- | --- |
| **R** | Light up or take out |
| **Hold R** | Take a drag, release to exhale |
| **Sneak + R** | Flick away or put away |
| **J** | Pass your joint, offer a light, accept an offer, or join a hookah |
| **N** | Open the smoke box to pick a type, color, pattern, flavor, trick and trip |
| **K** | Open the emotes, then click one or press 1 to 8 |

You can rebind every key in the controls menu.

**Smoke tricks:** hold R for about two seconds. When you hear a click and see "Release now", you have half a second to let go. The smoke box lets you choose between rings, twin rings, a ring through a ring, and dragon smoke from your nose.

## Features

![Smoke box](docs/schachtel.png)

- **Nine things to smoke:** cigarette, cigar, pipe, vape, hookah, joint, bong, dragon pipe and bubble pipe. Some of them burn down, and the hookah stands next to you in the world.
- **Six smoke-free things:** soap bubbles, lollipop, bubble gum, coffee, energy drink and chips. They have their own tab in the smoke box.
- **Nine colors** for the smoke and most devices, including rainbow.
- **Patterns** for lighter, vape and bong: creeper, enderman, flames, hearts and galaxy.
- **Vape flavors** with their own vapor color and particles: strawberry, mint, blueberry, lemon and melon.
- **Roll your own joint** in three steps with R. You can turn this off in the smoke box.
- **Trips:** after a joint or bong you get shifting colors, slow motion, a rainbow sky or dancing blocks, by choice or at random. It fades after about 90 seconds. Lower or turn it off with Minecraft's own "Distortion Effects" option.
- **Animations** in first person with your own skin, and in third person (F5).
- **Ash and sparks:** ash is tapped off after a drag. Flicked butts fly, bounce off walls and keep smoldering on the ground.
- **Eight emotes:** wave, dab, cheer, facepalm, dance, sit, salute and chill. Moving cancels them.
- With an item in your off hand, the cigarette stays in your mouth and your hand only comes up for a drag.
- The game text is available in English and German.

![Patterns, flavors, tricks, rolling and trips](docs/neu.png)

![Types](docs/sorten.png)

## Sharing

![Passing a joint, giving a light, sharing a hookah](docs/zusammen.png)

Look at a player who has the mod too, from up to five blocks away, and press **J**:

- **Pass a joint:** you hold it out, your friend presses J and smokes on.
- **Give a light:** if you aren't smoking, you offer your lighter. Your friend presses J and their smoke gets lit.
- **Hookah round:** stand next to a friend's hookah and press J to get your own hose.

## Multiplayer

![Another player on a server without the mod](docs/mitspieler.png)

Players see each other's smoking, tricks, patterns, hookahs and emotes if both have the mod. There are two ways this works, and the mod picks one by itself:

- **The server has the mod too** (Fabric): everything arrives immediately. The server only relays, it stores nothing.
- **The server doesn't have the mod:** a server passes everyone's skin settings (hat, jacket, sleeves) on to nearby players. One of those eight bits is unused, and the mod blinks it like a Morse key. No other server is involved. Others see you start, or get your offer, about two to three seconds late, drags about half a second late, and colors and patterns some seconds after that. With a very laggy connection, something can be missed until the mod repeats it.

The second way sends a few extra settings packets while you smoke and somebody is nearby. It was tested on a plain Minecraft server, not with anti-cheat plugins or on large public servers. To turn it off, set `ohne_server_teilen=false` in `config/rauchen.properties`.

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
