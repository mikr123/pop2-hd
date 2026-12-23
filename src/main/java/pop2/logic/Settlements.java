package pop2.logic;

import static pop2.logic.StateResult.YES;

/**
 * The settlements: founding a house, letting it earn mana and grow in every tick, sending out a walker when it is full,
 * and finding its size from the usable land, the farmland and the walls and outbuildings around it.
 */
public final class Settlements implements SettlementActions {

  /**
   * The cells of the scan list: centre, ring 1 (8), ring 2 (16), ring 3 (24).
   */
  private static final int SCAN_CELLS = 49;

  /**
   * Ring 3 counts only when all of it is usable; the settlement then counts this many cells.
   */
  private static final int FULL_COUNT = 26;

  /**
   * The first size of the large houses (17, 18).
   */
  private static final int FIRST_LARGE_SIZE = 17;

  /**
   * A house counts its land again every so many ticks.
   */
  private static final int SIZE_UPDATE_EVERY = 4;

  private final GameTables gameTables;
  private final GameState gameState;
  private final ObjectTable objects;

  /**
   * The new-farmland buffer behind the scan list in the tables segment; it starts with the EXE's contents and keeps
   * older entries.
   */
  private final int[] farmBuffer;

  /**
   * The neutral creatures.
   */
  private NeutralActions neutrals;

  /**
   * The walkers: deciding, upkeep, the step around obstacles, joining.
   */
  private WalkerActions walkers;

  /**
   * A copy of the new-farmland buffer (a GameSnapshot holds it, too).
   */
  int[] copyFarmBuffer() {
    return farmBuffer.clone();
  }

  void restoreFarmBuffer(int[] entries) {
    System.arraycopy(entries, 0, farmBuffer, 0, farmBuffer.length);
  }

  Settlements(GameTables gameTables, GameState gameState, ObjectTable objects) {
    this.gameTables = gameTables;
    this.gameState = gameState;
    this.objects = objects;
    farmBuffer = gameTables.getEntries(Table.FARM_BUFFER);
  }

  /**
   * The roles of the other parts this part uses (they need each other, so they are given after all are built).
   */
  void useActions(NeutralActions neutralsPart, WalkerActions walkersPart) {
    neutrals = neutralsPart;
    walkers = walkersPart;
  }

  private Cell cellAt(int cell) {
    return gameState.getLandMap().getCell(cell);
  }

  /**
   * The original addresses a cell with a 16-bit offset into its data segment: a figure outside the map reads whatever
   * lies there, wrapped at 64 KB (bug list point 74).
   */
  private int getTile(int cell) {
    return cellAt(cell).getTile();
  }

  // -- the tick of a house ---------------------------------------------------------

  /**
   * One tick of a house: its counter runs to the period of its size; then it pays mana, grows, and a walker may move
   * out.
   */
  void tick(Figure house) {
    final int size = house.getSubtype();
    final int owner = house.getOwner();
    int period = gameTables.getPayPeriod()[size];
    if (Fixes.isActive(72)) {
      period = Math.min(period, gameTables.getPayPeriod()[10]); // stages 11-18 pay out as often as stage 10
    }
    if (!house.getSettlement().countTick(period)) {
      return;
    }
    if (!house.isFlag(ObjectFlag.OVERLAY)) {
      final Player player = gameState.getPlayer(owner);
      player.setMana(player.getMana() + gameTables.getMana()[size]);
    }
    final long population = house.getPeople();
    final long grown = population + gameTables.getGrowth()[size];
    final boolean requested = house.isFlag(ObjectFlag.WALKER_REQUESTED);
    house.removeFlags(ObjectFlag.WALKER_REQUESTED);
    // the threshold test is signed: upper word > 0 (as a signed
    // word) or, with upper word 0, lower word > threshold as a signed word
    // (bug list point 53)
    final int high = Bits.getHighWord(grown);
    final int low = Bits.unsignedWord((int) grown);
    boolean overflow =
        (0 < high && high <= Short.MAX_VALUE) || (high == 0 && Bits.signed16(low) > gameTables.getThreshold()[size]);
    if (Fixes.isActive(53)) {
      overflow = Bits.unsigned32(grown) > gameTables.getThreshold()[size];
    }
    if ((requested || overflow) && !gameState.getProgress().isFigureListFull()) {
      final int divisor = gameTables.getReleaseDivisor()[size];
      // 32/16 division: when the quotient would not fit in 16
      // bits, the original first lowers the upper word to d - 1
      long leaving;
      if (Fixes.isActive(53)) {
        leaving = Bits.unsigned32(grown) / divisor;
      } else {
        final int highCapped = high >= divisor ? divisor - 1 : high;
        leaving = Bits.toDword(highCapped, low) / divisor;
      }
      releaseWalker(house, leaving, population);
    } else {
      house.setPeople(grown);
    }
  }

