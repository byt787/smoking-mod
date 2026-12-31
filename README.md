<h1 align="center">Rauchen – Smoking Mod</h1>

<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-26.2-62B47A?style=for-the-badge">
  <img src="https://img.shields.io/badge/Fabric-client--side-DBB18C?style=for-the-badge">
  <img src="https://img.shields.io/github/v/release/milka161/smoking-mod?style=for-the-badge&color=8b5cf6&label=release">
  <img src="https://img.shields.io/github/license/milka161/smoking-mod?style=for-the-badge&color=blue">
</p>

Smoke in Minecraft with your own visible hand, a lighter, smoke tricks and emotes, and share it with friends. Non-smokers get soap bubbles, lollipops and snacks, and a radio plays your own music for everyone around. The mod is **purely visual**: it registers no items or blocks and changes nothing about the gameplay. Everyone who has the mod sees what the others are smoking, and the server doesn't need it.

<p align="center">
  <img src="docs/vorschau.gif" width="90%" alt="Preview of the smoking mod: smoke, tricks and emotes">
</p>

## Installation

| Requirement | Version |
| --- | --- |
| Minecraft Java Edition | 26.2 |
| [Fabric Loader](https://fabricmc.net/use/installer/) | 0.19.3 or newer |
| [Fabric API](https://modrinth.com/mod/fabric-api) | the build for 26.2 |

Download [`rauchen-5.2.0.jar`](https://github.com/milka161/smoking-mod/raw/main/download/rauchen-5.2.0.jar) (or [build it yourself](#building)), put it in `.minecraft/mods` together with Fabric API, and start the Fabric profile. Remove the jar of an older version first.

Everyone who wants to see each other needs the same version of the mod. Older jars are in [`download`](download).

## Controls

| Key | Action |
| --- | --- |
| **R** | Light up or take out |
| **Hold R** | Take a drag, release to exhale |
| **Sneak + R** | Flick away or put away |
| **J** | Pass your joint, offer a light, accept an offer, join a hookah, or join in with a high five, hug or proposal |
| **B** | Open the smoke box to pick a type, color, pattern, flavor, trick and trip |
| **U** | Open the radio |
| **Y** (labeled Z on German keyboards) | Pee, press again to stop |
| **K** | Open the emotes, then click one or press 1 to 8. Scroll or use the arrow keys to turn the page |

You can rebind every key in the controls menu. The defaults avoid the keys of Minecraft and Simple Voice Chat.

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
- **39 emotes** on five pages: the classics, dances like the floss, the robot and the worm, feelings, gestures and sports. Moving cancels them.
- **Emotes for two:** high five, hug and a marriage proposal with a ring.
- **Peeing:** a harmless pixel gag, fully clothed. Look up to aim further. It leaves small puddles and hisses on fire.
- With an item in your off hand, the cigarette stays in your mouth and your hand only comes up for a drag.
- The game text is available in English and German.

![Patterns, flavors, tricks, rolling and trips](docs/neu.png)

![Types](docs/sorten.png)

## Emotes

![Emotes](docs/emotes.png)

| Page | Emotes |
| --- | --- |
| Classics | wave, dab, cheer, facepalm, dance, sit, salute, chill |
| Dances | floss, robot, disco, kazotsky kick, chicken dance, headbang, worm, air guitar |
| Feelings | laugh, cry, angry, shiver, think, shrug, clap, sleep |
| Gestures | point, bow, flex, blow a kiss, heart hands, zombie, meditate, box |
| Duo & sports | high five, hug, propose, push-ups, jumping jacks, backflip, handstand |

For a **high five, hug or proposal**, stand within three blocks of someone who has the mod and look at them. They get a message and press **J** to join in. If they ignore you, you are left hanging after 18 seconds.

## Sharing

![Passing a joint, giving a light, sharing a hookah](docs/zusammen.png)

Look at a player who has the mod too, from up to five blocks away, and press **J**:

- **Pass a joint:** you hold it out, your friend presses J and smokes on.
- **Give a light:** if you aren't smoking, you offer your lighter. Your friend presses J and their smoke gets lit.
- **Hookah round:** stand next to a friend's hookah and press J to get your own hose.

## Radio

![Peeing, the radio menu and the radio in the world](docs/radio.png)

Press **U** and click "+ Music folder", or drop a folder on the window. Every folder with songs in it becomes an album. MP3, FLAC, OGG (Vorbis) and WAV work. Click a song and the radio appears next to you.

The others **don't need the files**, the music itself is sent to them:

| Server | Who hears it | What they need |
| --- | --- | --- |
| has this mod, or a world hosted by someone who has it | everyone within about 32 blocks of the radio, in sync | this mod |
| only has [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat) | everyone who can hear you talk, from your position | Simple Voice Chat |
| has neither | only you | |

With Simple Voice Chat, the music is mixed into your voice, even while you are muted. You need a connected microphone, and voice chat must not be disabled. If you are in a group, the group hears it like your voice. The sound is made for speech by default. If you run the server, `codec=AUDIO` in the voice chat's server settings sounds better for music.

The music is sent in mono with 32 kHz, about 16 KB per second per listener when the server has this mod.

## Multiplayer

![Another player on a server without the mod](docs/mitspieler.png)

Players see each other's smoking, tricks, patterns, hookahs and emotes if both have the mod. There are two ways this works, and the mod picks one by itself:

- **The server has the mod too** (Fabric): everything arrives immediately. The server only relays, it stores nothing. Update the mod there too, an older version drops some of the new emotes.
- **The server doesn't have the mod:** a server passes everyone's skin settings (hat, jacket, sleeves) on to nearby players. One of those eight bits is unused, and the mod blinks it like a Morse key. No other server is involved. Others see you start, or get your offer, about two to three seconds late, most emotes about four to six seconds late, drags about half a second late, and colors and patterns some seconds after that. With a very laggy connection, something can be missed until the mod repeats it.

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

MP3 playback uses [JLayer](https://central.sonatype.com/artifact/javazoom/jlayer) (LGPL), FLAC uses [jFLAC](https://central.sonatype.com/artifact/org.jflac/jflac-codec). Both are included in the jar as separate libraries.

[MIT](LICENSE)
