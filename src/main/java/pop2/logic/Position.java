package pop2.logic;

/**
 * Helpers for places on the map, in the two forms the original keeps them: a packed cell (y * 256 + x) in one word, and
 * a fine coordinate (cell * 256 + fine) that divides a cell into 256 steps, so that figures can move smoothly across
 * it.
 */
public final class Position {

  /**
   * The fine position of the middle of a cell.
   */
  static final int CELL_MIDDLE = 0x80;

  /**
   * The map: 64 x 64 cells.
   */
  public static final int MAP_CELLS = 64;

  /**
   * A packed cell is y * PACKED_ROW + x.
   */
  private static final int PACKED_ROW = 256;

  private static final int NEIGHBOURS = 8;
  private static final int SCATTER_RANGE = 8;

  /**
   * Fine steps per cell: a fine coordinate is cell * FINE_PER_CELL + the position inside the cell (0..255).
   */
  static final int FINE_PER_CELL = 256;

  /**
   * The map's size in fine steps: 64 cells x 256.
   */
  private static final int FINE_MAP_SIZE = MAP_CELLS * FINE_PER_CELL;

  private Position() {
  }

  /**
   * The packed form of the cell (x, y).
   */
  static int pack(int x, int y) {
    return y * PACKED_ROW + x;
  }

  static int getColumn(int packed) {
    return Bits.unsignedByte(packed);
  }

  static int getRow(int packed) {
    return Math.floorDiv(packed, PACKED_ROW);
  }

  /**
   * The number of a packed cell on the map: y * 64 + x.
   */
  static int getCell(int packed) {
    return getRow(packed) * MAP_CELLS + getColumn(packed);
  }

  /**
   * The packed cell that lies so far from the cell (x, y). The offset is packed, too; beyond an edge of the map the
   * result is off the map (isOffMap).
   */
  static int addOffset(int x, int y, int packedOffset) {
    return Bits.unsignedWord(pack(x, y) + packedOffset);
  }

  /**
   * A packed cell of the map chosen by a random number.
   */
  static int chooseCell(int random) {
    return pack(random % MAP_CELLS, random / PACKED_ROW % MAP_CELLS);
  }

  /**
   * A packed offset chosen by a random number: 0 to 7 columns to the right and 0 to 7 rows down.
   */
  static int chooseScatterOffset(int random) {
    return pack(random % SCATTER_RANGE, random / PACKED_ROW % SCATTER_RANGE);
  }

  /**
   * One of the eight neighbours, chosen by a random number (its lowest bit is needed for something else).
   */
  static int chooseNeighbour(int random) {
    return random / 2 % NEIGHBOURS;
  }

  /**
   * The exact place in 1/256 of a cell: a column or row and the place within the cell.
   */
  public static int toExact(int cell, int fine) {
    return cell * FINE_PER_CELL + fine;
  }

  /**
   * Whether the packed cell lies outside the map. A column of -1 counts as 255 and is outside, too.
   */
  static boolean isOffMap(int packed) {
    return getColumn(packed) >= MAP_CELLS || getRow(packed) < 0 || getRow(packed) >= MAP_CELLS;
  }

  /**
   * The cell number (y * 64 + x) of the point (x, y) moved by a packed offset; -1 off the map.
   */
  static int cellAtOffset(int x, int y, int packedOffset) {
    final int packed = addOffset(x, y, packedOffset);
    return isOffMap(packed) ? -1 : getCell(packed);
  }

  /**
   * Whether the fine coordinate lies outside the map (negative or 64 cells and more).
   */
  static boolean isFineOffMap(int fine) {
    return fine < 0 || fine >= FINE_MAP_SIZE;
  }

  /**
   * As isFineOffMap for a coordinate held in a 16-bit word: negative when bit 15 is set.
   */
  static boolean isFineWordOffMap(int fine) {
    return Bits.signed16(fine) < 0 || fine >= FINE_MAP_SIZE;
  }
}
