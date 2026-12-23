package pop2.logic;

/**
 * The four sides of the map, in the order of the original's tables: for the wind, a tidal wave and flowing lava.
 */
enum Direction {

  UP(0, -1),
  RIGHT(1, 0),
  DOWN(0, 1),
  LEFT(-1, 0);

  private final int dx;
  private final int dy;

  Direction(int dx, int dy) {
    this.dx = dx;
    this.dy = dy;
  }

  /**
   * The direction with this place in the tables.
   */
  static Direction of(int index) {
    return values()[index % values().length];
  }

  /**
   * The place in the tables, 0 to 3.
   */
  int getIndex() {
    return ordinal();
  }

  int getDx() {
    return dx;
  }

  int getDy() {
    return dy;
  }
}
