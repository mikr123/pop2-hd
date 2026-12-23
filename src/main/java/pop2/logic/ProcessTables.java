package pop2.logic;

import java.util.Arrays;
import java.util.BitSet;
import java.util.List;

/**
 * The numbers behind the effects: how long, how strong, how far and with which pictures a whirlwind, a volcano, a storm
 * and the others act. Read once from POP2.EXE (its tables and its code segment) and then only asked.
 */
public final class ProcessTables {

  /**
   * Lightning spots when BOLT_COUNT is 0.
   */
  private static final int DEFAULT_BOLT_SPOTS = 9;

  static final int ROCK_RARE = Table.BATHOLITH_RAISE.getOffset() - Table.SCATTER.getOffset();
  private final int[] tileFlags; // per tile (Table.TILE_FLAGS)
  private final int[][] quakeNext;
  private final int[] quakeHeal;
  private final int[] quakeDirections;
  private final int quakeBase;
  private final int quakeInterval;
  private final int quakeReload;
  private final int quakeHealTicks;
  private final int[] tileClass;
  private final int[] whirlpoolCells;
  private final int[] whirlpoolCorners;
  private final int[] whirlpoolMoves;
  private final int whirlpoolBase;
  private final int whirlpoolInterval;
  private final int[][] volcanoStages;
  private final List<VolcanoVent> volcanoVents;
  private final int lastVolcanoStage;
  private final int eruptColumns;
  private final int[][] craterCracks; // (offset, slope nibble, new tile)
  private final int lavaCount;
  private final int[][] lavaStarts;
  private final int[] lavaAnimation;
  private final int[] lavaFlat;
  private final int lavaDelay;
  private final int[] lavaAhead;
  private final int[] lavaBehind;
  private final int[][] lavaPush;
  private final int lavaPushSpeed;

  /**
   * The code segment 01BA, 64 KB (the vent loop reads past its table into the code).
   */
  private final int bombBase;

  private final int[] basaltStep;
  private final int basaltDelay;
  private final int basaltBase;
  private final int cloudLife;
  private final int boltSpotCount;
  private final int[][] boltSpots;
  private final int[] fireNear;
  private final int[] fireVelocity;
  private final int fireBase;
  private final int fireSpeed;
  private final int[] fireSpots;
  private final int whirlwindBase;
  private final int whirlwindSpeed;
  private final int whirlwindPoolChance;
  private final int[] whirlwindDrop;
  private final int stormCount;
  private final int stormBase;
  private final int stormChance;
  private final int stormDuration;
  private final int windLife;
  private final int windSpeed;
  private final int[] windDirections;
  private final int[] windKeep;
  private final int batholithRaise;
  private final int rockSize;
  private final int[] rockAnimations;
  private final int treeRecover;
  private final int treeRot;
  private final int[] wallNeighbours;
  private final int[][] wallShapes;
  private final int[] roadNeighbours;
  private final int[] roadOpposite;
  private final int[] roadTile;
  private final int[] roadRetile;
  private final int[] roadMask;
  private final int[] roadSlopes;
  private final int[] roadSlopeTiles;

  /**
   * The process states Armageddon ends (their handler is the fire-end handler), one bit per state.
   */
  private final BitSet armageddonStates = new BitSet();

  private final int[] heroClass;
  private final int[][] burstDirections;
  private final int burstBase;
  private final int[] waveStarts;
  private final int waveLife;
  private final int waveSpeed;
  private final int[] waveAnimations;
  private final int[] waveDirections;
  private final int[] waveSides;
  private final int[] scatter;
  private final int plantBase;
  private final int treeCount;
  private final int[] treeAnimations;
  private final int fungusWait;
  private final int fungusSpeed;
  private final int[] fourNeighbours;
  private final GameTables gameTables;

