package pop2.ui;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import pop2.gfx.Picture;

/**
 * The requester DISK ERROR, which lies over the screen shown.
 */
final class DiskError {

  private static final String TEMPLATE = "diskerr";
  private static final int NONE = -1;

  private final Ui ui;

  /**
   * The DOS error code.
   */
  private int code = NONE;

  DiskError(Ui ui) {
    this.ui = ui;
  }

  void open(IOException failure, Path path) {
    code = getCode(failure, path);
  }

  void close() {
    code = NONE;
  }

  boolean isOpen() {
    return code != NONE;
  }

  void click(int x, int y) {
    if (ui.getRequester(TEMPLATE).getHotspot(x, y) != 0) {
      close();
    }
  }

  void draw(Picture picture) {
    ui.drawRequester(picture, ui.getRequester(TEMPLATE), Ui.Values.NONE.withFields(ui.getTexts().getDosError(code)));
  }

  /**
   * The DOS error code the original would get: 2 file not found, 3 path not found, 5 access denied, else 7.
   */
  private static int getCode(IOException failure, Path path) {
    if (failure instanceof NoSuchFileException) {
      return Files.isDirectory(path.getParent()) ? 2 : 3;
    }
    if (failure instanceof NotDirectoryException) {
      return 3;
    }
    if (failure instanceof AccessDeniedException) {
      return 5;
    }
    return 7;
  }
}
