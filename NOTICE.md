# Notices

## Licence

Copyright 2026 mikr123. The project's own code is under the PolyForm Noncommercial License 1.0.0, see
[LICENSE.md](LICENSE.md). It does not cover the original's graphics in some screenshots, the German translation of the
original's texts and the software of others, all listed below.

## Not included

This repository contains no files of Populous II and no pictures, sounds or English texts taken from them, except for
what the screenshots show (see the next section). Please do not add any, nor the files that `GraphicsUpscaler` and
`SoundRemaster` make from them: `.gitignore` leaves out the usual names (`POP2.EXE`, `DATA`, `SOUND`, `POPSAVE`,
`highres`, `highres_sound`). Short names of the game's menus and rules appear in the source code where the program
has to refer to them.

## Screenshots

The pictures `docs/screenshots/classic_*.jpg` show graphics of Populous II, enlarged by this project's tool. They are there
only to show what the program looks like. The rights in these graphics belong to their owners. The project's licence does
not cover these pictures: it gives you no right to use them or pass them on.

The other screenshots show the land, figures, buildings, effects and symbols of this project; the last section says where
they come from. The menus in them contain short names from the original.

## German translation of the original's texts

`src/main/resources/pop2/text/original_de.properties` and `requesters_de.txt` hold an unofficial German translation of
the help texts, the stories of the gods and the menus of Populous II. The rights in the original texts belong to their
owners. The project's licence does not cover these two files: it gives you no right to use them or pass them on. Without
them the program works too: it then shows the original's English texts from `POP2.EXE`.

## Software used by the build and the program

- **Gradle Wrapper** (`gradlew`, `gradlew.bat`, `gradle/wrapper`), Apache License 2.0.
- **OpenJDK 21** and **JavaFX 21**, GPL version 2 with the Classpath Exception. They are downloaded for the build and are
  part of the packaged Windows program.
- **Upscayl** (https://github.com/upscayl), GNU AGPL version 3. `GraphicsUpscaler` starts its program `upscayl-bin` as a
  separate process. It is not part of this repository.
- **jMonkeyEngine 3.10** (https://jmonkeyengine.org), New BSD License (3 clauses), draws the land in 3D. With it come
  **LWJGL 3** and **angle-natives** (ANGLE), BSD 3-Clause License; **SDL 3**, zlib License; **jemalloc**, BSD 2-Clause
  License; **lwjgl3-awt**, **drako**, **native-directories** and **image-webp-decoder**, MIT License; **Gson** and
  **Error Prone annotations**, Apache License 2.0; **stb-image**, Unlicense. They are downloaded for the build and are
  part of the packaged Windows program.
- **Quaternius** Universal Base Characters, Modular Character Outfits and Universal Animation Library
  (https://quaternius.com), CC0 1.0: bodies, hair, parts of the clothes and movements of the walkers, heroes and
  creatures in the folder `figures`.
- **MakeHuman** base mesh (http://www.makehumancommunity.org), CC0 1.0: the bodies of some figures and of
  the award statues in the folder `figures`.
  Everything else in the folder, the buildings and the pictures of the menus among it, was made for this project.
