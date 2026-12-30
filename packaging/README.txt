pop2-hd
=======

A re-implementation of Populous II (DOS) for Windows. You need your own copy of
the original game, for example the version from GOG. No file of the original is
part of this program.


Start
-----
Start pop2-hd.exe. At the first start it looks for the original on this
computer (you can also choose its folder) and copies the needed files from there
into this folder: POP2.EXE, DATA, SOUND and your saved games (POPSAVE).
The original is not changed and not needed afterwards.

This folder can be moved or copied. Java does not have to be installed.
Alt + Enter switches between full screen and window.


Better graphics: GraphicsUpscaler.exe
-------------------------------------
Enlarges all pictures of the original 4x with Upscayl (AI, runs on the graphics
card) and writes them to the folder "highres". The game uses them at its next
start (switch: HIGH RES in the game requester).

- Just start it; it does everything. It can take some hours. You can stop it at
  any time, the next start continues.
- It uses the copy of Upscayl in the folder "upscayl" or an installed Upscayl
  (free, https://upscayl.org).
- model-exceptions.txt names other models for single pictures.


Better sound: SoundRemaster.exe
-------------------------------
Improves the sounds of the original: less noise, the missing high frequencies,
clearer attacks. It writes them to the folder "highres_sound"; the game uses them
at its next start.

- Just start it; it takes some seconds and needs no other software.
- "SoundRemaster.exe --style soft" stays closer to the original.

Both tools list their options with --help, for example in a command prompt:
  GraphicsUpscaler.exe --help


Folders and files
-----------------
  POP2.EXE, DATA, SOUND     installed from the original
  POPSAVE                   saved games, your deity, settings (PROTO.CFG)
  highres, highres_sound    made by the two tools
  app, runtime, upscayl,
  figures                   parts of this program

If something goes wrong at the start, see pop2-hd_ERROR.txt in this folder.
"pop2-hd.exe --selftest" checks everything and writes SELFTEST.TXT.
"pop2-hd.exe --install FOLDER" installs the original's files without a window.


Licence
-------
Copyright 2026 mikr123. PolyForm Noncommercial License 1.0.0, see LICENSE.txt:
free for any noncommercial purpose, commercial use is not allowed. It does not
cover the German translation of the original's texts and the software listed in
THIRD-PARTY.txt.
