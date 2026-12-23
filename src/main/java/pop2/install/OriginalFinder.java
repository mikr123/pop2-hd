package pop2.install;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.DirectoryStream;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.TimeUnit;

/**
 * Looks for the main folder of the original Populous II: in the folders above and beside the program, where GOG has
 * installed it (the registry) and in the usual folders for games.
 */
public final class OriginalFinder {

  private static final String GOG_REGISTRY_KEY = "HKLM\\SOFTWARE\\WOW6432Node\\GOG.com\\Games";

  /**
   * How reg.exe writes a text value: name, type, value.
   */
  private static final String REGISTRY_TEXT_TYPE = "REG_SZ";

  private static final int REGISTRY_TIMEOUT_SECONDS = 10;

  /**
   * Folders with games, below every drive.
   */
  private static final String[] GAME_FOLDERS = {
    "GOG Games",
    "Games",
    "Spiele",
    "Program Files (x86)\\GOG Galaxy\\Games",
    "Program Files\\GOG Galaxy\\Games",
    "Program Files (x86)\\GOG.com",
    "Program Files (x86)",
    "Program Files"
  };

  private OriginalFinder() {
  }

  /**
   * The first complete original that is not the program's own folder; null when there is none.
   */
  public static Path find(Path programDir) {
    for (final Path folder : getCandidates(programDir)) {
      if (!folder.equals(programDir) && OriginalFiles.isComplete(folder)) {
        return folder;
      }
    }
    return null;
  }

  private static Set<Path> getCandidates(Path programDir) {
    final Set<Path> candidates = new LinkedHashSet<>();
    final Path parent = programDir.getParent();
    for (Path folder = parent; folder != null; folder = folder.getParent()) {
      candidates.add(folder);
    }
    if (parent != null) {
      addPopulousFolders(candidates, parent);
    }
    if (ProgramFolder.isWindows()) {
      candidates.addAll(readGogFolders());
      for (final Path drive : FileSystems.getDefault().getRootDirectories()) {
        addPopulousFolders(candidates, drive);
        for (final String gameFolder : GAME_FOLDERS) {
          addPopulousFolders(candidates, drive.resolve(gameFolder));
        }
      }
    }
    return candidates;
  }

  /**
   * Adds the folder's sub-folders whose name begins with "pop" (Populous 2, POP2, ...).
   */
  private static void addPopulousFolders(Set<Path> candidates, Path folder) {
    if (!Files.isDirectory(folder)) {
      return;
    }
    try (DirectoryStream<Path> children =
        Files.newDirectoryStream(
            folder, child -> child.getFileName().toString().toLowerCase(Locale.ROOT).startsWith("pop"))) {
      children.forEach(candidates::add);
    } catch (IOException | RuntimeException failure) {
      // (a folder that may not be read: nothing found there)
    }
  }

  /**
   * The folders of all games installed by GOG.
   */
  private static List<Path> readGogFolders() {
    final List<Path> folders = new ArrayList<>();
    try {
      final Process process =
          new ProcessBuilder("reg", "query", GOG_REGISTRY_KEY, "/s", "/v", "path").redirectErrorStream(true).start();
      process.getOutputStream().close();
      final String output = new String(process.getInputStream().readAllBytes(), Charset.defaultCharset());
      process.waitFor(REGISTRY_TIMEOUT_SECONDS, TimeUnit.SECONDS);
      for (final String line : output.split("\\R")) {
        final int type = line.indexOf(REGISTRY_TEXT_TYPE);
        if (type >= 0) {
          folders.add(Path.of(line.substring(type + REGISTRY_TEXT_TYPE.length()).strip()));
        }
      }
    } catch (IOException | RuntimeException failure) {
      // (no registry: the other places remain)
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
    }
    return folders;
  }
}
