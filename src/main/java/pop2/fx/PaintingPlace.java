package pop2.fx;

import javafx.geometry.Rectangle2D;

/**
 * Where a painting that fills the window lies in it.
 *
 * @param scale points of the window per point of the painting
 * @param left where the painting begins in the window
 * @param top the same from above
 */
record PaintingPlace(double scale, double left, double top) {

  /**
   * As large as fills the window; smaller only if something that is needed would be cut off.
   *
   * @param width of the window
   * @param height of the window
   * @param paintingWidth of the painting
   * @param paintingHeight of the painting
   * @param needed the part of the painting that has to be seen
   */
  static PaintingPlace find(
      double width, double height, double paintingWidth, double paintingHeight, Rectangle2D needed) {
    final double largest = Math.min(width / needed.getWidth(), height / needed.getHeight());
    final double scale = Math.min(Math.max(width / paintingWidth, height / paintingHeight), largest);
    return new PaintingPlace(
        scale,
        place(width, paintingWidth * scale, needed.getMinX() * scale, needed.getMaxX() * scale),
        place(height, paintingHeight * scale, needed.getMinY() * scale, needed.getMaxY() * scale));
  }

  /**
   * Where something of this size begins: in the middle, but what lies between from and to stays in the window.
   */
  private static double place(double window, double size, double from, double to) {
    final double middle = (window - size) / 2;
    return size <= window ? middle : Math.max(-from, Math.min(window - to, middle));
  }
}
