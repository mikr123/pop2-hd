package pop2.fx;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import pop2.install.OriginalFiles;
import pop2.install.ProgramFolder;
import pop2.logic.Fixes;
import pop2.logic.GameTables;
import pop2.text.Text;

/**
 * The command line: which options are given and what they mean for the folder of the game, the language and the
 * corrections. The options themselves are listed at Pop2App.
 */
final class StartOptions {

  /**
   * The packed program's main folder, as the build makes it.
   */
  private static final String PROGRAM_FOLDER_NAME = "pop2-hd";

  /**
   * Cells of the developer view's close-up in each direction, unless --view-size is given.
   */
  private static final int DEVELOPER_CELLS = 12;

  private static final String SETTINGS_FILE = "PROTO.CFG";

  /**
   * The options followed by a value; everything else that does not begin with "--" is a save game.
   */
  private static final Set<String> VALUE_OPTIONS =
      Set.of(
          "--game-dir",
          "--host",
          "--join",
          "--deity",
          "--fix",
          "--nofix",
          "--highres-sound",
          "--highres",
          "--script",
          "--god",
          "--code",
          "--style",
          "--lang");

  private final List<String> args;
  private String save;
  private Integer level;
  private int viewSize = DEVELOPER_CELLS;

  private StartOptions(List<String> args) {
    this.args = args;
  }

  static StartOptions of(List<String> givenArgs) {
    final StartOptions options = new StartOptions(splitValues(givenArgs));
    options.findSaveAndLevel();
    return options;
  }

  /**
   * "--fix=26" -> "--fix", "26"; other arguments stay as they are.
   */
  private static List<String> splitValues(List<String> givenArgs) {
    final List<String> split = new ArrayList<>();
    for (final String argument : givenArgs) {
      final int equals = argument.indexOf('=');
      if (argument.startsWith("--") && equals > 2) {
        split.add(argument.substring(0, equals));
        split.add(argument.substring(equals + 1));
      } else {
        split.add(argument);
      }
    }
    return List.copyOf(split);
  }

  private void findSaveAndLevel() {
    for (int index = 0; index < args.size(); index++) {
      final String argument = args.get(index);
      if (VALUE_OPTIONS.contains(argument)) {
        index++;
      } else if (argument.equals("--view-size")) {
        viewSize = Integer.parseInt(args.get(++index));
      } else if (argument.equals("--level")) {
        level = Integer.parseInt(args.get(++index));
      } else if (argument.equals("--gam")) {
        save = args.get(++index);
      } else if (!argument.startsWith("--")) {
        save = argument;
      }
    }
  }

  boolean isGiven(String option) {
    return args.contains(option);
  }

  /**
   * Is this option the whole command line?
   */
  boolean isOnly(String option) {
    return args.equals(List.of(option));
  }

  /**
   * What follows the option; empty when the option or its value is missing.
   */
  String getValue(String option) {
    final int index = args.indexOf(option);
    return index >= 0 && index + 1 < args.size() ? args.get(index + 1) : "";
  }

  /**
   * The save game as given, or null.
   */
  String getSave() {
    return save;
  }

  /**
   * The level given with --level, or null.
   */
  Integer getLevel() {
    return level;
  }

  int getViewSize() {
    return viewSize;
  }

  /**
   * The program's extensions (edge scrolling, ...); off with --original.
   */
  boolean isExtended() {
    return !isGiven("--original");
  }

  /**
   * Does the program start with a two-player game (--host: offers one, --join: joins one)?
   */
  boolean isNetworkGame() {
    return isGiven("--host") || isGiven("--join");
  }

  /**
   * The graphics set given with --style, kept for the whole run; -1: that of the level.
   */
  int getFixedStyle() {
    final String style = getValue("--style");
    return style.isEmpty() ? -1 : Math.floorMod(Integer.parseInt(style), GameTables.WORLD_TYPES);
  }

  // -- the folder of the game ----------------------------------------------------------------------------------------

  /**
   * The main folder of the game with POP2.EXE and DATA: --game-dir, else the packed program's own folder (whether the
   * original's files are installed there or not yet); started from the project, a folder pop2-hd or one with the files,
   * in or above the working folder.
   */
  Path findGameDir() {
    final String given = getValue("--game-dir");
    if (!given.isEmpty()) {
      return Path.of(given).toAbsolutePath().normalize();
    }
    if (ProgramFolder.isPacked()) {
      return ProgramFolder.find();
    }
    for (final Path start : new Path[] {Path.of("").toAbsolutePath(), ProgramFolder.find()}) {
      for (Path folder = start; folder != null; folder = folder.getParent()) {
        for (final Path candidate : new Path[] {folder.resolve(PROGRAM_FOLDER_NAME), folder}) {
          if (OriginalFiles.isComplete(candidate)) {
            return candidate;
          }
        }
      }
    }
    throw new StartFailure(Text.get("console.gameDir"));
  }

  /**
   * The file that keeps the settings of the program.
   */
  static Path getSettingsFile(Path gameDir) {
    return gameDir.resolve(OriginalFiles.SAVED_GAMES).resolve(SETTINGS_FILE);
  }

  // -- the language --------------------------------------------------------------------------------------------------

  /**
   * The language given with --lang, or null.
   */
  Text.Language getLanguage() {
    return Text.Language.of(getValue("--lang"));
  }

  /**
   * The language of the program's texts: --lang de|en, else PROTO.CFG, else the system's; without a window English
   * unless --lang is given.
   */
  void applyLanguage(Path gameDir, boolean headless) {
    final Text.Language given = getLanguage();
    if (given != null) {
      Text.setLanguage(given);
    } else if (headless) {
      Text.setLanguage(Text.Language.EN);
    } else {
      final Text.Language saved = readLanguage(getSettingsFile(gameDir));
      Text.setLanguage(saved != null ? saved : Text.Language.ofSystem());
    }
  }

  /**
   * The language saved in PROTO.CFG (LANG=DE / EN), or null.
   */
  private static Text.Language readLanguage(Path settings) {
    try {
      for (final String line : Files.readAllLines(settings)) {
        if (line.strip().startsWith("LANG=")) {
          return Text.Language.of(line.strip().substring(5));
        }
      }
    } catch (IOException | RuntimeException failure) {
      // (no file: no language saved)
    }
    return null;
  }

  // -- the corrections -----------------------------------------------------------------------------------------------

  /**
   * Switches on the corrections the program uses unless started with --original (--fix / --nofix "46,52" or "all",
   * --all-fixes).
   */
  void applyFixes() {
    final Set<Integer> active = new TreeSet<>(isExtended() ? Fixes.getDefaultOn() : Set.of());
    if (isGiven("--all-fixes")) {
      active.addAll(Fixes.getMenuNumbers());
    }
    active.addAll(Fixes.parse(getValue("--fix")));
    active.removeAll(Fixes.parse(getValue("--nofix")));
    Fixes.setActive(active);
  }

  /**
   * Are corrections given on the command line? Then those of PROTO.CFG do not count.
   */
  boolean isFixesGiven() {
    return isGiven("--all-fixes") || !getValue("--fix").isEmpty() || !getValue("--nofix").isEmpty();
  }
}
