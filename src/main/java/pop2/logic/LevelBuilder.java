package pop2.logic;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntPredicate;

/**
 * Starts a conquest level or a custom game without a save game. All tables come from POP2.EXE and DATA\CONQUEST.DAT.
 *
 * <ol>
 *   <li>reset: the data segment is cleared up to 0xB386; only both deities' experience (player +0x4E .. +0x59) is kept
 *   <li>the level record: CONQUEST.DAT holds 200 records of 250 bytes, level n uses record n / 5; the five levels of a
 *       record differ only in the seed: (world type &lt;&lt; 16 | seed) + (n % 5) * 727
 *   <li>the landscape: four random walks raise the land corner by corner until a corner reaches height 8 or the walk
 *       leaves the map
 *   <li>forests and rock groups at random places
 *   <li>the deities: papal magnet, mana, settings, the first walkers on the first flat cells from the top left (deity
 *       1) / bottom right (deity 2)
 * </ol>
 */
public final class LevelBuilder {

  private static final int RECORD = 250;
  private static final int SEED_STEP = 727;

  /**
   * Record offset of deity 1's effect availability (+0x3A: deity 2), 36 bytes.
   */
  private static final int AVAIL = 0x16;

  private static final int AVAIL_LEN = 36;

  private final Game game;

  /**
   * In a CONQUEST.DAT record: the world type and the seed of the landscape (words).
   */
  private static final int RECORD_WORLD_TYPE = 0xB6;

  private static final int RECORD_SEED = 0xB8;

  /**
   * The generator of the random walks that raise the landscape (15 bits).
   */
  private static final int WALK_RANDOM_MULTIPLIER = 9377;

  private static final int WALK_RANDOM_INCREMENT = 9439;

  private static final int WALK_RANDOM_RANGE = 32768;

  /**
   * An owner that is no deity: the forests of a new level get no experience bonus.
   */
  private static final int NO_DEITY = 99;

  /**
   * The papal magnets: records of 14 bytes, one per deity.
   */
  private final GameState gameState;

  private final GameTables gameTables;

  /**
   * The random walks: x range, x start, y range, y start.
   */
  private final List<int[]> walks = new ArrayList<>();

  private final int forests;
  private final int rockGroups;
  private final int rocksPerGroup;
  private static final int ROCK_FORMS =
      Table.SCATTER.getOffset() - Table.ROCK_ANIMATIONS.getOffset(); // the code divides by this address difference

  public LevelBuilder(Game game) {
    this.game = game;
    gameState = game.getGameState();
    gameTables = game.getObjectSimulation().getGameTables();
    walks.addAll(List.of(gameTables.getRecords(CodeTable.LANDSCAPE_WALKS)));
    forests = gameTables.getValue(Table.FORESTS);
    rockGroups = gameTables.getValue(Table.ROCK_GROUPS);
    rocksPerGroup = gameTables.getValue(Table.ROCKS_PER_GROUP);
  }

  private int nextRandom() {
    return game.getObjectSimulation().getGameRandom().next();
  }

  // -- 1. reset ---------------------------------------------------------------------
  public void resetSegment(int human) {
    final byte[][] experience = new byte[3][];
    for (int deity = 1; deity <= 2; deity++) {
      experience[deity] = gameState.getPlayer(deity).getProfile();
    }
    gameState.clearForNewLevel();
    for (int deity = 1; deity <= 2; deity++) {
      gameState.getPlayer(deity).setProfile(experience[deity]);
    }
    gameState.getPlayer(1).setControl(human == 1 ? Control.HUMAN : Control.COMPUTER);
    gameState.getPlayer(2).setControl(human == 1 ? Control.COMPUTER : Control.HUMAN);
    for (int deity = 1; deity <= 2; deity++) {
      final Player player = gameState.getPlayer(deity);
      player.setOwner(deity);
      player.setBehaviour(Behaviour.SETTLE);
      player.setStormCloud(null);
    }
    gameState.getScreen().setToolCode(2);
    gameState.getScreen().setLayout(ScreenLayout.NORMAL);
  }

  // -- 2. record ------------------------------------------------------------------------
  public void loadRecord(byte[] conquest, int level) {
    final int recordOffset = RECORD * (level / 5);
    game.loadLevel(conquest, level / 5); // settings, scenario list, strategy lists
    final int world = Bits.wordLittleEndian(conquest, recordOffset + RECORD_WORLD_TYPE);
    final int seed = Bits.wordLittleEndian(conquest, recordOffset + RECORD_SEED);
    final long seed32 = Bits.toDword(world, seed) + (long) (level % 5) * SEED_STEP;
    gameState.getRandom().setState(Bits.unsigned32(seed32));
    gameState.getLevel().setWorldType(world);
    gameTables.setWorld(world); // DATA\LAND<world>.DAT
  }

