# Playing

## Controls

The mouse and the keys work as in the original.

| Input | Effect |
|---|---|
| Element and effect icons | Choose an element / an effect; heroes and Armageddon act at once. Right button on a hero: go to the next hero |
| Left button on the land | Use the chosen tool: raise land, place the effect, query ("?") |
| Held button moved over the land, with DRAG LAND | Levels the land: every corner the mouse passes comes to the height of the one it started on, with the rules and the mana of single clicks |
| Right button on the land | Lower land; end the storm cloud; remove a road; back to raise / lower |
| Storm cloud | Follows the mouse; hold the left button for lightning, release it to end the cloud |
| Overview map and its edge | Left: move the view one step there. Right: go there; drag to follow |
| Buttons | Query, behaviour of the people, papal magnet (right button: to the leader) |
| Right button on the colosseum (held) | The view follows the figure in the colosseum |
| F1 - F6, 1 - 5 | Element, effect |
| S, J, F, G, / | Settle, join, fight, go to the magnet, query |
| Arrow keys, Home, Page Up, End, Page Down, mouse at the window's edge | Move the view |
| - / = | Game speed |
| F10, Space | Pause |
| + / - on the numeric pad | PC speed |
| R or the globe | Game requester |
| F7 | Full-screen layout of the original on / off |
| F11, F12 | Deity screen, game options |
| H + click on an effect | Help for the effect |
| Alt + Enter | Full screen / window |
| Esc | Close a screen; in the main menu: end the program |

The game requester also holds the program's own switches: view size, smooth animations, tooltips, corrections, bloom,
hi-res pictures, GPU drawing, frame rate, look of the land (classic, 3D natural, 3D layers, 3D flat layers), dragging
the land (only in 3D) and language. They are kept in `POPSAVE/PROTO.CFG`.
The painted menus and symbols are shown with the land in 3D or with hi-res pictures; without both, everything looks as in
the original.

## Options

| Option | Meaning |
|---|---|
| `NAME.GAM` | Load a saved game (from `POPSAVE`) |
| `--level N` | Start conquest level N |
| `--custom` | Start a custom game |
| `--window` | Window instead of full screen |
| `--lang en` / `--lang de` | Language of the program's texts |
| `--game-dir FOLDER` | Folder with the original's files |
| `--install [FOLDER]` | Install the original's files, without a window |
| `--original` | As the original: no extensions, no corrections |
| `--fix 46,52`, `--nofix 39`, `--all-fixes` | Choose corrections of the original's faults |
| `--list-fixes` | List the corrections and end |
| `--no-highres`, `--no-highres-sound` | The original's graphics / sounds |
| `--no-3d` | The original's blocks instead of the land in 3D; its engine is not started |
| `--no-bloom`, `--no-smooth`, `--no-tooltips`, `--nosound` | Switch extensions off |
| `--selftest` | Check the installation, write `SELFTEST.TXT` |

A saved game or a level given on the command line starts in the developer view; `--original-screen` or Tab switches to the
game's own screen.

## Two-player game

Choose TWO PLAYER GAME in the main menu. One player offers the game, the other one joins with the address shown there. The
default is UDP port 23232; across the Internet the offering player has to forward this port. Or with options:

```
pop2-hd.exe --host 23232              offer a game (--deity 2: play the second deity)
pop2-hd.exe --join 192.168.1.20:23232 join it
```

Both computers need the same version. Only commands are transmitted; both compute the same game and compare check sums. If
a command arrives late, the game goes back and computes the ticks again.
