package pop2.fx;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What the JavaFX that runs the program can do; the build uses version 21.
 */
final class JavaFxVersion {

  private static final int SMOOTHING_SWITCH_VERSION = 12;
  private static final int PIXEL_BUFFER_VERSION = 13;

  /**
   * The first number of the version (0: unknown).
   */
  private static final int VERSION = find();

  private JavaFxVersion() {
  }

  private static int find() {
    final String version = System.getProperty("javafx.runtime.version", "0");
    final Matcher number = Pattern.compile("^(\\d+)").matcher(version);
    return number.find() ? Integer.parseInt(number.group(1)) : 0;
  }

  /**
   * Can it draw images point by point (older ones always smooth)?
   */
  static boolean isSmoothingSwitchable() {
    return VERSION >= SMOOTHING_SWITCH_VERSION;
  }

  /**
   * Can it share a buffer with the graphics card?
   */
  static boolean isBufferShareable() {
    return VERSION >= PIXEL_BUFFER_VERSION;
  }
}
