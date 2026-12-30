package pop2.ui;

import static pop2.ui.PanelGeometry.FULL_PANEL_WIDTH;
import static pop2.ui.PanelGeometry.LOW_RES_HEIGHT;

import java.util.function.IntBinaryOperator;
import pop2.logic.Position;

/**
 * Finds the corner point of the land under the mouse, which a click raises, lowers or aims at. As the original
 * (01BA:1DE9): the column of points from the mouse x, then from its front point backwards the first point whose screen
 * y (with its height) lies above the mouse.
 */
final class PointPicker {

  /**
   * (01BA:1799 / 179B) The anchors: column and row, normal layout and FULL SCREEN.
   */
  static final int NORMAL_COLUMN_ANCHOR = 0xC0;

  static final int NORMAL_ROW_ANCHOR = 0x48;
  static final int FULL_COLUMN_ANCHOR = 0xB0;
  static final int FULL_ROW_ANCHOR = -0x58;

  /**
   * Lo-res pixels: a column of points is 16 wide, a step of a row 8 high.
   */
  private static final int COLUMN_WIDTH = 16;

  /**
   * Also the height of a level in the original.
   */
  static final int ROW_STEP = 8;

  private PointPicker() {
  }

  /**
   * Does the corner point lie on the map (65 x 65 points)?
   */
  private static boolean isOnMapPoints(int pointX, int pointY) {
    final int points = Position.MAP_CELLS + 1;
    return 0 <= pointX && pointX < points && 0 <= pointY && pointY < points;
  }

  /**
   * (01BA:1DE9) The original's rule: the column of points c = (mx + 8 - (A - 16 S)) / 16, from its front point
   * backwards (x - 1, y - 1, 16 pixels higher each) the first point whose screen y (with its height, 01BA:3F85) lies
   * above the mouse. raised: how many pixels the height of a point lifts it; size: S, the close-up's cells;
   * columnAnchor, rowAnchor: A, B; start: the close-up's corner; panelLeft: none over the FULL SCREEN panel.
   */
  static PickedPoint pickColumn(
      IntBinaryOperator raised,
      int mouseX,
      int mouseY,
      int size,
      int columnAnchor,
      int rowAnchor,
      int startX,
      int startY,
      boolean panelLeft) {
    final int halfX = Math.floorDiv(mouseX - columnAnchor, 2);
    final int dy = mouseY - (COLUMN_WIDTH * size + rowAnchor + 2);
    if (halfX + dy > 0 || dy > halfX) {
      return null;
    }
    if (panelLeft && mouseX <= FULL_PANEL_WIDTH) {
      return null;
    }
    int column = mouseX + ROW_STEP - (columnAnchor - COLUMN_WIDTH * size);
    if (column < 0) {
      return null;
    }
    column /= 16;
    final int columnX;
    final int columnY;
    int steps;
    if (column < size) {
      columnX = column;
      columnY = size;
      steps = column;
    } else if (2 * size >= column) {
      columnX = size;
      columnY = 2 * size - column;
      steps = columnY;
    } else {
      return null;
    }
    int pointScreenY = ROW_STEP * steps + ROW_STEP * size + rowAnchor - 4;
    int pointX = startX + columnX;
    int pointY = startY + columnY;
    int y;
    while (true) {
      y = pointScreenY - raised.applyAsInt(pointX, pointY);
      if (y < mouseY) {
        break;
      }
      pointX--;
      pointY--;
      pointScreenY -= 2 * ROW_STEP;
      steps--;
      if (steps < 0) {
        return null;
      }
    }
    if (!isOnMapPoints(pointX, pointY)) {
      return null;
    }
    return new PickedPoint(pointX, pointY, mouseX + ROW_STEP, y);
  }

  /**
   * The point under the mouse on a bigger FULL SCREEN canvas, by the original's rule without its limits: the column of
   * points d with lo-res x in [ax/2 + 16 + 16 d - 8, + 16), then from the front of the canvas backwards (x - 1, y - 1)
   * the first point whose y (ay/2 + 4 + 8 (i + j) - 8 height) lies above the mouse.
   */
  static PickedPoint pickBig(
      IntBinaryOperator raised,
      int mouseX,
      int mouseY,
      int panelScale,
      int anchorX,
      int anchorY,
      int canvasHeight,
      int originX,
      int originY) {
    if (mouseX <= FULL_PANEL_WIDTH * panelScale && mouseY < LOW_RES_HEIGHT * panelScale) { // land
      return null;
    }
    final int columns = anchorX / 2 + COLUMN_WIDTH;
    final int rows = anchorY / 2 + 4;
    final int column = Math.floorDiv(mouseX - columns + ROW_STEP, COLUMN_WIDTH);
    int sum = Math.floorDiv(canvasHeight / 2 - rows, ROW_STEP) + 18; // (in front of the canvas, highest land)
    if ((sum + column) % 2 != 0) {
      sum++;
    }
    while (sum > -Math.floorDiv(rows, ROW_STEP) - 20) {
      final int pointX = originX + Math.floorDiv(sum + column, 2);
      final int pointY = originY + Math.floorDiv(sum - column, 2);
      final int y = rows + ROW_STEP * sum - raised.applyAsInt(pointX, pointY);
      if (y < mouseY) {
        if (!isOnMapPoints(pointX, pointY)) {
          return null;
        }
        return new PickedPoint(pointX, pointY, mouseX + ROW_STEP, y);
      }
      sum -= 2;
    }
    return null;
  }
}
