package pop2.land3d;

/**
 * A rectangle of corner points of the land, both ends included.
 */
record CornerArea(int left, int top, int right, int bottom) {

  /**
   * The smallest area with this one and the point.
   */
  CornerArea including(int x, int y) {
    return new CornerArea(Math.min(left, x), Math.min(top, y), Math.max(right, x), Math.max(bottom, y));
  }

  CornerArea grownBy(int cells) {
    return new CornerArea(left - cells, top - cells, right + cells, bottom + cells);
  }

  boolean isTouching(CornerArea other) {
    return left <= other.right && other.left <= right && top <= other.bottom && other.top <= bottom;
  }

  /**
   * The part of this area inside the other one, or null.
   */
  CornerArea within(CornerArea other) {
    return isTouching(other)
        ? new CornerArea(
            Math.max(left, other.left),
            Math.max(top, other.top),
            Math.min(right, other.right),
            Math.min(bottom, other.bottom))
        : null;
  }
}
