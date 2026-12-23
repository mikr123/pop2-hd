package pop2.fx;

import java.io.Serial;

/**
 * Thrown when the program cannot start for a reason the user can do something about, such as a missing folder: only the
 * message is printed.
 */
final class StartFailure extends RuntimeException {

  @Serial private static final long serialVersionUID = 1L;

  StartFailure(String message) {
    super(message);
  }
}
