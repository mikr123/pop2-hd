package pop2.logic;

import java.util.stream.IntStream;
import pop2.logic.EffectDetail.Colony;

/**
 * The fungus (command 26): colonies that spread and die by the rules of Conway's Game of Life. In every generation a
 * living fungus stays with 2 or 3 living neighbours, else it dies; a new one comes up on open land with exactly 3.
 *
 * <p>A colony is one effect record. It holds the area that the next generation looks through and the area of the
 * generation before, in which the tiles still grow up and decay.
 *
 * <p>Correction 18: the original looks for neighbours by their place in memory, so the cell to the right of the map's
 * right edge is the left edge one row further down, and below the last row it reads other data. It also makes the area
 * much too wide, and at the lower edge it limits the height by x instead of y. With the correction only cells of the
 * map count, the area is the living fungus with one cell around it, and the last fungus of a colony decays, too.
 */
final class Fungus {

  private static final int CORRECTION = 18;

  /**
   * The tile class of a fungus tile alone.
   */
  private static final int ONLY_FUNGUS = TileFlag.maskOf(TileFlag.FUNGUS);

  /**
   * The original's cell addresses come round after so many cells (64 KB of 4 bytes each).
   */
  private static final int ADDRESSABLE_CELLS = 4 * LandMap.CELLS;

  /**
   * Between two generations every tile has time for three steps of growing up or decaying.
   */
  private static final int STEPS_PER_GENERATION = 3;

  /**
   * A rectangle of cells; right and bottom belong to it.
   */
  private record Area(int left, int top, int right, int bottom) {

    private static Area ofCell(int x, int y) {
      return new Area(x, y, x, y);
    }

    private Area include(Area other) {
      return new Area(
          Math.min(left, other.left),
          Math.min(top, other.top),
          Math.max(right, other.right),
          Math.max(bottom, other.bottom));
    }

    /**
     * With the cells around it, as far as they are on the map.
     */
    private Area withNeighbours() {
      final int last = Position.MAP_CELLS - 1;
      return new Area(
          Math.max(left - 1, 0), Math.max(top - 1, 0), Math.min(right + 1, last), Math.min(bottom + 1, last));
    }
  }

  private final EffectContext context;
  private final ProcessTables processTables;

  Fungus(EffectContext context) {
    this.context = context;
    processTables = context.getProcessTables();
  }

  /**
   * Command 26: one fungus. As long as the deity's newest colony waits, further ones belong to it.
   */
  boolean cast(int owner, int pointX, int pointY) {
    final int x = getColumnOrRow(pointX);
    final int y = getColumnOrRow(pointY);
    final int cell = EffectContext.getWrappedCell(x, y);
    if (!TileFlag.isAnyIn(
        getTileClass(cell), TileFlag.FLAT, TileFlag.FARMLAND_1, TileFlag.FARMLAND_2, TileFlag.SCORCHED)) {
      return false;
    }
    context.countLandChange();
    context.setTile(cell, Tile.YOUNG_FUNGUS);
    final Player player = context.getPlayerOf(owner);
    final Effect colony = player.getFungusColony();
    if (colony != null) {
      widenArea(colony, x, y);
    } else {
      startColony(player, owner, x, y);
    }
    return true;
  }

  /**
   * The outermost points of the land (64) have no cell of their own: with the correction the last one counts. The
   * original takes the left edge of the map for the right one.
   */
  private static int getColumnOrRow(int point) {
    return Fixes.isActive(CORRECTION) ? Math.min(point, Position.MAP_CELLS - 1) : point;
  }

  private void startColony(Player player, int owner, int x, int y) {
    final int slot = context.findFreeSlot();
    if (slot < 0) {
      return;
    }
    final Effect effect = context.getEffectInSlot(slot);
    effect.setOwner(owner);
    final Area area =
        Fixes.isActive(CORRECTION) ? Area.ofCell(x, y).withNeighbours() : new Area(x - 1, y - 1, x + 1, y + 1);
    final int interval = processTables.getFungusSpeed() - player.getExperience(Element.VEGETATION) / 32;
    effect.start(ProcessType.FUNGUS_WAIT, new Colony(interval));
    setArea(effect, area);
    setLastArea(effect, area);
    effect.setTimer(processTables.getFungusWait());
    effect.setKind(ObjectKind.FUNGUS);
    player.setFungusColony(effect);
  }

  private static void widenArea(Effect effect, int x, int y) {
    final Colony colony = effect.getDetail(Colony.class);
    if (Fixes.isActive(CORRECTION)) {
      setArea(effect, getArea(effect).include(Area.ofCell(x, y).withNeighbours()));
    } else {
      widenAreaAsOriginal(effect, x, y);
    }
    effect.setFineX(effect.getCellX());
    effect.setFineY(effect.getCellY());
    colony.setLastAreaWidth(colony.getAreaWidth());
    colony.setLastAreaHeight(colony.getAreaHeight());
  }

