package pop2.logic;

/**
 * Manages the list of all objects and where they stand: finds free places for new objects, puts objects on cells, moves
 * them and takes them away.
 *
 * <p>The object table (records 1 to 0x12B of 52 bytes) and the chains of the cells: every record on the map is linked
 * into the chain of its cell (head in the cell, links +0x02 / +0x04 in the record).
 */
public final class ObjectTable {

  /**
   * A chain is never followed further than this (a broken chain must not hang the game).
   */
  private static final int CHAIN_LIMIT = 400;

  private final GameState gameState;

  ObjectTable(GameState gameState) {
    this.gameState = gameState;
  }

  private Cell getCellAt(int cell) {
    return gameState.getLandMap().getCell(cell);
  }

  private static int getCellOf(GameObject object) {
    return object.getCellY() * Position.MAP_CELLS + object.getCellX();
  }

  /**
   * The first free place for a figure, or null when all are taken. (Place 0 is "no object".)
   */
  Figure findFreeFigure() {
    return gameState.getFigures().findFreeFrom(1);
  }

  /**
   * The first record in the chain of a cell (none: address 0).
   */
  GameObject getFirstInCell(int cell) {
    return getCellAt(cell).getFirstObject();
  }

  /**
   * The objects on a cell as a snapshot (the chain may change while they are handled).
   */
  GameObject[] getChain(int cell) {
    GameObject[] buffer = new GameObject[16];
    int visited = 0;
    for (GameObject object = getFirstInCell(cell);
        object.isExisting() && visited < CHAIN_LIMIT;
        object = object.getNextInCell()) {
      if (visited == buffer.length) {
        buffer = java.util.Arrays.copyOf(buffer, visited * 2);
      }
      buffer[visited++] = object;
    }
    return java.util.Arrays.copyOf(buffer, visited);
  }

  /**
   * Is there an object of this kind on the cell?
   */
  boolean isKindOnCell(int cell, ObjectKind kind) {
    int visited = 0;
    for (GameObject object = getFirstInCell(cell);
        object.isExisting() && visited < CHAIN_LIMIT;
        object = object.getNextInCell(), visited++) {
      if (object.isKind(kind)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Puts the object at the head of the chain of its cell.
   */
  public void link(GameObject object) {
    final int cell = getCellOf(object);
    final GameObject head = getCellAt(cell).getFirstObject();
    object.setNextInCell(head);
    object.clearPreviousInCell();
    if (head.isExisting()) {
      head.setPreviousInCell(object);
    }
    getCellAt(cell).setFirstObject(object);
  }

  /**
   * Takes the object out of the chain of its cell (its own links stay).
   */
  void unlink(GameObject object) {
    final int cell = getCellOf(object);
    final GameObject head = getCellAt(cell).getFirstObject();
    final GameObject next = object.getNextInCell();
    final GameObject previous = object.getPreviousInCell();
    if (head.equals(object)) {
      getCellAt(cell).setFirstObject(next);
      if (next.isExisting()) {
        next.clearPreviousInCell();
      }
    } else {
      if (previous.isExisting()) {
        previous.setNextInCell(next);
      }
      if (next.isExisting()) {
        next.setPreviousInCell(previous);
      }
    }
  }

  /**
   * Sets the position (cell << 8 | fine); relinks and counts a footprint when the cell changes. True when it did.
   */
  boolean moveTo(GameObject object, int fineX, int fineY) {
    final int oldCell = getCellOf(object);
    final int newCell =
        Bits.unsignedByte(fineY / Position.FINE_PER_CELL) * Position.MAP_CELLS
            + Bits.unsignedByte(fineX / Position.FINE_PER_CELL);
    if (newCell != oldCell) {
      unlink(object); // (uses the stored old position)
    }
    object.setCellX(fineX / Position.FINE_PER_CELL);
    object.setFineX(fineX);
    object.setCellY(fineY / Position.FINE_PER_CELL);
    object.setFineY(fineY);
    if (newCell == oldCell) {
      return false;
    }
    object.clearNextInCell();
    object.clearPreviousInCell();
    final GameObject head = getCellAt(newCell).getFirstObject();
    if (head.isExisting()) {
      object.setNextInCell(head);
      head.setPreviousInCell(object);
    }
    getCellAt(newCell).setFirstObject(object);
    getCellAt(newCell).addFootprint();
    return true;
  }
}
