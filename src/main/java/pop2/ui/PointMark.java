package pop2.ui;

import pop2.gfx.Picture;
import pop2.logic.Game;
import pop2.logic.GameState;
import pop2.logic.Position;
import pop2.logic.Table;

/**
 * The mark of the land's corner point under the mouse.
 */
final class PointMark {

  /**
   * The cross of the close-up sits on a 16-pixel grid of lo-res x below 512.
   */
  private static final int CROSS_GRID = 16;

  private static final int CROSS_COLUMNS = 32;

  /**
   * The corners of the cell marked under the mouse (records of Table.CORNER_MARKS): all four, or on the front edges of
   * the close-up only some of them.
   */
  private static final int[] CORNERS_ALL = {0, 1, 2, 3};

  private static final int[] CORNERS_FRONT_Y = {0, 1};

  private static final int[] CORNERS_FRONT_X = {0, 3};

  private static final int[] CORNERS_FRONT_BOTH = {0};

  private final GameState gameState;
  private final WorldPictures pictures;
  private final MapView mapView;
  private final LandPainter painter;
  private final int[][] marksOfShapes;

  PointMark(Game game, WorldPictures pictures, MapView mapView, LandPainter painter) {
    gameState = game.getGameState();
    marksOfShapes = game.getObjectSimulation().getGameTables().getRecords(Table.CORNER_MARKS);
    this.pictures = pictures;
    this.mapView = mapView;
    this.painter = painter;
  }

  /**
   * (01BA:18AE) The mark of the point under the mouse: the cross (EMSSPR 0x1DA = picture 79) at lo-res (0xB374 & 0x1F0
   * - 3, 0xB376 + 1) and 4 pixels of colour 5 at the corners of the cell whose top corner is the point (table 2A47:0E0D
   * by the tile's shape: the four corners in turn). On the front edges (point 8 or more beyond the close-up's origin)
   * only 2 or 1 of them.
   */
  void draw(Picture target, PickedPoint point) {
    if (point == null || point.screenY() == 0) {
      return;
    }
    final int pointX = point.x();
    final int pointY = point.y();
    final int screenY = point.screenY();
    int x = CROSS_GRID * Math.floorMod(Math.floorDiv(point.screenX(), CROSS_GRID), CROSS_COLUMNS);
    int edgeX = MapView.CELLS;
    int edgeY = MapView.CELLS;
    int referenceX = mapView.getOriginX();
    int referenceY = mapView.getOriginY();
    if (mapView.isBigCanvas()) {
      // a bigger canvas: the original columns would wrap beyond lo-res x 511; the cross sits on the left edge
      // of the column of points instead; the front edge is the map's edge
      final int columns = mapView.getFullAnchorX() / 2 + 16;
      x = columns + 16 * Math.floorDiv(point.screenX() - columns, 16);
      edgeX = Position.MAP_CELLS - mapView.getOriginX();
      edgeY = Position.MAP_CELLS - mapView.getOriginY();
    }
    final BigTable table = mapView.isNormalLayout() ? mapView.getBigTable() : null;
    if (table != null) {
      // the bigger table: the columns of points start at A - 16 S as in the original
      final int firstColumn = (table.getScale() * table.getVertexX()) / 2 - 16 * table.getLandCells();
      x = firstColumn + 16 * Math.floorDiv(point.screenX() - firstColumn, 16);
      final TableOrigin origin = mapView.getTableOrigin(table);
      referenceX = origin.cellX();
      referenceY = origin.cellY();
      edgeX = table.getLandCells();
      edgeY = table.getLandCells();
    }
    if (pictures.getGameData().isDrawable(79)) {
      target.blit(pictures.getGameData().getSprites().get(79), 2 * (x - 3), 2 * (screenY + 1));
    }
    final int tile = gameState.getLandMap().getCellAtPoint(pointX, pointY).getTile();
    final int[] flatMarks = marksOfShapes[0];
    final int[] marks = marksOfShapes[tile % 16];
    // (the original walks the byte offsets 0, 4, 8, 12 packed in 0x0C080400, on the front edges 0x400, 0xC00 or 0)
    final boolean frontY = pointY - referenceY >= edgeY;
    final boolean frontX = pointX - referenceX >= edgeX;
    final int[] corners =
        frontX ? frontY ? CORNERS_FRONT_BOTH : CORNERS_FRONT_X : frontY ? CORNERS_FRONT_Y : CORNERS_ALL;
    final int cornerY = screenY + 3;
    for (final int corner : corners) {
      int markX = x + marks[2 * corner];
      final int flatY = flatMarks[2 * corner + 1];
      final int markY = cornerY + flatY + (int) Math.round(painter.getLevelShare() * (marks[2 * corner + 1] - flatY));
      if (markX >= mapView.getCanvasWidth() / 2) {
        markX = mapView.getCanvasWidth() / 2 - 1;
      }
      if (0 <= markX && 0 <= markY && markY < mapView.getCanvasHeight() / 2) {
        target.fill(pictures.getPalette()[5], 2 * markX, 2 * markY, 2, 2);
      }
    }
  }
}