  /**
   * Some people move out as a walker in the first free record; without one the house keeps them and no house releases
   * walkers any more (0xB328).
   */
  private void releaseWalker(Figure house, long leaving, long population) {
    final Figure emigrant = objects.findFreeFigure();
    if (emigrant == null) {
      house.setPeople(population); // the house keeps its people
      gameState.getProgress().setFigureListFull(true);
      return;
    }
    house.setPeople(population - leaving);
    emigrant.clear();
    emigrant.setKind(ObjectKind.WALKER);
    emigrant.setState(ObjectState.DECIDE);
    emigrant.setOwner(house.getOwner());
    emigrant.setCellX(house.getCellX());
    emigrant.setFineX(house.getFineX());
    emigrant.setCellY(house.getCellY());
    emigrant.setFineY(house.getFineY());
    emigrant.getWalker().setSpeed(house.getWalker().getSpeed());
    emigrant.setPeople(leaving);
    emigrant.setGraphicsClass(emigrant.getDefaultGraphicsClass());
    emigrant.setStrength(house.getSubtype());
    emigrant.getWalker().setSearchRange(2 * house.getSubtype());
    emigrant.setOverlaySequence(house.getOverlaySequence());
    emigrant.setFlags(house.getFlags() & ObjectFlag.maskOf(ObjectFlag.LEADER, ObjectFlag.HERO, ObjectFlag.OVERLAY));
    if (emigrant.isFlag(ObjectFlag.LEADER)) {
      gameState.getPlayer(emigrant.getOwner()).setLeader(emigrant); // the new leader
    } else if (emigrant.isFlag(ObjectFlag.HERO)) { // a hero walks out
      emigrant.becomeHero(house.getHeroType());
      final int houseClass = house.getGraphicsClass();
      final int emigrantClass = emigrant.getGraphicsClass();
      house.setGraphicsClass(emigrantClass);
      emigrant.setGraphicsClass(houseClass);
    }
    house.removeFlags(ObjectFlag.LEADER, ObjectFlag.HERO);
    neutrals.appearIfCrowded(emigrant);
    objects.link(emigrant);
  }

  /**
   * A walker settles: it becomes a house of size 0, the land is counted at once.
   */
  @Override
  public boolean found(Figure object) {
    if (object.isFlag(ObjectFlag.HERO)) {
      object.setState(ObjectState.DECIDE);
      object.setKind(ObjectKind.WALKER);
      object.setAnimation(0);
      return false;
    }
    object.setState(ObjectState.SETTLEMENT);
    object.setFineX(Position.CELL_MIDDLE);
    object.setFineY(Position.CELL_MIDDLE);
    object.becomeSettlement(gameState.getProgress().getShortTick());
    object.setSubtype(0);
    if (updateSize(object) <= 0) {
      releaseLand(object, Tile.GRASS);
      object.setState(ObjectState.DECIDE);
      object.setKind(ObjectKind.WALKER);
      object.setAnimation(0);
      return false;
    }
    return true;
  }

  /**
   * State SETTLEMENT: count the size first (a house without land is abandoned and decides at once), then the statistics
   * of the deity and the tick of the house.
   */
  @Override
  public StateResult tickHouse(Figure house) {
    final int oldSize = house.getSubtype();
    if (!house.isKind(ObjectKind.SETTLEMENT) || (isSizeUpdateNeeded(house) && updateSize(house) <= 0)) {
      abandon(house);
      return walkers.decide(house);
    }
    final Settlement settlement = house.getSettlement();
    final Player player = house.getOwnerPlayer();
    if (oldSize == 0 || house.getSubtype() < FIRST_LARGE_SIZE) {
      if (house.getSubtype() != settlement.getLevelledSize()) {
        player.setSettlementToLevel(house);
      }
    }
    if (house.getSignedPeopleLowWord() > player.getSignedStrongestWalkerPeople()) {
      player.setStrongestWalkerPeople(house.getPeopleLowWord());
      player.setStrongestWalker(house);
    }
    if (settlement.getFoundingTick() <= player.getOldestFounding()) {
      player.setOldestFounding(settlement.getFoundingTick());
      player.setOldestSettlement(house);
    }
    player.setSettlements(player.getSettlements() + 1);
    tick(house);
    return YES;
  }

