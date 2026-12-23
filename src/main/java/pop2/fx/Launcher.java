package pop2.fx;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import pop2.install.OriginalFiles;
import pop2.install.OriginalFinder;
import pop2.logic.Fixes;
import pop2.text.Text;
import pop2.tools.Script;
import pop2.tools.SelfTest;
import pop2.ui.App;

/**
 * Where the program starts. A class of its own that does not extend Application, because only then does JavaFX run from
 * the class path without a module path. Also handles the options that need no window, such as --selftest.
 */
public final class Launcher {

  private static final String INSTALL_OPTION = "--install";

  private Launcher() {
  }

  /**
   * --selftest; --install (the original's files, without a window); --script (without a window); otherwise the window.
   */
  public static void main(String[] args) {
    try {
      start(args);
    } catch (Exception | Error failure) {
      for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
        if (cause instanceof StartFailure) { // (expected: its message is enough)
          System.err.println(cause.getMessage());
          System.exit(1);
        }
      }
      ErrorReport.write(failure);
      System.exit(1);
    }
  }

  /**
   * --install [FOLDER]: copies the original's files from the folder (else from the original found on this computer)
   * into the game's folder.
   */
  private static void install(StartOptions options) throws IOException {
    final Path target = options.findGameDir();
    final String folder = options.getValue(INSTALL_OPTION);
    final boolean isGiven = !folder.isEmpty() && !folder.startsWith("--");
    final Path original = isGiven ? Path.of(folder).toAbsolutePath().normalize() : OriginalFinder.find(target);
    if (original == null || !OriginalFiles.isComplete(original)) {
      throw new StartFailure(
          original == null
              ? "The original Populous II was not found: --install FOLDER"
              : original + " is not the original Populous II, missing: " + OriginalFiles.getMissing(original));
    }
    OriginalFiles.install(original, target, System.out::println);
    System.out.println("Installed in " + target);
  }

  private static void start(String[] args) throws IOException {
    final StartOptions options = StartOptions.of(List.of(args));
    if (options.isOnly("--selftest")) {
      System.exit(SelfTest.run(options.findGameDir()));
    } else if (options.isGiven(INSTALL_OPTION)) {
      install(options);
    } else if (options.isGiven("--list-fixes")) {
      listFixes(options);
    } else if (!options.getValue("--script").isEmpty()) {
      final App app = new AppBuilder(options, true).build();
      Script.run(app, options.findGameDir(), options.getValue("--script"));
    } else {
      Pop2App.main(args);
    }
  }

  /**
   * The corrections as the options set them, in the language given, else the system's.
   */
  private static void listFixes(StartOptions options) {
    options.applyFixes();
    final Text.Language given = options.getLanguage();
    Text.setLanguage(given != null ? given : Text.Language.ofSystem());
    System.out.println(Fixes.describe());
  }
}
