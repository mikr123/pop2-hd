package pop2.fx;

import javafx.scene.Cursor;
import javafx.scene.ImageCursor;
import javafx.scene.Node;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import pop2.gfx.Picture;
import pop2.ui.App;

/**
 * The game's pointer as the system's mouse pointer: as large as it would appear in the picture, its top left corner at
 * the mouse.
 */
final class PointerCursor {

  private final App app;

  /**
   * What it was made from last; made anew only when that changes.
   */
  private Picture lastPicture;

  private double lastScale;
  private boolean lastHighRes;

  PointerCursor(App app) {
    this.app = app;
  }

  /**
   * Gives the node the pointer that the game shows now; scale: how large a point of the picture appears in the window.
   */
  void update(Node node, double scale) {
    final Picture picture = app.getPointerPicture();
    final boolean highRes = app.isHighResShown();
    if (picture == lastPicture && scale == lastScale && highRes == lastHighRes) {
      return;
    }
    lastPicture = picture;
    lastScale = scale;
    lastHighRes = highRes;
    node.setCursor(picture == null ? Cursor.DEFAULT : createCursor(picture, scale));
  }

  /**
   * Gives the node another pointer (null: the system's) instead of the game's.
   */
  void replace(Node node, Cursor cursor) {
    lastPicture = null;
    node.setCursor(cursor);
  }

  private Cursor createCursor(Picture picture, double scale) {
    final int width = Math.max(1, (int) Math.round(picture.getWidth() * scale));
    final int height = Math.max(1, (int) Math.round(picture.getHeight() * scale));
    final WritableImage image = new WritableImage(width, height);
    final int[] pixels = app.getScaledPixels(picture, width, height);
    image.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
    return new ImageCursor(image, 0, 0);
  }
}
