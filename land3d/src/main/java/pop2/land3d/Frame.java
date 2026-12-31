package pop2.land3d;

import pop2.gfx.LandScene;

/**
 * The part of the whole picture that the land takes up, in points of the screen.
 *
 * @param pixelsPerPoint points of the screen per point of the whole picture
 */
record Frame(int left, int top, int width, int height, double pixelsPerPoint) {

  /**
   * The highest land, and houses and clouds above it, in rows of the whole picture.
   */
  private static final int ROWS_ABOVE = 9 * 16 + 160;

  /**
   * Figures on the edge of the area reach beyond it.
   */
  private static final int POINTS_AROUND = 48;

  static Frame of(LandScene scene, double pixelsPerPoint) {
    final LandScene.Area area = scene.area();
    final double left = scene.getColumn(area.left(), area.bottom()) - POINTS_AROUND;
    final double right = scene.getColumn(area.right(), area.top()) + POINTS_AROUND;
    final double top = scene.getRow(area.left(), area.top(), 0) - ROWS_ABOVE;
    final double bottom = scene.getRow(area.right(), area.bottom(), 0) + POINTS_AROUND;
    final int leftPixel = toPixel(left, scene.width(), pixelsPerPoint);
    final int topPixel = toPixel(top, scene.height(), pixelsPerPoint);
    return new Frame(
        leftPixel,
        topPixel,
        Math.max(1, toPixel(right, scene.width(), pixelsPerPoint) - leftPixel),
        Math.max(1, toPixel(bottom, scene.height(), pixelsPerPoint) - topPixel),
        pixelsPerPoint);
  }

  private static int toPixel(double point, int points, double pixelsPerPoint) {
    return (int) Math.round(Math.max(0, Math.min(points, point)) * pixelsPerPoint);
  }
}
