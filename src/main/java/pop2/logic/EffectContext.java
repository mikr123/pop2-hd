package pop2.logic;

import static pop2.logic.Bits.signed8;

import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * The shared toolbox of the effects: gives the classes for the single effects everything they need, so that each of
 * them does not have to be connected with all parts of the game.
 *
 * <p>What all effect groups share: the data segment, the land, the tables, the random numbers, the object table and
 * what the effects change in the object simulation; the effect and scenery records and the helpers on them.
 */
final class EffectContext {

  private final GameState gameState;
  private final World world;
  private final ProcessTables processTables;
  private final WalkerTables walkerTables;
  private final ObjectTable objects;
  private final Mortality mortality;
  private final SettlementActions settlements;
  private final DisasterActions disasters;
  private final MagnetActions magnets;
  private final NeutralActions neutrals;

  /**
   * (debugging aid) Process types and other cases without a handler, with their count; shown by the checks
   * (DebugHashRun) and the script's stats, should stay empty.
   */
  private final Map<Object, Integer> unhandledDebugCounts = new java.util.LinkedHashMap<>();

  private final ToIntFunction<String> randomSource;

  EffectContext(
      ProcessTables processTables,
      GameState gameState,
      World world,
      ToIntFunction<String> randomSource,
      WalkerTables walkerTables,
      EffectTargets targets) {
    this.processTables = processTables;
    this.gameState = gameState;
    this.world = world;
    this.randomSource = randomSource;
    this.walkerTables = walkerTables;
    this.objects = targets.objects();
    this.mortality = targets.mortality();
    this.settlements = targets.settlements();
    this.disasters = targets.disasters();
    this.magnets = targets.magnets();
    this.neutrals = targets.neutrals();
  }

  /**
   * The effect record of this slot.
   */
  Effect getEffectInSlot(int slot) {
    return gameState.getEffects().get(slot);
  }

  /**
   * The player record of an owner, as the original's index loop maps it (0 -> 1, > 2 -> 0).
   */
  Player getPlayerOf(int owner) {
    return gameState.getPlayerOfOwner(owner);
  }

  /**
   * The column of cells that belongs to a corner point's x: the same number, but 64 becomes 0.
   *
   * <p>The map has 64 columns of cells (0 to 63), but 65 lines of corner points (0 to 64), because every cell has a
   * corner on its left and one on its right:
   *
   * <pre>
   *   corner points   0     1     2    ...    63    64
   *   columns         |  0  |  1  |    ...    |  63 |
   * </pre>
   *
   * <p>A click gives a corner point. Its cell is the one that begins there, so point 10 stands for column 10. At point
   * 64, the right edge of the map, no cell begins any more. The original does not check this: it keeps 4 * x in a
   * single byte (a cell takes 4 bytes in its memory), and 4 * 64 = 256 does not fit, so 0 is left. The command
   * therefore acts on column 0, at the opposite edge of the map. This fault of the original (bug list point 61) is
   * reproduced on purpose.
   *
   * <p>Examples: 0 gives 0, 10 gives 10, 63 gives 63, 64 gives 0.
   */
  static int getWrappedColumn(int x) {
    return x % Position.MAP_CELLS;
  }

  /**
   * The number of the cell that belongs to a corner point (x, y); see getWrappedColumn for x = 64.
   */
  static int getWrappedCell(int x, int y) {
    return y * Position.MAP_CELLS + getWrappedColumn(x);
  }

  /**
   * Fire and whirlwind: a direction chosen by a random number. The velocity table has two numbers for each of its 16
   * directions; the result is twice the index of the first one.
   */
  static int chooseFireDirection(int random) {
    return 4 * (random / 4 % 16);
  }

  static int indexOf(int[] values, int value) {
    for (int index = 0; index < values.length; index++) {
      if (values[index] == value) {
        return index;
      }
    }
    return -1;
  }

  /**
   * Next random number; `tag` names the call site of the original.
   */
  int nextRandom(String tag) {
    return randomSource.applyAsInt(tag);
  }

  int getSequenceWord(int address) {
    return walkerTables.getSequenceWord(address);
  }

  int getTileAt(int cell) {
    return cellAt(cell).getTile();
  }

  void setTile(int cell, int value) {
    cellAt(cell).setTile(value);
  }

  void countLandChange() {
    gameState.getProgress().addLandChanges(1);
  }