  // -- the settlement size --------------------------------------------------------------

  /**
   * Must the size be counted again this tick: a house of size 0, every house in each fourth tick, or when its own cell
   * is no flat land or farmland any more?
   */
  private boolean isSizeUpdateNeeded(Figure house) {
    if (house.getSubtype() == 0) {
      return true;
    }
    if (house.getSlot() % SIZE_UPDATE_EVERY == gameState.getProgress().getShortTick() % SIZE_UPDATE_EVERY) {
      return true;
    }
    final int cell = house.getCellY() * Position.MAP_CELLS + house.getCellX();
    return !TileFlag.isAnyIn(
        gameTables.getTileClass()[getTile(cell)], TileFlag.FLAT, TileFlag.FARMLAND_1, TileFlag.FARMLAND_2);
  }

  /**
   * Is the cell usable for a settlement: flat land or farmland, no fungus?
   */
  private boolean isSettlementLand(int cell) {
    final int tileClass = gameTables.getTileClass()[getTile(cell)];
    return TileFlag.isAnyIn(tileClass, TileFlag.FLAT, TileFlag.FARMLAND_1, TileFlag.FARMLAND_2, TileFlag.FUNGUS)
        && !TileFlag.FUNGUS.isIn(tileClass);
  }

  /**
   * Counts the settlement land again; returns the new size (0 = none). With apply false nothing changes.
   */
  int updateSize(Figure house, boolean apply) {
    final Count count = new Count(house, apply);
    count.scanRing(1);
    if (count.getCount() == 0) {
      return 0;
    }
    count.scanRing(8);
    if (count.getCount() >= 9) {
      count.scanRing(16);
      if (count.getCount() >= 25) {
        // ring 3 counts only when all of it is usable. The check walks
        // the same list pointer as the counting: when it fails, the
        // pointer stays just behind the first unusable cell (bug list point 47)
        boolean complete = true;
        for (int scanIndex = 25; scanIndex < SCAN_CELLS; scanIndex++) {
          count.setPosition(count.getPosition() + 1);
          final int cell = Position.cellAtOffset(count.getX(), count.getY(), gameTables.getScanCells()[scanIndex]);
          if (cell < 0 || !isSettlementLand(cell) || objects.isKindOnCell(cell, ObjectKind.ROCK)) {
            complete = false;
            break;
          }
        }
        if (complete) {
          count.setPosition(25);
          count.scanRing(24);
          count.setCount(FULL_COUNT);
        }
      }
    }
    final int size = gameTables.getSizeByCount()[count.getCount()];
    if (!apply) {
      return size;
    }
    if (size < house.getSubtype()) {
      // shrinking: give farmland back -- 40 (size < 9) or 24 entries, read
      // from wherever the list pointer stands (bug list point 47)
      final int scanLength = size < 9 ? 40 : 24;
      for (int scanIndex = count.getPosition(); scanIndex < count.getPosition() + scanLength; scanIndex++) {
        final int cell = Position.cellAtOffset(count.getX(), count.getY(), getScanEntry(scanIndex));
        if (cell >= 0 && getTile(cell) == count.getFarmTile()) {
          cellAt(cell).setTile(Tile.GRASS);
        }
      }
    }
    // the cells to become farmland are listed in a buffer behind the scan
    // list (tables 0x784 ...), which keeps older entries behind them
    for (int index = 0; index < count.getNewFarmCount(); index++) {
      final int cell = count.getNewFarm()[index];
      farmBuffer[index] = Position.pack(Bits.unsignedByte(4 * (cell % 64)), cell / 64);
    }
    for (int index = 0; index < count.getNewFarmCount(); index++) {
      cellAt(count.getNewFarm()[index]).setTile(count.getFarmTile());
    }
    for (int index = 0; index < gameTables.getSettlementPartCells().length; index++) {
      final int cell = Position.cellAtOffset(count.getX(), count.getY(), gameTables.getSettlementPartCells()[index]);
      if (cell >= 0) {
        cellAt(cell).setSettlementPart(gameTables.getSettlementParts()[size][index]);
      }
    }
    if (size > 0 && size != house.getSubtype()) {
      house.setSubtype(size);
    }
    return size;
  }

