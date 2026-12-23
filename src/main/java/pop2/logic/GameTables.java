package pop2.logic;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The numbers behind the rules of the game: how much mana and growth a settlement gives, which tile is what, how fights
 * are rewarded. They are read from the original's files, not written in this program.
 *
 * <p>Static game tables, read at run time from the user's own POP2.EXE (the table block is found by the mana-per-size
 * row 1, 2, 3 ... 17, 40, 100). DATA\LAND{n}.DAT is loaded over its first 762 bytes per world type.
 */
public final class GameTables {

  /**
   * Greek, Japanese, Egyptian and Wild West.
   */
  public static final int WORLD_TYPES = 4;

  /**
   * Offset of the code segment 01BA relative to the table block.
   */
  private static final int CODE_DELTA = -0x2A470 + 0x180;

  private final byte[] exe;
  private final int tableBase;
  private final int[] tileClass;
  private final int[] releaseCells;
  private final int[] sizeByCount;
  private final int[][] settlementParts;
  private final int[] settlementPartCells;
  private final int[] scanCells;
  private int[] mana;
  private int[] growth;
  private int[] threshold;
  private int[] releaseDivisor;
  private int[] battleReward;
  private int[] payPeriod;
  private final Path dataDir;
  private int world = -1;

  public GameTables(Path gameDir, int world) {
    try {
      exe = Files.readAllBytes(gameDir.resolve("POP2.EXE"));
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
    dataDir = gameDir.resolve("DATA");
    // The block is found by the MANA table at its start: one word per settlement size, 1 to 17, 40, 100.
    final byte[] signature = new byte[2 * Table.SIZES];
    for (int index = 0; index < Table.SIZES; index++) {
      final int value = index < 17 ? index + 1 : index == 17 ? 40 : 100;
      signature[2 * index] = (byte) value;
    }
    tableBase = Bits.findBytes(exe, signature);
    if (tableBase < 0) {
      throw new IllegalStateException("settlement table block not found in POP2.EXE");
    }
    setWorld(world);
    tileClass = getEntries(Table.TILE_CLASS);
    releaseCells = getEntries(Table.RELEASE_CELLS);
    sizeByCount = getEntries(Table.SIZE_BY_COUNT);
    settlementParts = getRecords(Table.SETTLEMENT_PARTS);
    settlementPartCells = getEntries(Table.SETTLEMENT_PART_CELLS);
    scanCells = getEntries(Table.SCAN);
  }

  /**
   * The first 762 bytes of the block come from DATA\LAND{world}.DAT; per world type the mana of the two largest sizes,
   * the fight divisor of the largest and the battle rewards differ.
   */
  void setWorld(int worldType) {
    worldType %= WORLD_TYPES;
    if (worldType == world) {
      return;
    }
    final Path landFile = dataDir.resolve("LAND" + worldType + ".DAT");
    if (Files.exists(landFile)) {
      try {
        final byte[] land = Files.readAllBytes(landFile);
        System.arraycopy(land, 0, exe, tableBase, land.length);
      } catch (IOException failure) {
        throw new UncheckedIOException(failure);
      }
    }
    world = worldType;
    mana = getEntries(Table.MANA);
    growth = getEntries(Table.GROWTH);
    threshold = getEntries(Table.THRESHOLD);
    releaseDivisor = getEntries(Table.RELEASE_DIVISOR);
    battleReward = getEntries(Table.BATTLE_REWARD);
    payPeriod = getEntries(Table.PAY_PERIOD);
  }

  /**
   * The single value (or the first entry) of a table of the block.
   */
  int getValue(Table table) {
    return getEntry(table, 0);
  }

  /**
   * Entry number index of a table of the block (records counted through).
   */
  public int getEntry(Table table, int index) {
    return getEntryAtOffset(table, index * table.getUnit().getSize());
  }

  /**
   * Field number field of record number record.
   */
  int getEntry(Table table, int record, int field) {
    return getEntry(table, record * table.getFieldCount() + field);
  }

  /**
   * The entry at byteOffset bytes into the table: for indexes the original keeps in bytes (a hero's type x 2, a command
   * number x 2, a process state), and for the places where it reads past the end or between the entries.
   */
  int getEntryAtOffset(Table table, int byteOffset) {
    return ExeTable.getEntryAtOffset(exe, tableBase, table, byteOffset);
  }

  /**
   * All entries of a table of the block (a list up to its end mark).
   */
  public int[] getEntries(Table table) {
    return ExeTable.getEntries(exe, tableBase, table);
  }

  /**
   * All records of a table of the block, each with its fields.
   */
  public int[][] getRecords(Table table) {
    return ExeTable.getRecords(exe, tableBase, table);
  }

  /**
   * The single value (or the first entry) of a table of the code segment.
   */
  int getValue(CodeTable table) {
    return getEntry(table, 0);
  }

  /**
   * Entry number index of a table of the code segment.
   */
  int getEntry(CodeTable table, int index) {
    return getEntryAtOffset(table, index * table.getUnit().getSize());
  }

  /**
   * Field number field of record number record.
   */
  public int getEntry(CodeTable table, int record, int field) {
    return getEntry(table, record * table.getFieldCount() + field);
  }

  /**
   * The entry at byteOffset bytes into the table (see entryAtOffset of the block).
   */
  int getEntryAtOffset(CodeTable table, int byteOffset) {
    return ExeTable.getEntryAtOffset(exe, getCodeBase(), table, byteOffset);
  }

  /**
   * All entries of a table of the code segment (a list up to its end mark).
   */
  int[] getEntries(CodeTable table) {
    return ExeTable.getEntries(exe, getCodeBase(), table);
  }

  /**
   * All records of a table of the code segment, each with its fields.
   */
  int[][] getRecords(CodeTable table) {
    return ExeTable.getRecords(exe, getCodeBase(), table);
  }

  /**
   * Where the code segment 01BA starts in exe.
   */
  int getCodeBase() {
    return tableBase + CODE_DELTA;
  }

  byte[] getExe() {
    return exe;
  }

  int[] getTileClass() {
    return tileClass;
  }

  int[] getReleaseCells() {
    return releaseCells;
  }

  int[] getSizeByCount() {
    return sizeByCount;
  }

  int[][] getSettlementParts() {
    return settlementParts;
  }

  int[] getSettlementPartCells() {
    return settlementPartCells;
  }

  int[] getScanCells() {
    return scanCells;
  }

  int[] getMana() {
    return mana;
  }

  int[] getGrowth() {
    return growth;
  }

  int[] getThreshold() {
    return threshold;
  }

  int[] getReleaseDivisor() {
    return releaseDivisor;
  }

  int[] getBattleReward() {
    return battleReward;
  }

  int[] getPayPeriod() {
    return payPeriod;
  }
}
