# pop2-hd

An unofficial re-implementation of the DOS game **Populous II: Trials of the Olympian Gods** (Bullfrog, 1991) in Java
21 and JavaFX. The game logic follows the original tick by tick; around it there are sharper graphics, better sound,
bigger views and a two-player game over the network.

> **You need your own copy of the original game**, for example the release from GOG. This repository contains no file of
> it: no program, no graphics, no sounds, no levels. Only the screenshots of the CLASSIC look below show its graphics. At
> its first start the program copies what it needs from your installation.

## Screenshots

The land, the people and the effects are drawn in 3D, seen from the original's angle. LAND in the game requester (key R)
switches between 3D NATURAL, 3D LAYERS, 3D FLAT LAYERS and CLASSIC, the original's blocks.

![A town with walled temples and a golden colossus](docs/screenshots/town.jpg)

| | |
|---|---|
| ![A volcano erupts beside a village](docs/screenshots/volcano.jpg)<br>Volcano | ![Tidal waves run against the coast](docs/screenshots/tidal_wave.jpg)<br>Tidal wave |
| ![A thunderstorm with lightning over a village](docs/screenshots/storm.jpg)<br>Storm | ![Two columns of fire burn a track through a village](docs/screenshots/columns_of_fire.jpg)<br>Columns of fire |
| ![A village on frozen ground with snow on the roofs](docs/screenshots/winter.jpg)<br>Winter | ![A village in the desert](docs/screenshots/desert.jpg)<br>Desert |
| ![Walled towns on dark green land beside a murky sea](docs/screenshots/swamp.jpg)<br>Swamp | ![The title picture with the main menu](docs/screenshots/title.jpg)<br>Main menu |
| ![Desert hills in many thin layers](docs/screenshots/layers_hills.jpg)<br>3D LAYERS | ![The same hills with one layer for each height](docs/screenshots/flat_hills.jpg)<br>3D FLAT LAYERS |

![The game requester with the switches of the program](docs/screenshots/game_requester.jpg)

CLASSIC with hi-res graphics, enlarged from the original's pictures:

| | |
|---|---|
| ![The town with the original's blocks](docs/screenshots/classic_town.jpg)<br>Town | ![Desert hills with the original's blocks](docs/screenshots/classic_hills.jpg)<br>Hills |
| ![A volcano with the original's blocks](docs/screenshots/classic_volcano.jpg)<br>Volcano | ![Tidal waves with the original's blocks](docs/screenshots/classic_tidal_wave.jpg)<br>Tidal wave |
| ![A thunderstorm with the original's blocks](docs/screenshots/classic_storm.jpg)<br>Storm | ![Two columns of fire with the original's blocks](docs/screenshots/classic_columns_of_fire.jpg)<br>Columns of fire |

## Features

- The complete game: conquest levels, custom games, all effects and heroes, the scenario editor, saved games of the
  original.
- Full screen at any resolution, three view sizes, smooth movement, a glow around fire, lava and lightning, optional
  drawing by the graphics card.
- Hi-res graphics and remastered sounds, made on your computer from your own game files by the two tools included.
- Two-player game over UDP with rollback (only between two copies of this program, not with the DOS original).
- Corrections for faults of the original, each of which can be switched on and off.
- English and German. The original's English texts are read from your `POP2.EXE`; the German ones are a translation made for
  this project.

## Requirements

- The files of the original DOS version (`POP2.EXE`, `DATA`, `SOUND`). Tested with the GOG release.
- To build: a JDK 21. Gradle and JavaFX are downloaded by the build.
- For the hi-res graphics: [Upscayl](https://upscayl.org) and a graphics card with Vulkan.

## Build and run

```
gradlew run
```

starts the game from the project; the original's files are installed into the folder `game`. On Windows `run.bat` does
the same and passes on options, for example `run.bat --window`.

```
gradlew packageExe
```

builds the Windows program with its own Java runtime: `build/exe/pop2-hd` with `pop2-hd.exe`,
`GraphicsUpscaler.exe` and `SoundRemaster.exe`. This needs Windows. The folder can be copied to other computers; Java does
not have to be installed there.

## First start

A window looks for the original on your computer (folders above and beside the program, the GOG entry in the registry, the
usual folders for games); you can also choose its folder. 51 files and your saved games are copied. The original is not
changed and not needed afterwards. Without a window: `pop2-hd.exe --install "FOLDER OF THE ORIGINAL"`.

## The tools

Both are console programs, need no options and list them with `--help`.

| Tool | What it does |
|---|---|
| `GraphicsUpscaler.exe` | Enlarges the 4,905 pictures of the original 4x with Upscayl and writes them to `highres`. It can be stopped and continued; spoilt pictures are found and made again. `model-exceptions.txt` names other models for single pictures. |
| `SoundRemaster.exe` | Lowers the noise of the 27 recordings, adds the missing high frequencies and writes 57 sounds with 48 kHz to `highres_sound`. Plain signal processing, done in seconds. |

The results are adaptations of the original's graphics and sounds. The files are for your own use: do not publish them or
add them to this repository. Only screenshots of the program show the graphics.

## More

- [Playing: controls, options, two-player game](docs/PLAYING.md)
- [Development: structure, code style, checks](docs/DEVELOPMENT.md)
- [Licence](LICENSE.md)
- [Third-party software and notices](NOTICE.md)

## Legal

This is an unofficial project of a fan. It is not connected with, or approved by, Electronic Arts or Bullfrog
Productions. *Populous* is a trademark of its owner and is used here only to say what the program is for.

## Licence

The project's own code is under the [PolyForm Noncommercial License 1.0.0](LICENSE.md): you may use, change and pass it on
for any noncommercial purpose, together with the licence and its notices. Commercial use is not allowed. The source is
open to read, but this is not an open source licence in the usual sense.

The licence does not cover the original's graphics in the screenshots of the CLASSIC look, the German translation of the
original's texts and the software of others; see [NOTICE.md](NOTICE.md).