  /**
   * Counts the settlement land again and applies the result; returns the new size (0 = none).
   */
  int updateSize(Figure house) {
    return updateSize(house, true);
  }

  /**
   * Word j of the scan list as the original reads it: the 49 offsets, the end mark, the farmland buffer.
   */
  private int getScanEntry(int scanIndex) {
    if (scanIndex < SCAN_CELLS) {
      return gameTables.getScanCells()[scanIndex];
    }
    if (scanIndex == SCAN_CELLS) {
      return ExeTable.END_MARK;
    }
    return farmBuffer[scanIndex - SCAN_CELLS - 1];
  }

  /**
   * The house's own cell is no longer usable: its people leave as a walker.
   */
  void abandon(Figure house) {
    house.setKind(ObjectKind.WALKER);
    house.setState(ObjectState.DECIDE);
    house.setAnimation(0);
    releaseLand(house, Tile.GRASS);
  }

  /**
   * A house stops being a house: its walls and outbuildings go, its farmland becomes this tile.
   */
  @Override
  public void releaseLand(Figure house, int tileValue) {
    final int farmTile = Tile.farmlandOf(house.getOwner());
    final int cells = gameTables.getReleaseCells()[house.getSubtype()] + 1;
    final int x = house.getCellX();
    final int y = house.getCellY();
    for (int index = 0; index < cells; index++) {
      final int cell = Position.cellAtOffset(x, y, gameTables.getScanCells()[index]);
      if (cell < 0) {
        continue;
      }
      cellAt(cell).removeSettlementPart();
      if (getTile(cell) == farmTile && !TileFlag.FUNGUS.isIn(gameTables.getTileClass()[farmTile])) {
        cellAt(cell).setTile(tileValue);
      }
    }
  }

  /**
   * One counting of the land around a settlement: walks over the cells near it, counts the usable ones and notes which
   * become its farmland. The number decides how big the settlement is. An object of its own, because the counting has a
   * lot of state (the original keeps it in registers and a list pointer).
   */
  private final class Count {

    private final int[] newFarm = new int[SCAN_CELLS];
    private final Figure house;
    private final int x;
    private final int y;
    private final int farmTile;
    private final int enemyFarmBit;
    private final boolean apply;
    private int count;
    private int position;
    private int scanIndex;
    private int newFarmCount;

    Count(Figure house, boolean apply) {
      this.house = house;
      this.apply = apply;
      final int owner = house.getOwner();
      x = house.getCellX();
      y = house.getCellY();
      farmTile = Tile.farmlandOf(owner);
      enemyFarmBit = TileFlag.maskOf(owner == 1 ? TileFlag.FARMLAND_2 : TileFlag.FARMLAND_1);
    }

    void scanRing(int cells) {
      for (int index = 0; index < cells; index++) {
        final int cell = Position.cellAtOffset(x, y, getGameTables().getScanCells()[scanIndex++]);
        position++;
        if (cell < 0 || !isSettlementLand(cell)) {
          continue;
        }
        final int tileClass =
            getGameTables().getTileClass()[getTile(cell)]; // (taken before houses here give their land back)
        boolean blocked = false;
        for (final GameObject object : getObjects().getChain(cell)) {
          if (object instanceof Figure other && other.isKind(ObjectKind.SETTLEMENT) && other != house && apply) {
            abandon(other);
          }
          if (object.isKind(ObjectKind.ROCK)) {
            blocked = true;
            break;
          }
        }
        if (blocked || (tileClass & enemyFarmBit) != 0) {
          continue;
        }
        if (getTile(cell) != farmTile) {
          newFarm[newFarmCount++] = cell;
        }
        count++;
      }
    }

    private int[] getNewFarm() {
      return newFarm;
    }

    private int getX() {
      return x;
    }

    private int getY() {
      return y;
    }

    private int getFarmTile() {
      return farmTile;
    }

    private int getCount() {
      return count;
    }

    private void setCount(int count) {
      this.count = count;
    }

    private int getPosition() {
      return position;
    }

    private void setPosition(int position) {
      this.position = position;
    }

    private int getNewFarmCount() {
      return newFarmCount;
    }
  }

  private GameTables getGameTables() {
    return gameTables;
  }

  private ObjectTable getObjects() {
    return objects;
  }
}
