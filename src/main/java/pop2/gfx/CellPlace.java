package pop2.gfx;

/**
 * Where a cell is on the map and where it appears in a close-up: needed to place everything that stands on it.
 *
 * @param x the column on the map
 * @param y the row on the map
 * @param view the close-up that shows the cell
 */
public record CellPlace(int x, int y, CloseUp view) {

  /**
   * The column counted from the first cell shown (negative left of it).
   */
  int getViewX() {
    return x - view.originX();
  }

  /**
   * The row counted from the first cell shown (negative above it).
   */
  int getViewY() {
    return y - view.originY();
  }

  /**
   * Where the block of land of this cell lies on the picture, points to the right.
   */
  public int getBlockX() {
    return view.anchorX() + (getViewX() - getViewY()) * 32;
  }

  /**
   * Where the block of land of this cell lies on the picture at the given level, points down.
   */
  public int getBlockY(int level) {
    return view.anchorY() + (getViewX() + getViewY()) * 16 - 16 * level;
  }

  /**
   * The middle of the cell in logic units, to the right.
   */
  int getLogicX() {
    return 16 * (getViewX() - getViewY()) + 192;
  }

  /**
   * The upper corner of the cell at the given level in logic units, down.
   */
  int getLogicY(int level) {
    return 8 * (getViewX() + getViewY()) - 8 * level;
  }
}
