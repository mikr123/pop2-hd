# Land in 3D

Draws the land, the sea and what stands on them with jMonkeyEngine 3.10.0, seen from the original's fixed angle. Menus,
panel and pointer stay with the game. The rules know nothing of it: a click always means the heights of `pop2.logic`,
the picture follows them within about half a second, with running sand.

## Way of a picture

1. `GameScreen` collects a `LandScene`: heights, tiles, the things the engine has a model of
   (`LandEngine.isModelled`) and the pictures of all others, with the places where they stand.
2. `LandLayer` hands it to the engine (`LandEngine.show`) while it draws the window, and gets the latest finished
   picture, usually the one of the scene before.
3. `SceneRenderer` draws on a thread of its own into a picture in memory, which JavaFX shows without a copy.

As long as the engine is not ready, or if it fails, the game shows the original's blocks.

The land has three looks (`LandLook`): the natural one, and two made of level layers with upright edges. In one of these
a level is as high as in the original and has three layers, in the other it is a third as high and has one. Models and
effects are the same in all of them.

| Class | Task |
|---|---|
| `JmeLandEngine`, `SceneExchange` | Start and end of the engine, scenes and pictures between the two threads |
| `SceneRenderer`, `SceneCamera` | Draws a scene; the original's view as a camera |
| `LandSurface`, `Roughness` | Heights and sand on their way to the state of the game; crooked coasts and small bumps |
| `LandMesh`, `PieceShape`, `CutWalls` | Land and sea as triangles, piece by piece; the earth where the close-up cuts the land |
| `GroundMesh`, `SmoothGround`, `LayeredGround`, `CornerValues` | The triangles of a piece in the natural and in the layered looks |
| `Layers`, `LayerLook` | How heights become layers; their colours in the four landscapes |
| `Population`, `Track`, `Pose` | Which model stands where; how people walk, turn, fight and fall |
| `BuildingModels`, `PeopleModels`, `TreeModels`, `EmblemModels` | The models, put together in code by `MeshBuilder` |
| `WalkerModels`, `FootShades` | Walkers from model files with a skeleton (`Joints.glsllib`); the dark spot under people |
| `InstanceGroup` | One mesh drawn many times, each with 16 numbers of its own (`Pose.glsllib` says which) |
| `Weather`, `Lightning`, `Fires` | Storm clouds, strokes, rain, fire and smoke; their light on everything else |
| `HouseModels` | Settlements, ruins and the city wall from model files |
| `Figures`, `PicturePlacing`, `Atlas` | The original's pictures of all things without a model, upright in the land |
| `CellTexture` | Special ground (fields, swamp, lava, ...) from the original's blocks |
| `Paths` | Paths to the doors and gates of the settlements, worn earth around them |
| `WorldLook`, `LandColours` | What the four landscapes look like, also their damaged ground; colours, taken from the original's pictures at run time |
| `NoiseTexture` | Random values for the patterns in the shaders |
| `SandGrains` | Rolling grains and dust |
| `CornerArea`, `Frame`, `SceneJob` | A part of the land; the part of the window it takes up; a scene ready to be drawn |
| `ModelsFirst`, `TransparentOrder`, `SeeThrough` | In which order things are drawn, and how the see-through ones get into the picture |
| `Blend`, `Scatter`, `Chance` | Values between two others; random values that stay the same for a cell or number, or for a seed |
| `Plants`, `PlantModels`, `TreeGrowth`, `TreeSpecies` | What grows on free land and beside houses; how a tree of each landscape is built |
| `Roads`, `Marshes`, `MarshModels`, `Fonts`, `FontModels` | Paved roads, swamps and baptismal fonts |
| `Overgrowth`, `FlowerModels`, `MushroomModels` | Flowers and the fungus |
| `Captives`, `TendrilModels`, `TrapModels` | People whom the fungus catches, and what it catches them with |
| `Rocks`, `RockModels`, `Faults` | Rocks that break through the ground; the cracks of earthquakes |
| `VolcanicGround`, `GroundMap`, `CraterSearch`, `Crater`, `Crags`, `Eruptions`, `Meteors` | Rock and lava, their shape, what a volcano throws up, the rain of fire |
| `Reefs`, `BasaltColumns` | Basalt in the sea |
| `FireColumns`, `FireBursts`, `FireBeams`, `ScorchedGround` | Columns and bursts of fire, and the ground they leave behind |
| `TidalWaves`, `BreakerMesh`, `WaveTrail`, `Flotsam`, `DebrisModels` | Tidal waves, their foam and what they carry along |
| `Whirlpools`, `Whirlwinds`, `Winds`, `Strikes` | Whirlpools, whirlwinds, gusts; where lightning struck |
| `Plagues`, `VultureModel` | The fog of the plague and the vulture above it |
| `PapalMagnets`, `Duels` | The papal magnets; fights in their cloud |

## Model files

`WalkerModels` looks for glTF files in the folder `figures` of the working folder, or of the packed program
(`packageExe` copies them there); `-Dpop2.figures=FOLDER` names another one:
`walker0_blue_near.glb`, `walker0_blue_far.glb`, `walker0_red_near.glb`, `walker0_red_far.glb`. The number is the
graphics class (0 to 7); a class without files looks like class 0, class 4 (the second blond man) like class 3. The
present figures leave out 4 and 7. Heroes have `hero_perseus_blue_near.glb` and so on.
Neutral creatures have no colour: `creature_plants_trees_near.glb`, named after `NeutralType`; without both files the
original's picture is shown. A file has one mesh with one picture, a skeleton with the joints `footL` and `footR` (how
far they step sets the pace) and the movements `Stand`, `Walk`, `Fight`, `Cheer`, `Panic` and `Fall`; the figure looks
towards z and is one length high. Without the folder the walkers of `PeopleModels` are shown. The folder is part of the
repository, so only models whose licence allows it belong there. The present walkers are based on bodies, hair, clothes
and movements by Quaternius (CC0 1.0), the bodies of most heroes and creatures on the base mesh of MakeHuman (CC0 1.0).
The rest and all buildings were made for this project.

`HouseModels` looks in the same folder for buildings: `house3_near.glb` and `house3_far.glb` (or with `_blue` and `_red`
before `_near`) for the settlement of size 3, `ring10_...` for what stands on the 8 cells around a settlement from size
10 on (up to the next ring: 13, 14, 18), `ruin0_...`, `ruin5_...` and so on for the ruins (`HouseModels.RUINS` tells
which size has which) and `wall_tower`, `wall_straight`, `wall_gate`, `wall_stub`, `wall_rubble` for the city wall. One
cell is one length wide, the front looks towards z. A file has a mesh `cell0` to `cell8` for each cell of the 3 x 3 it
covers, relative to the middle of that cell; the settlement itself is `cell4`. The paths to doors and gates are no part
of the models: `Paths` draws them on the ground, so a model with another door needs another plan there. What has no file
is shown with `BuildingModels` or the original's picture.

## Notes on jMonkeyEngine 3.10.0

- On Windows it draws through ANGLE (OpenGL ES 3 on Direct3D 11) by default, so shaders must offer `GLSL300` besides
  `GLSL150`.
- `GammaCorrectionFilter` lacks its material file (`Common/MatDefs/Post/GammaCorrection.j3md`); `ScreenColours`
  replaces it.
- `FilterPostProcessor` keeps the output it was first given; another size needs a new one.
- In a loop with an exit the shaders must name the size of the texture (`textureLod`), or ANGLE reads nothing useful.
- The shadow filter works with a parallel projection.
