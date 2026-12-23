# Notices

## Licence

Copyright 2026 mikr123. The project's own code is under the PolyForm Noncommercial License 1.0.0, see
[LICENSE.md](LICENSE.md). It does not cover the German translation of the original's texts and the software of others,
both listed below.

## Not included

This repository contains no files of Populous II and no pictures, sounds or English texts taken from them. Please do
not add any: `.gitignore` leaves out the usual names (`POP2.EXE`, `DATA`, `SOUND`, `POPSAVE`, `highres`,
`highres_sound`). Short names of the game's menus and rules appear in the source code where the program has to refer
to them.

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
