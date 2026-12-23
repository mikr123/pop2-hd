package pop2.logic;

/**
 * The form of a cell's land: which of its four corners are raised. With the level of the cell it gives the height of
 * every corner, for drawing slopes, for placing figures on them and for raising and lowering land.
 *
 * <p>It comes from a table (Table.TILE_FLAGS, one byte per tile): the low four bits are the corners raised one level
 * above the cell's base level.
 */
public final class TileShape {

  /**
   * The four corner bits.
   */
  static final int ALL_CORNERS = 0x0F;

  /**
   * The corner at the cell's own point.
   */
  public static final int OWN_CORNER = 1;

  /**
   * The corners at the points right of it, diagonally opposite and below it.
   */
  public static final int RIGHT_CORNER = 2;

  public static final int OPPOSITE_CORNER = 4;
  public static final int LOWER_CORNER = 8;

  private TileShape() {
  }

  /**
   * The raised corners (four bits).
   */
  public static int getCorners(int shape) {
    return shape & ALL_CORNERS;
  }

  /**
   * Whether all four corners are raised: flat land one level above the base.
   */
  static boolean isRaisedFlat(int shape) {
    return (shape & ALL_CORNERS) == ALL_CORNERS;
  }

  /**
   * Whether no corner is raised: flat at the base level.
   */
  static boolean isBaseFlat(int shape) {
    return (shape & ALL_CORNERS) == 0;
  }

  static boolean isRaised(int shape, int corner) {
    return (shape & corner) != 0;
  }

  /**
   * How high the corner lies above the base level: 1 when it is raised, else 0.
   */
  public static int getRaise(int shape, int corner) {
    return isRaised(shape, corner) ? 1 : 0;
  }

  /**
   * The shape with all four corners raised.
   */
  public static int withAllCorners(int shape) {
    return shape | ALL_CORNERS;
  }

  /**
   * The shape with only this corner of the four left raised (the high bits stay).
   */
  public static int withOnlyCorner(int shape, int corner) {
    return shape & (Bits.unsignedByte(~ALL_CORNERS) | corner);
  }

  /**
   * 1 when the corner at the cell's own point is raised, else 0 (to add to the base level).
   */
  static int getOwnCornerRaise(int shape) {
    return getRaise(shape, OWN_CORNER);
  }
}
