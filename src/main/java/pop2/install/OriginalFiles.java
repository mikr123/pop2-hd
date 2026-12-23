package pop2.install;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * The files of the original (DOS) Populous II the program needs, and their installation: they are copied from the main
 * folder of the original into the program's own main folder with the same names and sub-folders (POP2.EXE, DATA,
 * SOUND); saved games and the saved deity (POPSAVE) come along unless files of the same name are there already. Nothing
 * in the original's folder is changed.
 */
public final class OriginalFiles {

  private static final String PROGRAM = "POP2.EXE";

  /**
   * The folder of the saved games, the saved deity and the program's settings.
   */
  public static final String SAVED_GAMES = "POPSAVE";

  private static final String DATA = "DATA";
  private static final String SOUND = "SOUND";
  private static final int WORLDS = 4;

  /**
   * The POP2.EXE (version of the GOG release) whose tables and texts the program reads.
   */
  private static final String KNOWN_PROGRAM_SHA256 = "7fd6a0a5c565ec41908587663a225d4319b3c5474ef5151d7c286b5213f929c7";

  /**
   * DATA: files there is one of.
   */
  private static final String[] DATA_FILES = {
    "CONQUEST.DAT",
    "HBARS.DAT",
    "HELEMENT.DAT",
    "HFONT.DAT",
    "HFRAME.ANI",
    "HPANEL.DAT",
    "HQAZ.DAT",
    "HSEQ.ANI",
    "MAWARDS.DAT",
    "MHANDS.DAT",
    "MJUDGE.DAT",
    "MTITLE.DAT",
    "MTITLE.PAL"
  };

  /**
   * DATA: pictures (.DAT) with a table (.TAB).
   */
  private static final String[] DATA_WITH_TABLE = {
    "EMSFACES", "EMSICON1", "EMSICONS", "HPOINTER", "MEMSFACE", "MPOINTER"
  };

  private OriginalFiles() {
  }

  /**
   * The needed files, as paths below the main folder.
   */
  private static List<Path> getNeeded() {
    final List<Path> files = new ArrayList<>();
    files.add(Path.of(PROGRAM));
    for (final String name : DATA_FILES) {
      files.add(Path.of(DATA, name));
    }
    for (final String name : DATA_WITH_TABLE) {
      files.add(Path.of(DATA, name + ".DAT"));
      files.add(Path.of(DATA, name + ".TAB"));
    }
    for (int world = 0; world < WORLDS; world++) {
      files.add(Path.of(DATA, "HQAZ0" + world + ".PAL"));
      files.add(Path.of(DATA, "LAND" + world + ".DAT"));
      for (final String name : new String[] {"EMSCBLK", "EMSSPR-"}) {
        files.add(Path.of(DATA, name + world + ".DAT"));
        files.add(Path.of(DATA, name + world + ".TAB"));
      }
    }
    files.add(Path.of(SOUND, "SB.BIN"));
    return files;
  }

  /**
   * The needed files the folder does not have.
   */
  public static List<Path> getMissing(Path folder) {
    final List<Path> missing = new ArrayList<>();
    for (final Path file : getNeeded()) {
      if (!Files.isRegularFile(folder.resolve(file))) {
        missing.add(file);
      }
    }
    return missing;
  }

  public static boolean isComplete(Path folder) {
    return getMissing(folder).isEmpty();
  }

  /**
   * Whether the folder's POP2.EXE is the version the program was made for.
   */
  public static boolean isKnownVersion(Path folder) throws IOException {
    try {
      final byte[] digest = MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(folder.resolve(PROGRAM)));
      return HexFormat.of().formatHex(digest).equals(KNOWN_PROGRAM_SHA256);
    } catch (NoSuchAlgorithmException impossible) {
      throw new IllegalStateException(impossible); // (every Java has SHA-256)
    }
  }

  /**
   * Copies the needed files, the saved games and the saved deity from the original's main folder. progress gets a line
   * per file.
   */
  public static void install(Path original, Path target, Consumer<String> progress) throws IOException {
    final List<Path> missing = getMissing(original);
    if (!missing.isEmpty()) {
      throw new IOException(original + ": " + missing);
    }
    for (final Path file : getNeeded()) {
      copy(original.resolve(file), target.resolve(file));
      progress.accept(file.toString());
    }
    Files.createDirectories(target.resolve(SAVED_GAMES));
    for (final Path file : findSavedGames(original.resolve(SAVED_GAMES))) {
      final Path copy = target.resolve(SAVED_GAMES).resolve(file.getFileName().toString());
      if (!Files.exists(copy)) {
        copy(file, copy);
        progress.accept(Path.of(SAVED_GAMES, file.getFileName().toString()).toString());
      }
    }
  }

  private static List<Path> findSavedGames(Path folder) throws IOException {
    if (!Files.isDirectory(folder)) {
      return List.of();
    }
    try (var files = Files.list(folder)) {
      return files.filter(OriginalFiles::isSavedGame).sorted().toList();
    }
  }

  private static boolean isSavedGame(Path file) {
    final String name = file.getFileName().toString().toUpperCase(Locale.ROOT);
    return Files.isRegularFile(file) && (name.endsWith(".GAM") || name.endsWith(".GOD"));
  }

  /**
   * Copies by way of a temporary file, so that an interrupted copy never looks complete. (The original's attributes
   * stay behind: a file from a CD would be read-only.)
   */
  private static void copy(Path from, Path to) throws IOException {
    Files.createDirectories(to.getParent());
    final Path unfinished = to.resolveSibling(to.getFileName() + ".part");
    Files.copy(from, unfinished, StandardCopyOption.REPLACE_EXISTING);
    Files.move(unfinished, to, StandardCopyOption.REPLACE_EXISTING);
  }
}
