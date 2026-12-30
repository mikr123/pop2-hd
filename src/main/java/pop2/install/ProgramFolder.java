package pop2.install;

import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * The folder the program lies in: the main folder of the packed program (pop2-hd.exe and the tools), which also holds
 * the files installed from the original, the hi-res pictures and the remastered sounds. Started from the project (not
 * packed) it is the folder of the jar or the classes.
 */
public final class ProgramFolder {

  /**
   * Set by the packed program's starter: the path of its exe.
   */
  private static final String PACKED_PROGRAM_PROPERTY = "jpackage.app-path";

  private static final String FIGURES_PROPERTY = "pop2.figures";
  private static final String FIGURES = "figures";

  private ProgramFolder() {
  }

  /**
   * Whether the program runs as pop2-hd.exe (or one of the tools' exes) with its own Java.
   */
  public static boolean isPacked() {
    return System.getProperty(PACKED_PROGRAM_PROPERTY) != null;
  }

  /**
   * Whether the program runs on Windows.
   */
  public static boolean isWindows() {
    return System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows");
  }

  /**
   * The folder "figures" of the packed program or the working folder, or the one that the system property pop2.figures
   * names: the models and pictures of the land in 3D. It need not exist.
   */
  public static Path findFigures() {
    final String given = System.getProperty(FIGURES_PROPERTY);
    if (given != null) {
      return Path.of(given).toAbsolutePath();
    }
    return isPacked() ? find().resolve(FIGURES) : Path.of(FIGURES).toAbsolutePath();
  }

  public static Path find() {
    final String packedProgram = System.getProperty(PACKED_PROGRAM_PROPERTY);
    if (packedProgram != null) {
      return Path.of(packedProgram).toAbsolutePath().getParent();
    }
    try {
      final Path location = Path.of(ProgramFolder.class.getProtectionDomain().getCodeSource().getLocation().toURI());
      return Files.isRegularFile(location) ? location.getParent() : location;
    } catch (URISyntaxException | RuntimeException failure) {
      return Path.of("").toAbsolutePath();
    }
  }
}