  private static void widenAreaAsOriginal(Effect effect, int x, int y) {
    final Colony colony = effect.getDetail(Colony.class);
    if (x <= effect.getCellX()) {
      colony.setAreaWidth(colony.getAreaWidth() + effect.getCellX() - x);
      effect.setCellX(x);
    } else {
      colony.setAreaWidth(Math.max(colony.getAreaWidth(), Bits.unsignedByte(x - effect.getCellX() + 2)));
    }
    if (Bits.signed8(y) < effect.getSignedCellY()) {
      colony.setAreaHeight(colony.getAreaHeight() + effect.getCellY() - y);
      effect.setCellY(y);
    } else {
      colony.setAreaHeight(Math.max(colony.getAreaHeight(), Bits.unsignedByte(y - effect.getCellY() + 2)));
    }
  }

  /**
   * A new colony waits for a while, then the first generation begins.
   */
  void waitForStart(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    final Player player = context.getPlayerOf(effect.getOwner());
    if (player.getFungusColony() != null && effect.decrementTimer() > 0) {
      return;
    }
    player.setFungusColony(null);
    effect.setType(ProcessType.FUNGUS);
    effect.setTimer(effect.getDetail(Colony.class).getInterval());
    grow(slot);
  }

  /**
   * One tick of a colony: a new generation whenever its time is up, in between the tiles grow up and decay.
   */
  void grow(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    final int ticksLeft = effect.decrementTimer();
    if (ticksLeft < 0) {
      effect.setTimer(effect.getDetail(Colony.class).getInterval());
      startGeneration(effect);
    } else if (Bits.unsignedByte(ticksLeft)
            % Math.max(effect.getDetail(Colony.class).getInterval() / STEPS_PER_GENERATION, 1)
        == 0) {
      changeTiles(effect);
    }
  }

  /**
   * Young fungus grows up (tiles 0x91 to 0x95), dying fungus decays to grass (0x96, 0x97).
   */
  private void changeTiles(Effect effect) {
    final Colony colony = effect.getDetail(Colony.class);
    final int[] cells =
        getCellNumbers(effect.getFineX(), effect.getFineY(), colony.getLastAreaWidth(), colony.getLastAreaHeight());
    for (final int cell : cells) {
      final int tile = context.getTileAt(cell);
      final boolean young = tile >= Tile.YOUNG_FUNGUS && tile <= Tile.FUNGUS_SPREADING_LAST;
      final boolean dying = tile >= Tile.FUNGUS_LAST && tile <= Tile.WHIRLPOOL_BEFORE;
      if (young || dying) {
        context.countLandChange();
        context.setTile(cell, tile == Tile.WHIRLPOOL_BEFORE ? Tile.GRASS : tile + 1);
      }
    }
  }

  /**
   * The next generation. The map can be changed on the way: a new fungus (0x91) does not count yet as a neighbour, a
   * dying one (0x96) still does.
   */
  private void startGeneration(Effect effect) {
    final Colony colony = effect.getDetail(Colony.class);
    Area living = null;
    final int[] cells =
        getCellNumbers(effect.getCellX(), effect.getCellY(), colony.getAreaWidth(), colony.getAreaHeight());
    for (final int cell : cells) {
      if (isLivingNext(cell)) {
        final Area here = Area.ofCell(cell % Position.MAP_CELLS, Bits.signed8(cell / Position.MAP_CELLS));
        living = living == null ? here : living.include(here);
      }
    }
    if (living == null) {
      endColony(effect);
    } else if (Fixes.isActive(CORRECTION)) {
      final Area area = living.withNeighbours();
      setLastArea(effect, getArea(effect).include(area));
      setArea(effect, area);
    } else {
      setAreasAsOriginal(effect, living);
    }
  }

  /**
   * Nothing lives any more. The original ends the colony at once, so the fungus that died last never decays and kills
   * for ever. With the correction the colony goes on until the next generation finds no fungus tile left.
   */
  private void endColony(Effect effect) {
    if (Fixes.isActive(CORRECTION) && hasFungusTile(effect)) {
      setLastArea(effect, getArea(effect));
    } else {
      effect.setOwner(0);
    }
  }

  private boolean hasFungusTile(Effect effect) {
    final Colony colony = effect.getDetail(Colony.class);
    return IntStream.of(
            getCellNumbers(effect.getCellX(), effect.getCellY(), colony.getAreaWidth(), colony.getAreaHeight()))
        .map(context::getTileAt)
        .anyMatch(tile -> tile >= Tile.YOUNG_FUNGUS && tile <= Tile.WHIRLPOOL_BEFORE);
  }

