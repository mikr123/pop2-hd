package pop2.logic;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The numbers behind the movement of the walkers: in which order they search the cells around them, how they go around
 * obstacles, how fast they are and which animation they show. Read from POP2.EXE and DATA\HSEQ.ANI.
 */
public final class WalkerTables {

  /**
   * Search list of a walker looking for a target: 48 (dx, dy).
   */
  private final int[] searchDx = new int[Table.SEARCH_LIST.getCount()];

  private final int[] searchDy = new int[Table.SEARCH_LIST.getCount()];

  /**
   * Neighbor list for wandering: 16 entries (two rounds of 8).
   */
  private final int[] neighbourDx = new int[Table.NEIGHBOUR_LIST.getCount()];

  private final int[] neighbourDy = new int[Table.NEIGHBOUR_LIST.getCount()];

  /**
   * Roads: two overlapping words of Table.ROAD_WEIGHT per neighbor entry.
   */
  private final int[] roadWeight0 = new int[Table.ROAD_WEIGHT.getCount()];

  private final int[] roadWeight1 = new int[Table.ROAD_WEIGHT.getCount()];
  private final int roadSpeed;

  /**
   * Detour ring for the path step (16 directions) and its start index per wanted direction.
   */
  private final int[] detourDx = new int[Table.DETOUR_RING.getCount()];

  private final int[] detourDy = new int[Table.DETOUR_RING.getCount()];
  private final int[] reward; // base, leader, hero
  private final int fightDivisor;
  private final int magnetWait;
  private final int ruinTicks;
  private final int strikeShift;
  private final int[] houseBurnSequence;
  private final int[] fourNeighbours;
  private final int[] tileFlags;
  private final byte[] sequenceData;
  private final GameTables gameTables;
  private final int[] detourStart = new int[Table.DETOUR_START.getCount() * Table.DETOUR_START.getFieldCount()];

  public WalkerTables(GameTables gameTables, Path gameDir) {
    this.gameTables = gameTables;
    int[] words = gameTables.getEntries(Table.SEARCH_LIST);
    for (int index = 0; index < words.length; index++) {
      final CellOffset offset = CellOffset.ofPacked(words[index]);
      searchDx[index] = offset.dx();
      searchDy[index] = offset.dy();
    }
    words = gameTables.getEntries(Table.NEIGHBOUR_LIST);
    for (int index = 0; index < words.length; index++) {
      final CellOffset offset = CellOffset.ofPacked(words[index]);
      neighbourDx[index] = offset.dx();
      neighbourDy[index] = offset.dy();
      roadWeight0[index] = gameTables.getEntry(Table.ROAD_WEIGHT, index);
      // the original also reads each weight one byte later
      roadWeight1[index] = gameTables.getEntryAtOffset(Table.ROAD_WEIGHT, index * ExeTable.Unit.WORD.getSize() + 1);
    }
    roadSpeed = gameTables.getValue(CodeTable.ROAD_SPEED);
    final int[][] detourRing = gameTables.getRecords(Table.DETOUR_RING);
    for (int index = 0; index < detourRing.length; index++) {
      detourDx[index] = detourRing[index][0];
      detourDy[index] = detourRing[index][1];
    }
    for (int stepX = -1; stepX <= 1; stepX++) {
      for (int stepY = -1; stepY <= 1; stepY++) {
        detourStart[(stepX + 1) * 3 + stepY + 1] = gameTables.getEntry(Table.DETOUR_START, stepX + 1, stepY + 1) / 4;
      }
    }
    reward = gameTables.getEntries(Table.WALKER_REWARD);
    final int tableDivisor = gameTables.getValue(CodeTable.FIGHT_DIVISOR);
    fightDivisor = tableDivisor != 0 ? tableDivisor : 100;
    magnetWait = gameTables.getValue(CodeTable.MAGNET_WAIT);
    houseBurnSequence = gameTables.getEntries(CodeTable.HOUSE_BURN_SEQUENCE);
    ruinTicks = gameTables.getValue(CodeTable.RUIN_TICKS);
    strikeShift = gameTables.getValue(CodeTable.STRIKE_SHIFT);
    fourNeighbours = gameTables.getEntries(CodeTable.NEIGHBOURS);
    tileFlags = gameTables.getEntries(Table.TILE_FLAGS);
    try {
      sequenceData = Files.readAllBytes(gameDir.resolve("DATA").resolve("HSEQ.ANI"));
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
  }

  int getDetourStart(int stepX, int stepY) {
    return detourStart[(stepX + 1) * 3 + stepY + 1];
  }

  /**
   * Number of search-list entries - 1 for a walker's range byte (+0x18, a byte offset into SEARCH_COUNT): 7 / 23 / 47.
   */
  int getSearchCount(int rangeIndex) {
    return gameTables.getEntryAtOffset(Table.SEARCH_COUNT, rangeIndex);
  }

  /**
   * A word of the animation sequences (big endian, signed); -1 beyond the file.
   */
  int getSequenceWord(int address) {
    if (address + 2 > sequenceData.length) {
      return -1;
    }
    return Bits.signedWordBigEndian(sequenceData, address);
  }

  /**
   * Advance the animation by one entry; false when it ended (and loop is false).
   */
  boolean stepAnimation(GameObject object, boolean loop) {
    int nextStep = object.getAnimation() + 4;
    final int entry = getSequenceWord(nextStep);
    if (entry < 0) {
      if (!loop) {
        return false;
      }
      nextStep = Bits.unsignedWord(nextStep + entry);
    }
    object.setAnimation(nextStep);
    return true;
  }

  int[] getSearchDx() {
    return searchDx;
  }

  int[] getSearchDy() {
    return searchDy;
  }

  int[] getNeighbourDx() {
    return neighbourDx;
  }

  int[] getNeighbourDy() {
    return neighbourDy;
  }

  int[] getRoadWeight0() {
    return roadWeight0;
  }

  int[] getRoadWeight1() {
    return roadWeight1;
  }

  int getRoadSpeed() {
    return roadSpeed;
  }

  int[] getDetourDx() {
    return detourDx;
  }

  int[] getDetourDy() {
    return detourDy;
  }

  int[] getReward() {
    return reward;
  }

  int getFightDivisor() {
    return fightDivisor;
  }

  int getMagnetWait() {
    return magnetWait;
  }

  int getRuinTicks() {
    return ruinTicks;
  }

  int getStrikeShift() {
    return strikeShift;
  }

  int[] getHouseBurnSequence() {
    return houseBurnSequence;
  }

  int[] getFourNeighbours() {
    return fourNeighbours;
  }

  int[] getTileFlags() {
    return tileFlags;
  }
}