  // -- 3. landscape ---------------------------------------------------------------------
  public void buildLandscape() {
    final World world = game.getWorld();
    gameState.getLevel().setSeed(gameState.getRandom().getState()); // (seed kept)
    gameState.getLandMap().clear();
    world.updateHeightsFromCells(0, 0, Position.MAP_CELLS, Position.MAP_CELLS);
    for (final int[] walk : walks) {
      final int randomX = nextRandom();
      final int startY = randomX % walk[0] + walk[1];
      final int randomY = nextRandom();
      final int startX = randomY % walk[2] + walk[3];
      // (the code passes them so that the second value is the x of the
      // start and the first the y; the first random number drives x)
      randomWalk(startX, startY, randomX, randomY);
    }
  }

  private static int nextWalkRandom(int state) {
    return (state * WALK_RANDOM_MULTIPLIER + WALK_RANDOM_INCREMENT) % WALK_RANDOM_RANGE;
  }

  /**
   * Raise corner after corner; stop when the walk leaves the map or a corner reaches 8.
   */
  private void randomWalk(int x, int y, int stepRandomX, int stepRandomY) {
    final World world = game.getWorld();
    while (true) {
      stepRandomX = nextWalkRandom(stepRandomX);
      x += stepRandomX % 7 - 3;
      stepRandomY = nextWalkRandom(stepRandomY);
      y += stepRandomY % 7 - 3;
      // counters of the raise routine: calls (0xB35E) and corners (0xB32E)
      gameState.getProgress().addLandChanges(1);
      if (!(0 <= x && x <= 64 && 0 <= y && y <= 64) || world.getHeights()[y][x] >= 8) {
        return;
      }
      final int changed = world.raisePoint(x, y, false);
      gameState.getProgress().addLandChanges(changed - 1);
      gameState.getProgress().setChangedCorners(gameState.getProgress().getChangedCorners() + changed);
      if (world.getHeights()[y][x] >= 8) {
        return;
      }
    }
  }

  // -- 4. forests and rocks -----------------------------------------------------------------
  public void placeForests() {
    final int count = nextRandom() % forests + forests / 2;
    for (int index = 0; index <= count; index++) {
      final int packedPosition = Position.chooseCell(nextRandom());
      game.getProcesses()
          .getLandscape()
          .castTrees(
              NO_DEITY,
              Position.getColumn(packedPosition),
              Position.getRow(packedPosition)); // (no deity: no experience)
    }
  }

  public void placeRockGroups() {
    final int groups = nextRandom() % rockGroups + rockGroups / 2;
    for (int index = 0; index <= groups; index++) {
      final int packedPosition = Position.chooseCell(nextRandom());
      final int random = nextRandom();
      final int rockForm = Bits.evenByte(random % ROCK_FORMS);
      final int rocks = random % rocksPerGroup;
      for (int rockIndex = 0; rockIndex <= rocks; rockIndex++) {
        final int cell = game.getProcesses().getLandscape().getScatterCell(packedPosition, nextRandom());
        if (cell >= 0) {
          game.getProcesses().getLandscape().placeRock(cell, rockForm);
        }
      }
    }
  }

  // -- 5. deities ----------------------------------------------------------------------------
  public void placeDeities(int human) {
    final int[] tileClasses = gameTables.getTileClass();
    for (int deity = 1; deity <= 2; deity++) {
      final Player player = gameState.getPlayer(deity);
      int magnetX = 32;
      int magnetY = 32;
      if (player.isMagnetStartGiven()) {
        magnetX = player.getMagnetStartX();
        magnetY = player.getMagnetStartY();
      }
      placeMagnet(deity, magnetX, magnetY);
      player.takeStartValues();
      gameState.getLevel().setRules(deity, player.getStartRules());
      final int wanted = player.getWantedWalkers();
      if (wanted == 0) {
        continue;
      }
      int made = 0;
      final IntPredicate[] tests = {
        tile -> TileFlag.FLAT.isIn(tileClasses[tile]), tile -> tile != 0
      }; // flat land first, then any land
      search:
      for (final IntPredicate test : tests) {
        for (int index = 0; index < (deity == 1 ? 4094 : 4096); index++) {
          final int cell = deity == 1 ? 1 + index : 4095 - index;
          if (!test.test(gameState.getLandMap().getCell(cell).getTile())) {
            continue;
          }
          final Figure walker = placeWalker(deity, cell);
          if (made == 0 && walker != null) {
            if (deity == human) {
              gameState.getScreen().setView(walker.getCellX() - 4, walker.getCellY() - 4);
            }
            if (!player.isMagnetStartGiven()) { // the first walker leads
              player.setLeader(walker);
              walker.addFlag(ObjectFlag.LEADER);
            }
          }
          made++;
          if (made == wanted) {
            break search;
          }
        }
      }
    }
  }

