package pop2.logic;

/**
 * The map: 64 x 64 cells, row by row (cell number = y * 64 + x).
 *
 * <p>This is the only class that knows how the original stores the cells. It is needed for saved games, for the states
 * of the two-player game and for a few faults of the original that read the bytes of a cell in the wrong place. Each
 * cell takes 4 bytes:
 *
 * <pre>
 *   byte 0   bits 0 - 2   level
 *            bits 3 - 7   footprints
 *   byte 1                tile
 *   bytes 2 and 3         address of the first object, 0: none (the low byte first)
 * </pre>
 *
 * <p>Behind the cells follows one more byte for each: the part of a settlement that stands there.
 */
public final class LandMap implements MemoryPart {

  /**
   * The number of cells.
   */
  static final int CELLS = Position.MAP_CELLS * Position.MAP_CELLS;

  /**
   * Where the cells begin in the original's memory.
   */
  static final int START = 0x6328;

  private static final int BYTES_PER_CELL = 4;

  /**
   * Behind the cells the original has another list with one byte for each: the part of a settlement that stands there.
   */
  private static final int PARTS_START = START + BYTES_PER_CELL * CELLS;

  static final int END = PARTS_START + CELLS;

  /**
   * Level and footprints share a byte: value = level + 8 * footprints.
   */
  private static final int LEVELS = Cell.MAX_LEVEL + 1;

  private final GameState gameState;
  private final Cell[] cells = new Cell[CELLS];

  LandMap(GameState gameState) {
    this.gameState = gameState;
    clear();
  }

  /**
   * The cell with this number. Behind the last cell (a click on the lower edge of the map, y = 64) the original takes
   * the next bytes of its memory for a cell; what is changed in such a cell is lost here.
   */
  public Cell getCell(int number) {
    return number >= 0 && number < CELLS ? cells[number] : readCellBehindMap(number);
  }

  /**
   * The cell that begins at a corner point of the land. The points on the right edge (x = 64) belong to column 0, as in
   * the original (bug list point 61).
   */
  public Cell getCellAtPoint(int x, int y) {
    return getCell(y * Position.MAP_CELLS + x % Position.MAP_CELLS);
  }

  /**
   * An empty sea without anybody.
   */
  void clear() {
    for (int number = 0; number < CELLS; number++) {
      cells[number] = new Cell(0, 0, Tile.WATER, GameObject.none(gameState));
    }
  }

  // -- the original's memory -----------------------------------------------------------------------------------------

  @Override
  public int getStart() {
    return START;
  }

  @Override
  public int getSize() {
    return END - START;
  }

  @Override
  public void read(MemoryImage image) {
    for (int number = 0; number < CELLS; number++) {
      cells[number] = readCell(image);
    }
    for (final Cell cell : cells) {
      cell.setSettlementPart(image.readByte());
    }
  }

  @Override
  public void write(MemoryImage image) {
    for (final Cell cell : cells) {
      image.writeByte(cell.getLevel() + LEVELS * cell.getFootprints());
      image.writeByte(cell.getTile());
      image.writeObject(cell.getFirstObject());
    }
    for (final Cell cell : cells) {
      image.writeByte(cell.getSettlementPart());
    }
  }

  @Override
  public int getByte(int address) {
    return address >= PARTS_START
        ? cells[address - PARTS_START].getSettlementPart()
        : MemoryPart.super.getByte(address); // (the first is much faster: faults at the lower edge read there often)
  }

  private Cell readCell(MemoryImage image) {
    final int levelAndFootprints = image.readByte();
    return new Cell(
        levelAndFootprints % LEVELS, levelAndFootprints / LEVELS, image.readByte(), image.readObject(gameState));
  }

  private Cell readCellBehindMap(int number) {
    final int start = Bits.unsignedWord(START + BYTES_PER_CELL * number);
    final byte[] stored = new byte[BYTES_PER_CELL];
    for (int index = 0; index < BYTES_PER_CELL; index++) {
      stored[index] = (byte) gameState.getByte(start + index);
    }
    return readCell(new MemoryImage(stored, 0));
  }
}
