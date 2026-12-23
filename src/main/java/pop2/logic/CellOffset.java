package pop2.logic;

/**
 * A step from one cell to another, for example to a neighbour: used wherever the logic looks around a cell or moves
 * something by whole cells.
 *
 * @param dx cells to the right (negative: to the left)
 * @param dy cells down (negative: up)
 */
record CellOffset(int dx, int dy) {

  /**
   * From a packed word (dy << 8 | dx) with borrow, as the original's search and neighbour lists hold it.
   */
  static CellOffset ofPacked(int value) {
    final int signedValue = Bits.signed16(value);
    final int dy = Math.floorDiv(signedValue + 128, 256);
    return new CellOffset(signedValue - 256 * dy, dy);
  }
}
