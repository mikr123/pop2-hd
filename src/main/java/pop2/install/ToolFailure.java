package pop2.install;

import java.io.Serial;

/**
 * Thrown when a tool cannot go on for a reason the user can understand, such as a missing file: only the message is
 * shown, without a stack trace.
 */
public final class ToolFailure extends RuntimeException {

  @Serial private static final long serialVersionUID = 1L;

  public ToolFailure(String message) {
    super(message);
  }
}
