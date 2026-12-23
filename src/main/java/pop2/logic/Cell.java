package pop2.logic;

/**
 * One field of the map. Everything that stands or lies on the land belongs to one of the 64 x 64 cells (LandMap).
 *
 * <p>The level and the shape of the tile (TileShape) give the height of the four corners. The footprints count how
 * often somebody walked in: a walker without a goal prefers the neighbouring cell with the fewest. The tile chooses the
 * picture and decides by its class (TileFlag) what is possible there. The first object is the head of the chain of all
 * objects on the cell (ObjectTable). The settlement part is a picture only: a tower, wall or outbuilding of a big
 * settlement on one of the cells around it.
 */
public final class Cell {

  static final int MAX_LEVEL = 7;
  private static final int MAX_FOOTPRINTS = 31;
  private static final int NO_SETTLEMENT_PART = 0;

  private int level;
  private int footprints;
  private int tile;
  private GameObject firstObject;

  /**
   * A tower, a wall or an outbuilding of the big settlement next to it; NO_SETTLEMENT_PART: none.
   */
  private int settlementPart;

  Cell(int level, int footprints, int tile, GameObject firstObject) {
    this.level = level;
    this.footprints = footprints;
    this.tile = tile;
    this.firstObject = firstObject;
  }

  /**
   * The base level, 0 (sea level) to 7; the corners of the tile may lie one higher.
   */
  public int getLevel() {
    return level;
  }

  /**
   * The level one higher. Above the highest level it starts at 0 again and leaves a footprint: the original keeps both
   * in one byte, where the level runs over into the footprints.
   */
  void incrementLevel() {
    if (level < MAX_LEVEL) {
      level++;
    } else {
      level = 0;
      addFootprint();
    }
  }

  /**
   * The level one lower (below 0 as in the original: the highest level and a footprint less).
   */
  void decrementLevel() {
    if (level > 0) {
      level--;
    } else {
      level = MAX_LEVEL;
      footprints = footprints > 0 ? footprints - 1 : MAX_FOOTPRINTS;
    }
  }

  int getFootprints() {
    return footprints;
  }

  /**
   * Somebody walked in. After 31 footprints the count starts again at 0, as in the original.
   */
  void addFootprint() {
    footprints = footprints < MAX_FOOTPRINTS ? footprints + 1 : 0;
  }

  /**
   * The land changed: nobody has walked here yet.
   */
  void clearFootprints() {
    footprints = 0;
  }

  public int getTile() {
    return tile;
  }

  void setTile(int newTile) {
    tile = newTile;
  }

  /**
   * The first object on the cell; without any it is "no object" (GameObject.isExisting is false).
   */
  public GameObject getFirstObject() {
    return firstObject;
  }

  void setFirstObject(GameObject object) {
    firstObject = object;
  }

  /**
   * Which picture of a tower, a wall or an outbuilding stands here (0: none). Big settlements surround themselves with
   * them; they are only there to be seen.
   */
  public int getSettlementPart() {
    return settlementPart;
  }

  void setSettlementPart(int part) {
    settlementPart = part;
  }

  void removeSettlementPart() {
    settlementPart = NO_SETTLEMENT_PART;
  }
}
