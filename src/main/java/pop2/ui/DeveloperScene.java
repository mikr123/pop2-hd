package pop2.ui;

import pop2.gfx.Colour;
import pop2.gfx.Picture;
import pop2.logic.CellPoint;
import pop2.logic.Position;
import pop2.logic.World;

/**
 * The land in the developer view: a bigger close-up on the whole window, with the overview map.
 */
final class DeveloperScene {

  /**
   * The place of the overview map.
   */
  private static final int MAP_X = 10;

  private static final int MAP_Y = 10;

  private static final int ANCHOR_Y = 150;

  private final World world;
  private final WorldPictures pictures;
  private final MapView mapView;
  private final LandPainter painter;
  private final OverviewMap overviewMap;

  /**
   * Where the close-up lies in the window.
   */
  private int anchorX;

  private int anchorY;

  DeveloperScene(World world, WorldPictures pictures, MapView mapView, LandPainter painter, OverviewMap overviewMap) {
    this.world = world;
    this.pictures = pictures;
    this.mapView = mapView;
    this.painter = painter;
    this.overviewMap = overviewMap;
  }

  /**
   * Puts the close-up into the middle of a window of this width.
   */
  void centre(int windowWidth) {
    anchorX = (windowWidth - 64 * mapView.getSize()) / 2 + (mapView.getSize() - 1) * 32;
    anchorY = ANCHOR_Y;
  }

  int getAnchorX() {
    return anchorX;
  }

  int getAnchorY() {
    return anchorY;
  }

  /**
   * The developer view: black, the close-up of size x size cells (with the bloom), the overview map at (10, 10) with
   * the view's outline; the texts come from the App.
   */
  void draw(Picture target) {
    target.fill(Colour.BLACK);
    painter.drawCells(target, mapView.getSize(), anchorX, anchorY);
    overviewMap.draw(target, MAP_X, MAP_Y, pictures.getPalette());
    final int originX = mapView.getOriginX();
    final int originY = mapView.getOriginY();
    final int size = mapView.getSize();
    final int[][] corners = {
      {originX, originY},
      {originX + size, originY},
      {originX + size, originY + size},
      {originX, originY + size}
    };
    for (int index = 0; index < 4; index++) {
      final int[] from = corners[index];
      final int[] to = corners[(index + 1) % 4];
      drawLine(
          target,
          Colour.WHITE,
          MAP_X + (Position.MAP_CELLS + from[0] - from[1]) * 2,
          MAP_Y + Math.floorDiv(from[0] + from[1], 2) * 2,
          MAP_X + (Position.MAP_CELLS + to[0] - to[1]) * 2,
          MAP_Y + Math.floorDiv(to[0] + to[1], 2) * 2);
    }
  }

  /**
   * A line one point thick, both ends included: evenly spaced points along its longer direction.
   */
  private static void drawLine(Picture target, int colour, int x1, int y1, int x2, int y2) {
    final int steps = Math.max(1, Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1)));
    for (int step = 0; step <= steps; step++) {
      final double part = step / (double) steps;
      target.setPixel(x1 + (int) Math.round((x2 - x1) * part), y1 + (int) Math.round((y2 - y1) * part), colour);
    }
  }

  /**
   * Where a corner point of the developer view lies in the window.
   */
  private ScreenPoint getPointPosition(int pointX, int pointY) {
    final int viewX = pointX - mapView.getOriginX();
    final int viewY = pointY - mapView.getOriginY();
    return new ScreenPoint(
        anchorX + 32 + (viewX - viewY) * 32,
        anchorY + 16 + (viewX + viewY) * 16 - 16 * world.getPointHeight(pointX, pointY));
  }

  /**
   * The corner point nearest to (x, y) in the developer view, within 40 points; null: none.
   */
  CellPoint pickPoint(int x, int y) {
    final int originX = mapView.getOriginX();
    final int originY = mapView.getOriginY();
    final int size = mapView.getSize();
    CellPoint best = null;
    long bestDistance = Long.MAX_VALUE;
    for (int pointY = originY; pointY <= originY + size; pointY++) {
      for (int pointX = originX; pointX <= originX + size; pointX++) {
        final ScreenPoint point = getPointPosition(pointX, pointY);
        final long distance = (long) (point.x() - x) * (point.x() - x) + (long) (point.y() - y) * (point.y() - y);
        if (distance < bestDistance) {
          best = new CellPoint(pointX, pointY);
          bestDistance = distance;
        }
      }
    }
    return bestDistance < 40 * 40 ? best : null;
  }
}