  public ProcessTables(GameTables gameTables) {
    this.gameTables = gameTables;
    tileFlags = gameTables.getEntries(Table.TILE_FLAGS);
    quakeNext = gameTables.getRecords(Table.QUAKE_NEXT);
    quakeHeal = gameTables.getEntries(Table.QUAKE_HEAL);
    quakeDirections = gameTables.getEntries(CodeTable.QUAKE_DIRECTIONS);
    quakeBase = gameTables.getValue(CodeTable.QUAKE_BASE);
    quakeInterval = gameTables.getValue(CodeTable.QUAKE_INTERVAL);
    quakeReload = gameTables.getValue(CodeTable.QUAKE_RELOAD);
    quakeHealTicks = gameTables.getValue(CodeTable.QUAKE_HEAL_TICKS);
    tileClass = gameTables.getTileClass();
    whirlpoolCells = gameTables.getEntries(Table.WHIRLPOOL_CELLS);
    whirlpoolCorners = gameTables.getEntries(Table.WHIRLPOOL_CORNERS);
    whirlpoolMoves = gameTables.getEntries(Table.WHIRLPOOL_MOVES);
    whirlpoolBase = gameTables.getValue(Table.WHIRLPOOL_BASE);
    whirlpoolInterval = gameTables.getValue(Table.WHIRLPOOL_INTERVAL);
    volcanoStages = gameTables.getRecords(CodeTable.VOLCANO_STAGES);
    volcanoVents =
        Arrays.stream(gameTables.getRecords(CodeTable.VOLCANO_VENTS))
            .map(entry -> new VolcanoVent(entry[0], entry[1], entry[2], entry[3]))
            .toList();
    // the stage that ends the growth: the original computes it from the addresses, (end - 2 stages - start) / 4
    lastVolcanoStage = CodeTable.VOLCANO_STAGES.getCount() - 2;
    eruptColumns = gameTables.getValue(CodeTable.ERUPT_COLUMNS) + 1;
    final int[][] cracks = gameTables.getRecords(CodeTable.CRATER_CRACKS);
    craterCracks = new int[cracks.length][];
    for (int index = 0; index < cracks.length; index++) {
      craterCracks[index] =
          new int[] {cracks[index][0], Bits.unsignedByte(cracks[index][1]), Bits.unsignedByte(cracks[index][2])};
    }
    lavaCount = gameTables.getValue(CodeTable.LAVA_COUNT);
    lavaStarts = gameTables.getRecords(CodeTable.LAVA_STARTS);
    lavaAnimation = gameTables.getEntries(CodeTable.LAVA_ANIMATION);
    lavaFlat = gameTables.getEntries(CodeTable.LAVA_FLAT);
    lavaAhead = gameTables.getEntries(CodeTable.LAVA_AHEAD);
    lavaBehind = gameTables.getEntries(CodeTable.LAVA_BEHIND);
    lavaPush = gameTables.getRecords(CodeTable.LAVA_PUSH);
    lavaDelay = gameTables.getValue(CodeTable.LAVA_DELAY);
    lavaPushSpeed = gameTables.getValue(CodeTable.LAVA_PUSH_SPEED);
    bombBase = gameTables.getValue(CodeTable.BOMB_BASE);
    basaltStep = gameTables.getEntries(Table.BASALT_STEP);
    basaltDelay = gameTables.getValue(Table.BASALT_DELAY);
    basaltBase = gameTables.getValue(Table.BASALT_BASE);
    cloudLife = gameTables.getValue(CodeTable.CLOUD_LIFE);
    final int boltCount = gameTables.getValue(Table.BOLT_COUNT);
    boltSpotCount = boltCount != 0 ? boltCount : DEFAULT_BOLT_SPOTS;
    boltSpots = gameTables.getRecords(Table.BOLT_SPOTS);
    fireNear = gameTables.getEntries(Table.FIRE_NEAR);
    fireVelocity = gameTables.getEntries(Table.FIRE_VELOCITY);
    fireBase = gameTables.getValue(CodeTable.FIRE_BASE);
    fireSpeed = gameTables.getValue(CodeTable.FIRE_SPEED);
    fireSpots = gameTables.getEntries(CodeTable.FIRE_SPOTS);
    whirlwindBase = gameTables.getValue(CodeTable.FIRE_BASE);
    whirlwindSpeed = Bits.unsignedByte(gameTables.getValue(CodeTable.WHIRLWIND_SPEED));
    whirlwindPoolChance = gameTables.getValue(Table.WHIRLWIND_POOL_CHANCE);
    whirlwindDrop = gameTables.getEntries(Table.WHIRLWIND_DROP);
    stormCount = gameTables.getValue(Table.STORM_COUNT);
    stormBase = gameTables.getValue(Table.STORM_BASE);
    stormChance = gameTables.getValue(Table.STORM_CHANCE);
    stormDuration = gameTables.getValue(Table.STORM_DURATION);
    windLife = gameTables.getValue(CodeTable.WIND_LIFE);
    windSpeed = Bits.unsignedByte(gameTables.getValue(CodeTable.WIND_SPEED));
    windDirections = gameTables.getEntries(CodeTable.WIND_DIRECTIONS);
    windKeep = gameTables.getEntries(CodeTable.WIND_KEEP);
    batholithRaise = gameTables.getValue(Table.BATHOLITH_RAISE);
    rockSize = Bits.unsignedByte(gameTables.getValue(Table.ROCK_SIZE));
    rockAnimations = gameTables.getEntries(Table.ROCK_ANIMATIONS);
    wallNeighbours = gameTables.getEntries(Table.WALL_NEIGHBOURS);
    roadNeighbours = gameTables.getEntries(Table.ROAD_NEIGHBOURS);
    waveAnimations = gameTables.getEntries(Table.WAVE_ANIMATIONS);
    treeRecover = gameTables.getValue(Table.TREE_RECOVER);
    treeRot = gameTables.getValue(Table.TREE_ROT);
    wallShapes = gameTables.getRecords(Table.WALL_SHAPES);
    for (final int[] wallShape : wallShapes) {
      wallShape[1] = Bits.unsignedByte(wallShape[1]); // (the tile is the low byte)
    }
    roadOpposite = gameTables.getEntries(Table.ROAD_OPPOSITE);
    roadTile = gameTables.getEntries(Table.ROAD_TILE);
    roadRetile = gameTables.getEntries(Table.ROAD_RETILE);
    roadMask = gameTables.getEntries(Table.ROAD_MASK);
    roadSlopes = gameTables.getEntries(Table.ROAD_SLOPES);
    roadSlopeTiles = gameTables.getEntries(Table.ROAD_SLOPE_TILES);
    final int[] handlers = gameTables.getEntries(CodeTable.PROCESS_HANDLERS);
    for (int index = 0; index < handlers.length; index++) {
      if (handlers[index] == CodeTable.FIRE_END_HANDLER.getOffset()) {
        armageddonStates.set(
            index * ExeTable.Unit.WORD.getSize()); // (a process state is the byte offset of its handler)
      }
    }
    heroClass = gameTables.getEntries(CodeTable.HERO_CLASS);
    burstDirections = gameTables.getRecords(Table.BURST_DIRECTIONS);
    waveDirections = gameTables.getEntries(Table.WAVE_DIRECTIONS);
    waveSides = gameTables.getEntries(Table.WAVE_SIDES);
    burstBase = gameTables.getValue(Table.BURST_BASE);
    waveStarts = gameTables.getEntries(Table.WAVE_STARTS);
    waveLife = gameTables.getValue(Table.WAVE_LIFE);
    waveSpeed = gameTables.getValue(Table.WAVE_SPEED);
    scatter = gameTables.getEntries(Table.SCATTER);
    plantBase = gameTables.getValue(Table.PLANT_BASE);
    treeCount = gameTables.getValue(Table.TREE_COUNT);
    treeAnimations = gameTables.getEntries(Table.TREE_ANIMATIONS);
    fungusWait = gameTables.getValue(Table.FUNGUS_WAIT);
    fungusSpeed = Bits.unsignedByte(gameTables.getValue(Table.FUNGUS_SPEED));
    fourNeighbours = gameTables.getEntries(CodeTable.NEIGHBOURS);
  }