  /**
   * Decides about one cell, changes its tile and tells whether fungus lives there in the next generation.
   */
  private boolean isLivingNext(int cell) {
    final int tileClass = getTileClass(cell);
    if (TileFlag.FUNGUS.isIn(tileClass)) {
      final int neighbours = countNeighbours(cell);
      if (neighbours == 2 || neighbours == 3) {
        return true;
      }
      context.setTile(cell, Tile.FUNGUS_LAST);
      return false;
    }
    final boolean open =
        TileFlag.isAnyIn(tileClass, TileFlag.FLAT, TileFlag.FARMLAND_1, TileFlag.FARMLAND_2, TileFlag.SCORCHED);
    if (open && countNeighbours(cell) == 3) {
      context.setTile(cell, Tile.YOUNG_FUNGUS);
      return true;
    }
    return false;
  }

  private int countNeighbours(int cell) {
    final int x = cell % Position.MAP_CELLS;
    final int y = cell / Position.MAP_CELLS;
    int count = 0;
    for (int row = y - 1; row <= y + 1; row++) {
      for (int column = x - 1; column <= x + 1; column++) {
        final boolean self = row == y && column == x;
        if (!self && isCounted(column, row) && getTileClass(getCellNumber(column, row)) == ONLY_FUNGUS) {
          count++;
        }
      }
    }
    return count;
  }

  /**
   * The original takes a cell outside the map for one, too.
   */
  private static boolean isCounted(int x, int y) {
    return !Fixes.isActive(CORRECTION) || x >= 0 && x < Position.MAP_CELLS && y >= 0 && y < Position.MAP_CELLS;
  }

  private static int getCellNumber(int x, int y) {
    return Math.floorMod(y * Position.MAP_CELLS + x, ADDRESSABLE_CELLS);
  }

  /**
   * The cells of an area, row by row; width and height: the distance to its last column and row.
   */
  private static int[] getCellNumbers(int left, int top, int width, int height) {
    final int firstX = Fixes.isActive(CORRECTION) ? Bits.signed8(left) : left % Position.MAP_CELLS;
    final int firstY = Bits.signed8(top);
    return IntStream.rangeClosed(firstY, firstY + height)
        .flatMap(
            y ->
                IntStream.rangeClosed(firstX, firstX + width)
                    .filter(x -> isCounted(x, y))
                    .map(x -> getCellNumber(x, y)))
        .toArray();
  }

  private int getTileClass(int cell) {
    return processTables.getTileClass()[context.getTileAt(cell)];
  }

  // -- the areas in the effect record --------------------------------------------------------------------------------

  /**
   * The area of the next generation. It may come from a saved game without the correction, then a part of it can lie
   * outside the map.
   */
  private static Area getArea(Effect effect) {
    final Colony colony = effect.getDetail(Colony.class);
    final int left = Bits.signed8(effect.getCellX());
    final int top = Bits.signed8(effect.getCellY());
    final int last = Position.MAP_CELLS - 1;
    return new Area(
        Math.max(left, 0),
        Math.max(top, 0),
        Math.min(left + colony.getAreaWidth(), last),
        Math.min(top + colony.getAreaHeight(), last));
  }

  private static void setArea(Effect effect, Area area) {
    final Colony colony = effect.getDetail(Colony.class);
    effect.setCellX(area.left());
    effect.setCellY(area.top());
    colony.setAreaWidth(area.right() - area.left());
    colony.setAreaHeight(area.bottom() - area.top());
  }

  private static void setLastArea(Effect effect, Area area) {
    final Colony colony = effect.getDetail(Colony.class);
    effect.setFineX(area.left());
    effect.setFineY(area.top());
    colony.setLastAreaWidth(area.right() - area.left());
    colony.setLastAreaHeight(area.bottom() - area.top());
  }

  private static void setAreasAsOriginal(Effect effect, Area living) {
    final Colony colony = effect.getDetail(Colony.class);
    final int left = Math.max(living.left() - 1, 0);
    effect.setFineX(Math.min(left, effect.getCellX()));
    effect.setCellX(left);
    final int width = Bits.unsignedByte(2 * living.right() - left); // (counts the last column twice)
    colony.setLastAreaWidth(Math.max(width, colony.getAreaWidth()));
    colony.setAreaWidth(width);
    if (Bits.signed8(width + left) >= Position.MAP_CELLS) {
      colony.setAreaWidth(Position.MAP_CELLS - 1 - left);
    }
    final int top = Math.max(living.top() - 1, 0);
    effect.setFineY(Math.min(top, effect.getCellY()));
    effect.setCellY(top);
    final int height = Bits.unsignedByte(living.bottom() - top + 1);
    colony.setLastAreaHeight(Math.max(height, colony.getAreaHeight()));
    colony.setAreaHeight(height);
    if (Bits.signed8(height + top) >= Position.MAP_CELLS) {
      colony.setAreaHeight(Position.MAP_CELLS - 1 - left); // (left instead of top)
    }
  }
}
