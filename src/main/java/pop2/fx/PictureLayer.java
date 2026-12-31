package pop2.fx;

import java.util.List;
import javafx.beans.value.ObservableDoubleValue;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import pop2.gfx.DrawCommand;
import pop2.gfx.Picture;
import pop2.ui.OriginalScreen;
import pop2.ui.ScreenPoint;
import pop2.ui.SurfaceSize;

/**
 * One of the two pictures that lie over each other in the window: the game screen (bigger with VIEW LARGE / MAXIMUM),
 * or the 640 x 400 screen with the requesters and menus. It is scaled into the window keeping its proportions. With GPU
 * ACCELERATED the graphics card draws it on a canvas; else it is drawn here and shown as an image.
 */
final class PictureLayer {

  private static final boolean SHARED_BUFFERS = JavaFxVersion.isBufferShareable();

  private final ImageView view = new ImageView();

  /**
   * GPU ACCELERATED: lies over the image, which then only gives the place.
   */
  private final Canvas canvas = new Canvas();

  private final GpuRenderer renderer;
  private final FrameUpload upload = new FrameUpload();

  /**
   * What was shown last: an unchanged picture is not drawn anew.
   */
  private final ShownPicture shown = new ShownPicture();

  /**
   * The image without a shared buffer.
   */
  private WritableImage image = new WritableImage(OriginalScreen.WIDTH, OriginalScreen.HEIGHT);

  /**
   * The renderer keeps the pictures it has loaded, so all layers use the same one.
   */
  PictureLayer(GpuRenderer renderer) {
    this.renderer = renderer;
    view.setImage(image);
    view.setPreserveRatio(true);
    view.setSmooth(false); // (the original's pixels, scaled on the graphics card)
    view.setMouseTransparent(true);
    canvas.setMouseTransparent(true);
    canvas.setVisible(false); // (until a picture is drawn on it)
  }

  /**
   * The image and the canvas over it, to put into the window.
   */
  List<Node> getNodes() {
    return List.of(view, canvas);
  }

  /**
   * As large as this place allows.
   */
  void fitInto(ObservableDoubleValue width, ObservableDoubleValue height) {
    view.fitWidthProperty().bind(width);
    view.fitHeightProperty().bind(height);
  }

  // -- the mouse on the picture --------------------------------------------------------------------------------------

  /**
   * The point of the picture, which has this many points, under a point of the window.
   */
  ScreenPoint toPicturePoint(double sceneX, double sceneY, SurfaceSize size) {
    final Point2D local = view.sceneToLocal(sceneX, sceneY);
    final Bounds bounds = view.getBoundsInLocal();
    return new ScreenPoint(
        (int) Math.floor(local.getX() * size.width() / Math.max(1, bounds.getWidth())),
        (int) Math.floor(local.getY() * size.height() / Math.max(1, bounds.getHeight())));
  }

  /**
   * Where the picture lies in the window.
   */
  Bounds getShownArea() {
    return view.localToScene(view.getBoundsInLocal());
  }

  double getShownWidth() {
    return view.getBoundsInLocal().getWidth();
  }

  // -- drawing -------------------------------------------------------------------------------------------------------

  /**
   * Draws a picture noted for the bands now (on all cores), so that the time to draw counts it; one that would look
   * exactly as the one drawn last is left as it is.
   */
  void drawNoted(Picture picture) {
    if (picture == null || !picture.isRecorded()) {
      shown.forget(); // (drawn at once: nothing to compare)
      return;
    }
    if (picture.isNotedForGpu()) {
      return; // (compared when shown)
    }
    final boolean same = shown.isSameHere(picture);
    final List<DrawCommand> notes = ShownPicture.copyNotes(picture);
    if (same) {
      picture.keepWithoutDrawing();
    } else {
      picture.getPixels();
    }
    shown.rememberHere(picture, notes, same);
  }

  /**
   * Shows the picture, or nothing for null; true when it was drawn anew. A picture that looks exactly as the one shown
   * is left as it is.
   *
   * @param outputScale points of the screen per point of the window (Windows scaling)
   */
  boolean show(Picture picture, double outputScale) {
    if (picture == null) {
      view.setVisible(false);
      canvas.setVisible(false);
      shown.forget();
      return false;
    }
    view.setSmooth(picture.isHighRes()); // (hi-res pictures: the inner picture, shrunk smoothly onto the screen)
    view.setVisible(true);
    return picture.isNotedForGpu() ? showOnCanvas(picture, outputScale) : showImage(picture);
  }

  private boolean showOnCanvas(Picture picture, double outputScale) {
    if (SHARED_BUFFERS) {
      view.setImage(upload.getSized(picture.getInnerWidth(), picture.getInnerHeight()));
    } else {
      useOwnImage(picture);
    }
    view.setOpacity(0);
    final double width = view.getLayoutBounds().getWidth();
    final double height = view.getLayoutBounds().getHeight();
    canvas.setVisible(true);
    if (shown.isSameOnCanvas(picture, width, height, outputScale)) {
      return false;
    }
    canvas.setWidth(width);
    canvas.setHeight(height);
    renderer.draw(canvas, picture, outputScale);
    shown.rememberOnCanvas(picture, width, height, outputScale);
    return true;
  }

  private boolean showImage(Picture picture) {
    canvas.setVisible(false);
    view.setOpacity(1);
    if (SHARED_BUFFERS) {
      if (shown.isKept()) {
        return false; // (the shared buffer still holds this picture)
      }
      // (only the rows that changed go to the graphics card, made ready on all cores; JavaFX's own conversion of the
      // whole picture took most of the time without GPU ACCELERATED)
      view.setImage(upload.show(picture));
      return true;
    }
    useOwnImage(picture);
    final int width = picture.getInnerWidth();
    final int height = picture.getInnerHeight();
    image
        .getPixelWriter()
        .setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), picture.getPixels(), 0, width);
    return true;
  }

  /**
   * Without shared buffers: the layer's own image in the picture's size.
   */
  private void useOwnImage(Picture picture) {
    final int width = picture.getInnerWidth();
    final int height = picture.getInnerHeight();
    if (image.getWidth() != width || image.getHeight() != height) {
      image = new WritableImage(width, height);
    }
    view.setImage(image);
  }
}