  /**
   * The entry at byteOffset bytes into a table of the code segment (for indexes the original keeps in bytes, such as a
   * hero's type x 2).
   */
  int getEntryAtOffset(CodeTable table, int byteOffset) {
    return gameTables.getEntryAtOffset(table, byteOffset);
  }

  /**
   * The single value of a table of the code segment.
   */
  int getValue(CodeTable table) {
    return gameTables.getValue(table);
  }

  /**
   * Whether Armageddon ends a process in this state (its handler is the fire-end handler).
   */
  boolean isArmageddonState(ObjectState state) {
    return state != ObjectState.UNKNOWN && armageddonStates.get(state.getCode());
  }

  int[] getTileFlags() {
    return tileFlags;
  }

  int[][] getQuakeNext() {
    return quakeNext;
  }

  int[] getQuakeHeal() {
    return quakeHeal;
  }

  int[] getQuakeDirections() {
    return quakeDirections;
  }

  int getQuakeBase() {
    return quakeBase;
  }

  int getQuakeInterval() {
    return quakeInterval;
  }

  int getQuakeReload() {
    return quakeReload;
  }

  int getQuakeHealTicks() {
    return quakeHealTicks;
  }

  int[] getTileClass() {
    return tileClass;
  }

  int[] getWhirlpoolCells() {
    return whirlpoolCells;
  }

  int[] getWhirlpoolCorners() {
    return whirlpoolCorners;
  }

  int[] getWhirlpoolMoves() {
    return whirlpoolMoves;
  }

  int getWhirlpoolBase() {
    return whirlpoolBase;
  }

