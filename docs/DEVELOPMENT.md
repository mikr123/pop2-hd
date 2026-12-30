# Development

## Structure

| Package | Content |
|---|---|
| `pop2.logic` | The game: objects, effects, computer deity, level building. The state of the game consists of objects with fields (`GameState` holds them together); `GameState` turns them into the memory of the original and back, so saved games of the original can be loaded and written |
| `pop2.gfx` | Picture formats of the original, drawing of the close-up, hi-res pictures, bloom |
| `pop2.sound` | Sound driver data, sound control, mixer |
| `pop2.ui` | Screens, requesters, mouse and keyboard, settings; without a window |
| `pop2.fx` | The JavaFX window, drawing by the graphics card, the window for the installation |
| `pop2.land3d` | The land in 3D with jMonkeyEngine: a project of its own, [land3d](../land3d/README.md). The game knows only `pop2.gfx.LandEngine` and runs without it too |
| `pop2.net` | Two-player game: UDP session, rollback |
| `pop2.install` | Which files of the original are needed, finding and copying them; frame of the console tools |
| `pop2.graphicstool`, `pop2.soundtool` | The two tools |
| `pop2.text` | The program's own texts (`src/main/resources/pop2/text`; there also the German translation of the original's texts) |
| `pop2.tools` | Self test, script runner, debugging checks |

The start class is `pop2.fx.Launcher`.

## Notes in the source

- `01BA:1908` is an address in the original program (segment and offset at run time): the place whose behaviour the code
  reproduces. `0xB37C` is an address in its memory.
- "bug list point 49" is a fault of the original by its number in the project's list. The ones with a correction are shown
  by `--list-fixes`. Without corrections the logic behaves like the original, faults included
  (except points 15, 17, 40, 42, 51, 70, 75, 76, 77 and 78, which are always corrected: a storm or a fire rain that is
  free when the effect table gets full, big troops that die at once in water, lava or after a lightning or that a wall
  stops, the vents of a volcano, a divide error in the score, the check before a change of the land, a storm cloud blown
  off the map, and a walker or a creature in the former place of a dead hero, whom the original still takes for that
  hero).

## Code style

Google Java Style with 120 columns (see `.editorconfig`). One declaration per line; `final` wherever possible; fields
private with the least visible accessors, for inner classes too; methods that check something and return a boolean begin
with `is`; named constants instead of bare hexadecimal numbers; arithmetic or a method with a speaking name instead of
shifts and bit masks; speaking names. Debugging aids say so in their names.

## Design principles

KISS and YAGNI come first: the simplest solution that does what is needed now. Where another principle would make the code
more complicated, the simpler solution wins.

- SOLID: one reason to change per class; small interfaces made for their callers; an interface only where there is more than
  one implementation or where it removes a cycle.
- DRY: every piece of knowledge has one place. Code that only looks alike may stay separate, above all when it reproduces two
  different places of the original.
- Composition over inheritance.
- Tell, don't ask; Law of Demeter: no chains such as `a.getB().getC().doIt()`.
- Separation of concerns: game logic, drawing, controls, window, network and files stay apart.

Design patterns only where they solve a problem that exists.

## Releases

1. Set `version` in `build.gradle` and push the commit.
2. Publish a release on GitHub with the tag `v` + version, for example `v0.1.0`. The workflow `release.yml` then builds the
   program on Windows and adds `pop2-hd-VERSION-windows.zip`, which contains its own Java.

`gradlew packageZip` builds the same ZIP on your computer: `build/distributions`. It never contains files of the original.

## Checks

These need the original's files in the folder `game`:

```
java -cp build/classes/java/main pop2.tools.DebugStateCheck game 500 game/POPSAVE/NAME.GAM
java -cp build/classes/java/main pop2.tools.DebugNetCheck game game/POPSAVE/NAME.GAM 600 80 30 5
```

The first one tests that a saved state holds the whole game (copies of it must compute the same). The second one plays two
computers against each other through a relay with 80 ms delay, 30 ms variation and 5 % loss; it must end with
`check sums SAME`.

`DebugHashRun` writes a hash of the game's data after every tick. The same run before and after a change of the code must
give the same file (`--cmds=1`: with random commands of both deities):

```
java -cp build/classes/java/main pop2.logic.DebugHashRun game game/POPSAVE/NAME.GAM 3000 hashes.txt --cmds=1
```

`--script "tick 100; stats"` runs the game without a window; the commands are described in `pop2.tools.Script`.

## Packaging

`gradlew packageExe` calls `jpackage` of the JDK 21. Everything in the folder `packaging` goes into the program's folder.
A copy of Upscayl (folders `bin` and `models`) in `packaging/upscayl` is packed too; Git ignores that folder.