  /**
   * Is the cell in the 8 x 8 close-up view?
   */
  boolean isInCloseUp(int x, int y) {
    final int viewDistanceX = signed8(gameState.getScreen().getViewX() - x);
    final int viewDistanceY = signed8(gameState.getScreen().getViewY() - y);
    return -8 < viewDistanceX && viewDistanceX <= 0 && -8 < viewDistanceY && viewDistanceY <= 0;
  }

  int findFreeSlot() {
    for (int slot = 0; slot < gameState.getEffects().getCount(); slot++) {
      if (getEffectInSlot(slot).getOwner() == 0) {
        return slot;
      }
    }
    return -1;
  }

  /**
   * A free place for a tree or a rock, or null.
   */
  GameObject findFreeScenery() {
    return gameState.getScenery().findFree();
  }

  int getExperience(int owner, Element element) {
    return owner <= 2 ? gameState.getPlayer(owner).getExperience(element) : 0;
  }

  /**
   * Gives a record free: owner 0 (the slot counts as free again) and out of its cell's chain. Nothing dies.
   */
  void releaseRecord(GameObject object) {
    object.setOwner(0);
    objects.unlink(object);
  }

  void link(GameObject object, int cell) {
    final GameObject head = objects.getFirstInCell(cell);
    object.setNextInCell(head);
    object.clearPreviousInCell();
    if (head.isExisting()) {
      head.setPreviousInCell(object);
    }
    cellAt(cell).setFirstObject(object);
  }

  /**
   * Before a record changes its cell: take it out of the old chain.
   */
  void moveToCell(GameObject other, int oldCell, int newCell) {
    if (newCell != oldCell) {
      objects.unlink(other);
    }
  }

  /**
   * Set the position of a record and relink it when the cell changes. A house that is moved gives its farmland back
   * first, on every move.
   */
  boolean moveRecord(GameObject other, int fineX, int fineY) {
    if (other instanceof Figure figure && figure.isKind(ObjectKind.SETTLEMENT) && mortality != null) {
      settlements.releaseLand(figure, Tile.GRASS);
    }
    final int oldCell = other.getCellY() * 64 + other.getCellX();
    other.setCellX(fineX / Position.FINE_PER_CELL);
    other.setFineX(fineX);
    other.setCellY(fineY / Position.FINE_PER_CELL);
    other.setFineY(fineY);
    final int newCell = other.getCellY() * 64 + Bits.unsignedByte(other.getCellX() * 4) / 4;
    if (newCell == oldCell) {
      return false;
    }
    final GameObject next = other.getNextInCell();
    final GameObject previous = other.getPreviousInCell();
    if (previous.isExisting()) {
      previous.setNextInCell(next);
      if (next.isExisting()) {
        next.setPreviousInCell(previous);
      }
    } else {
      cellAt(oldCell).setFirstObject(next);
      if (next.isExisting()) {
        next.clearPreviousInCell();
      }
    }
    other.clearNextInCell();
    other.clearPreviousInCell();
    final GameObject head = objects.getFirstInCell(newCell);
    if (head.isExisting()) {
      other.setNextInCell(head);
      head.setPreviousInCell(other);
    }
    cellAt(newCell).setFirstObject(other);
    cellAt(newCell).addFootprint();
    return true;
  }

  /**
   * A record leaves the game: a figure or settlement of the object table dies (keep: as the original's caller asks); an
   * effect, scenery or other record is given free (releaseRecord).
   */
  void killOrReleaseRecord(GameObject other, boolean keep) {
    if (other instanceof Figure figure) {
      if (mortality != null) {
        mortality.die(figure, keep);
        return;
      }
      unhandledDebugCounts.merge("object dies", 1, Integer::sum);
    }
    releaseRecord(other);
  }

  /**
   * The cell number y * 64 + x (wrapped in the 64 KB segment, as the original addresses it).
   */
  Cell cellAt(int cell) {
    return gameState.getLandMap().getCell(cell);
  }

  GameState getGameState() {
    return gameState;
  }

  World getWorld() {
    return world;
  }

  ProcessTables getProcessTables() {
    return processTables;
  }

  WalkerTables getWalkerTables() {
    return walkerTables;
  }

  ObjectTable getObjects() {
    return objects;
  }

  Mortality getMortality() {
    return mortality;
  }

  SettlementActions getSettlements() {
    return settlements;
  }

  DisasterActions getDisasters() {
    return disasters;
  }

  MagnetActions getMagnets() {
    return magnets;
  }

  NeutralActions getNeutrals() {
    return neutrals;
  }

  Map<Object, Integer> getUnhandledDebugCounts() {
    return unhandledDebugCounts;
  }
}
