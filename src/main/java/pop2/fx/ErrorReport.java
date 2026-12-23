package pop2.fx;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import pop2.install.ProgramFolder;

/**
 * Reports an unexpected error at the start: writes it to a file and prints it. The packed program has no console, so
 * the user would otherwise see nothing at all.
 */
final class ErrorReport {

  /**
   * The file an error at the start is written into, in the program's folder.
   */
  private static final String ERROR_FILE = "pop2-hd_ERROR.txt";

  private ErrorReport() {
  }

  /**
   * Prints an unexpected error and writes it into a file in the program's folder.
   */
  static void write(Throwable failure) {
    final StringWriter trace = new StringWriter();
    failure.printStackTrace(new PrintWriter(trace));
    final String text = "pop2-hd - error:\n\n" + trace;
    try {
      Files.writeString(ProgramFolder.find().resolve(ERROR_FILE), text);
    } catch (IOException | RuntimeException ignored) {
      // (printed anyway)
    }
    System.err.println(text);
  }
}