  private void placeMagnet(int deity, int x, int y) {
    final GameObject magnet = gameState.getMagnets().get(deity);
    gameState.getPlayer(deity).setMagnet(magnet);
    magnet.setCellX(x);
    magnet.setFineX(Position.CELL_MIDDLE);
    magnet.setCellY(y);
    magnet.setFineY(Position.CELL_MIDDLE);
    magnet.setKind(ObjectKind.PAPAL_MAGNET);
    magnet.setOwner(deity);
    magnet.setAnimation(deity == 1 ? Sequence.PAPAL_MAGNET_1 : Sequence.PAPAL_MAGNET_2);
    game.getObjectSimulation().getObjects().link(magnet);
  }

  /**
   * A new walker in the first free record; or null when there is none.
   */
  private Figure placeWalker(int deity, int cell) {
    final ObjectTable objects = game.getObjectSimulation().getObjects();
    final Figure walker = objects.findFreeFigure();
    if (walker != null) {
      walker.becomeWalker(deity, cell % Position.MAP_CELLS, cell / Position.MAP_CELLS);
      objects.link(walker);
    }
    return walker;
  }

  // -- custom game ---------------------------------------------------------
  /**
   * The level record of a custom game: a fixed template from POP2.EXE; both deities get every effect the human deity
   * has been given in the conquest so far (records 0 .. level / 5 OR-ed together); world type and seed are the current
   * ones.
   */
  public byte[] buildCustomRecord(byte[] conquest, int human) {
    final byte[] record = new byte[RECORD];
    final int[] template = gameTables.getEntries(Table.CUSTOM_TEMPLATE);
    for (int index = 0; index < RECORD; index++) {
      record[index] = (byte) template[index];
    }
    final int sourceOffset = human == 1 ? AVAIL : AVAIL + Player.LEVEL_SETTINGS_SIZE;
    for (int recordIndex = 0; recordIndex <= gameState.getLevel().getNumber() / 5; recordIndex++) {
      for (final int targetOffset : new int[] {AVAIL, AVAIL + Player.LEVEL_SETTINGS_SIZE}) {
        for (int index = 0; index < AVAIL_LEN; index++) {
          record[targetOffset + index] |= conquest[RECORD * recordIndex + sourceOffset + index];
        }
      }
    }
    final int seed = (int) gameState.getRandom().getState();
    final int world = gameState.getLevel().getWorldType();
    record[RECORD_SEED] = (byte) seed;
    record[RECORD_SEED + 1] = (byte) (Bits.unsignedWord(seed) / 256);
    record[RECORD_WORLD_TYPE] = (byte) world;
    record[RECORD_WORLD_TYPE + 1] = (byte) (Bits.unsignedWord(world) / 256);
    return record;
  }

  /**
   * A custom game: the custom record, the random generator is not set.
   */
  public byte[] buildCustom(byte[] conquest, int human) {
    gameState.getLevel().setKind(GameKind.CUSTOM);
    gameState.getScreen().setHumanDeity(human);
    resetSegment(human);
    final byte[] record = buildCustomRecord(conquest, human);
    game.loadLevel(record, 0);
    gameState.getLevel().setWorldType(Bits.wordLittleEndian(record, RECORD_WORLD_TYPE));
    gameTables.setWorld(gameState.getLevel().getWorldType());
    buildLandscape();
    placeForests();
    placeRockGroups();
    placeDeities(human);
    game.getWorld().updateHeightsFromCells(0, 0, Position.MAP_CELLS, Position.MAP_CELLS);
    return record;
  }

  /**
   * A conquest level.
   */
  public void buildConquest(byte[] conquest, int level, int human) {
    gameState.getLevel().setKind(GameKind.CONQUEST);
    gameState.getLevel().setNumber(level);
    gameState.getScreen().setHumanDeity(human);
    resetSegment(human);
    loadRecord(conquest, level);
    buildLandscape();
    placeForests();
    placeRockGroups();
    placeDeities(human);
    // (the strategy lists were built with the record, before the map existed --
    // one strategy's slot lies beyond the table and reads a map byte, still 0 then)
    game.getWorld().updateHeightsFromCells(0, 0, Position.MAP_CELLS, Position.MAP_CELLS);
  }
}