  int getWhirlpoolInterval() {
    return whirlpoolInterval;
  }

  int[][] getVolcanoStages() {
    return volcanoStages;
  }

  List<VolcanoVent> getVolcanoVents() {
    return volcanoVents;
  }

  int getLastVolcanoStage() {
    return lastVolcanoStage;
  }

  int getEruptColumns() {
    return eruptColumns;
  }

  int[][] getCraterCracks() {
    return craterCracks;
  }

  int getLavaCount() {
    return lavaCount;
  }

  int[][] getLavaStarts() {
    return lavaStarts;
  }

  int[] getLavaAnimation() {
    return lavaAnimation;
  }

  int[] getLavaFlat() {
    return lavaFlat;
  }

  int getLavaDelay() {
    return lavaDelay;
  }

  int[] getLavaAhead() {
    return lavaAhead;
  }

  int[] getLavaBehind() {
    return lavaBehind;
  }

  int[][] getLavaPush() {
    return lavaPush;
  }

  int getLavaPushSpeed() {
    return lavaPushSpeed;
  }

  int getBombBase() {
    return bombBase;
  }

  int[] getBasaltStep() {
    return basaltStep;
  }

  int getBasaltDelay() {
    return basaltDelay;
  }

  int getBasaltBase() {
    return basaltBase;
  }

  int getCloudLife() {
    return cloudLife;
  }

  int getBoltSpotCount() {
    return boltSpotCount;
  }

  int[][] getBoltSpots() {
    return boltSpots;
  }

  int[] getFireNear() {
    return fireNear;
  }

  int[] getFireVelocity() {
    return fireVelocity;
  }

  int getFireBase() {
    return fireBase;
  }

  int getFireSpeed() {
    return fireSpeed;
  }

  int[] getFireSpots() {
    return fireSpots;
  }

  int getWhirlwindBase() {
    return whirlwindBase;
  }

  int getWhirlwindSpeed() {
    return whirlwindSpeed;
  }

  int getWhirlwindPoolChance() {
    return whirlwindPoolChance;
  }

  int[] getWhirlwindDrop() {
    return whirlwindDrop;
  }

  int getStormCount() {
    return stormCount;
  }

  int getStormBase() {
    return stormBase;
  }

  int getStormChance() {
    return stormChance;
  }

  int getStormDuration() {
    return stormDuration;
  }

  int getWindLife() {
    return windLife;
  }

  int getWindSpeed() {
    return windSpeed;
  }

  int[] getWindDirections() {
    return windDirections;
  }

  int[] getWindKeep() {
    return windKeep;
  }

  int getBatholithRaise() {
    return batholithRaise;
  }

  int getRockSize() {
    return rockSize;
  }

  int[] getRockAnimations() {
    return rockAnimations;
  }

  int getTreeRecover() {
    return treeRecover;
  }

  int getTreeRot() {
    return treeRot;
  }

  int[] getWallNeighbours() {
    return wallNeighbours;
  }

  int[][] getWallShapes() {
    return wallShapes;
  }

  int[] getRoadNeighbours() {
    return roadNeighbours;
  }

  int[] getRoadOpposite() {
    return roadOpposite;
  }

  int[] getRoadTile() {
    return roadTile;
  }

  int[] getRoadRetile() {
    return roadRetile;
  }

  int[] getRoadMask() {
    return roadMask;
  }

  int[] getRoadSlopes() {
    return roadSlopes;
  }

  int[] getRoadSlopeTiles() {
    return roadSlopeTiles;
  }

  int[] getHeroClass() {
    return heroClass;
  }

  int[][] getBurstDirections() {
    return burstDirections;
  }

  int getBurstBase() {
    return burstBase;
  }

  int[] getWaveStarts() {
    return waveStarts;
  }

  int getWaveLife() {
    return waveLife;
  }

  int getWaveSpeed() {
    return waveSpeed;
  }

  int[] getWaveAnimations() {
    return waveAnimations;
  }

  int[] getWaveDirections() {
    return waveDirections;
  }

  int[] getWaveSides() {
    return waveSides;
  }

  int[] getScatter() {
    return scatter;
  }

  int getPlantBase() {
    return plantBase;
  }

  int getTreeCount() {
    return treeCount;
  }

  int[] getTreeAnimations() {
    return treeAnimations;
  }

  int getFungusWait() {
    return fungusWait;
  }

  int getFungusSpeed() {
    return fungusSpeed;
  }

  int[] getFourNeighbours() {
    return fourNeighbours;
  }
}
