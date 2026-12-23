package pop2.logic;

import static pop2.logic.Bits.signed16;

import java.util.function.IntSupplier;
import java.util.function.ToIntFunction;

/**
 * The opponent played by the computer (and the help for the human with COMPUTER ASSIST): looks at the state of the game
 * and decides which command its deity gives next.
 *
 * <p>The computer deity. Once per tick each deity whose player record says "computer" (+0x1A = 4, or 0x12 = COMPUTER
 * ASSIST) may fill its command slot: reflexes every tick, plans 1-4 every +0x68 ticks (bug list points 31, 32, 35).
 */
public final class ComputerDeity {

  private final int levelEvery;
  private final int knockEvery;
  private final int knockIdx;
  private final int knockIdxMagnet;
  private final int manyHouses;
  private final int modeEvery;
  private final int[] ring;
  private final int[] waterDirections;
  private final int[] modes;
  private final EffectTables effects;

  /**
   * The game's random numbers (the argument names the call site).
   */
  private final ToIntFunction<String> gameRandom;

  /**
   * The second Batholith command is billed as command 72, past the end of the cost table (bug list point 8).
   */
  private static final int BATHOLITH_COMMAND = 50;

  private static final int BATHOLITH_BILLED_CODE = 72;

  /**
   * The people of a strong leader (plans with the papal magnet), of a very strong one.
   */
  private static final int STRONG_LEADER = 0x1000;

  private static final int VERY_STRONG_LEADER = 0x2000;

  private final GameState gameState;
  private final ObjectSimulation objectSimulation;
  private final GameTables gameTables;
  private final int[] tileClasses;
  private final int[] flags;

  /**
   * The mouse pointer (x + y in the original's 320 x 200 coordinates); the original mixes it into plan 1. Without an
   * interface (verification runs) 0.
   */
  private IntSupplier mouseSum = () -> 0;

  void setMouseSum(IntSupplier lowResSum) {
    mouseSum = lowResSum;
  }

  ComputerDeity(
      GameState gameState, ObjectSimulation objectSimulation, EffectTables effects, ToIntFunction<String> random) {
    this.gameState = gameState;
    this.objectSimulation = objectSimulation;
    this.effects = effects;
    this.gameRandom = random;
    gameTables = objectSimulation.getGameTables();
    tileClasses = gameTables.getTileClass();
    flags = objectSimulation.getWalkerTables().getTileFlags();
    levelEvery = gameTables.getValue(Table.AI_LEVEL_EVERY);
    ring = gameTables.getEntries(Table.AI_RING);
    knockEvery = gameTables.getValue(Table.AI_KNOCK_EVERY);
    knockIdx = gameTables.getValue(Table.AI_KNOCK_INDEX);
    knockIdxMagnet = gameTables.getValue(Table.AI_KNOCK_INDEX_MAGNET);
    waterDirections = gameTables.getEntries(Table.AI_WATER_DIRECTIONS);
    manyHouses = gameTables.getValue(Table.AI_MANY_HOUSES);
    modeEvery = gameTables.getValue(CodeTable.AI_MODE_EVERY);
    modes = gameTables.getEntries(CodeTable.AI_MODES);
  }

  private static void setCommand(int[] slot, int command, int x, int y) {
    slot[0] = command;
    slot[1] = x;
    slot[2] = y;
  }

  /**
   * 48B5 (game start): fill each deity's strategy list from the fixed tables of POP2.EXE; a strategy is taken when the
   * deity has the effect. Entry 0 stays as it was (it is never chosen); bug list point 45.
   */
  public static void buildStrategies(GameState gameState, GameTables gameTables) {
    for (int deity = 1; deity <= 2; deity++) {
      final Player player = gameState.getPlayer(deity);
      int entry = 1;
      for (final Table strategies : new Table[] {Table.AI_STRATEGIES, Table.AI_LEADER_STRATEGIES}) {
        final boolean normal = strategies == Table.AI_STRATEGIES;
        int count = normal ? 1 : 0;
        for (final int[] strategy : gameTables.getRecords(strategies)) {
          final int command = strategy[0];
          final int aim = strategy[1];
          final int slot = gameTables.getEntryAtOffset(Table.COMMAND_SLOT, command) / 2;
          if (player.isEffectGiven(slot)) {
            player.setStrategy(entry++, new StrategyEntry(command, aim));
            count++;
          }
        }
        if (normal) {
          player.setStrategyCount(count);
        } else {
          player.setLeaderStrategyCount(count);
        }
      }
      player.setPendingStrategy(0);
    }
  }

  /**
   * The mana the effect of a command costs, as the computer deity checks it: the base cost of its slot (command -> slot
   * by Table.COMMAND_SLOT) without the discount for experience, times 4 because the cost table counts in quarters of
   * mana (EffectTables.MANA_PER_COST_UNIT). A 32-bit number.
   */
  private long calculateCostForCommand(int command) {
    return calculateCostForSlot(effects.getSlotOf(command));
  }

  /**
   * The mana an effect slot costs, as the computer deity checks it: the slot's base cost without the discount for
   * experience, times 4 (the cost table counts in quarters of mana, EffectTables.MANA_PER_COST_UNIT).
   */
  private long calculateCostForSlot(int slot) {
    return (long) EffectTables.MANA_PER_COST_UNIT * effects.getBaseCost(slot);
  }

  /**
   * The level of a packed cell (Position.pack).
   */
  private int getLevelAt(int position) {
    return getCellAt(position).getLevel();
  }

  private int getTileAt(int position) {
    return getCellAt(position).getTile();
  }

  private Cell getCellAt(int position) {
    return gameState.getLandMap().getCell(Position.getCell(position));
  }

  // -- one tick --------------------------------------------------------------------

  private int getHeightAt(int position) {
    return getLevelAt(position) + TileShape.getOwnCornerRaise(flags[getTileAt(position)]);
  }

  private int packedPositionOf(GameObject object) {
    return Position.pack(object.getCellX(), object.getCellY());
  }

  /**
   * slots: per deity {cmd, x, y}, filled in place (the executor runs them later in this tick).
   */
  public void tick(int[][] slots) {
    for (int deity = 1; deity <= 2; deity++) {
      final Player player = gameState.getPlayer(deity);
      final int[] slot = slots[deity];
      if (player.isControl(Control.COMPUTER)) {
        player.setPaceTimer(player.getPaceTimer() - 1);
        runReflexes(player, slot);
        if (player.getSignedPaceTimer() > 0) {
          continue;
        }
        player.setPaceTimer(player.getPace());
      } else if (!player.isControl(Control.COMPUTER_ASSIST)) {
        continue;
      }
      if (slot[0] != 0) {
        continue;
      }
      if (levelOwnGround(player, slot) || lowerEnemyGround(player, slot)) {
        continue;
      }
      if (player.isControl(Control.COMPUTER_ASSIST)) {
        continue; // (01BA:E440: COMPUTER ASSIST stops here, no effects, no magnet)
      }
      if (castEffect(player, deity, slot)) {
        continue;
      }
      placeMagnet(player, deity, slot);
    }
  }

  // -- reflexes (type 4, every tick) ------------------------------------------------
  private boolean runReflexes(Player player, int[] slot) {
    final Figure target = player.getDrowningWalker();
    if (target.isExisting()) { // a walker drowns: raise its cell
      setCommand(slot, 2, target.getCellX(), target.getCellY());
      return true;
    }
    final int command = player.getRetryCommand();
    if (command != 0) { // deferred effect (plan 3, aiming 2)
      final int effectCode =
          command == BATHOLITH_COMMAND ? BATHOLITH_BILLED_CODE : effects.getCommandSlots()[command / 2];
      final long cost = calculateCostForSlot(Math.floorDiv(effectCode, 2));
      final long costHigh = Bits.getHighWord(cost);
      final long costLow = Bits.unsignedWord(cost);
      final int manaHi = player.getManaHighWord();
      // bug list point 31: on equal high words the high word of the mana is
      // compared with the low word of the cost; the command put into the slot
      // is the effect code; the deferred effect is not forgotten after casting
      if (manaHi > costHigh || (manaHi == costHigh && manaHi >= costLow)) {
        final CellPoint aim = player.getRetryPosition();
        setCommand(slot, Bits.unsignedByte(effectCode), aim.x(), aim.y());
        return true;
      }
      player.setRetryCommand(0);
      player.setRetryPosition(new CellPoint(0, 0));
      return false;
    }
    if (player.getStrandedWalker().isExisting()) { // a walker reached sea level
      final CellPoint cell = player.getStrandedPosition();
      setCommand(slot, 2, cell.x(), cell.y());
      return true;
    }
    return false;
  }

  // -- plan 1: level the ground around a settlement that changed size --------------
  private boolean levelOwnGround(Player player, int[] slot) {
    final Figure settlement = player.getSettlementToLevel();
    if (!settlement.isExisting()) {
      return false;
    }
    final int timer = player.getLevelTimer() - 1;
    player.setLevelTimer(timer);
    if (timer > 0) {
      return false;
    }
    player.setLevelTimer(levelEvery);
    if (!(player.getMana() > calculateCostForSlot(0) + 2)) {
      return false;
    }
    final int position = packedPositionOf(settlement);
    final int centreHeight = getHeightAt(position);
    final int owner = Bits.unsignedByte(player.getOwner());
    for (final int offset : ring) {
      final int packedCell = Bits.unsignedWord(position + offset);
      if (Position.isOffMap(packedCell)) {
        continue;
      }
      boolean ownWalkers = false;
      final int cell = Position.getCell(packedCell);
      GameObject other = objectSimulation.getObjects().getFirstInCell(cell);
      for (int visited = 0; other.isExisting() && visited < 400; visited++) {
        if (!other.isKind(ObjectKind.SETTLEMENT) && other.getOwner() == owner) {
          ownWalkers = true;
          break;
        }
        other = other.getNextInCell();
      }
      if (ownWalkers) {
        continue;
      }
      final int height = getHeightAt(packedCell);
      final int tileClass = tileClasses[getTileAt(packedCell)];
      int command;
      if (TileFlag.SCORCHED.isIn(tileClass)) {
        command = Command.RAISE.getCode();
      } else if (TileFlag.isAnyIn(tileClass, TileFlag.FUNGUS, TileFlag.CRACK, TileFlag.FONT, TileFlag.SWAMP)
          && Math.floorMod(mouseSum.getAsInt() + gameState.getProgress().getShortTick(), 16) < 4) { // (1 in 4)
        command = Command.RAISE.getCode();
      } else if (height == centreHeight) {
        continue;
      } else {
        command = height > centreHeight ? 4 : 2;
      }
      setCommand(slot, command, Position.getColumn(packedCell), Position.getRow(packedCell));
      return true;
    }
    if (settlement.getSettlement() != null) { // (not lost since)
      settlement.getSettlement().setLevelledSize(settlement.getSubtype());
    }
    return false;
  }

  // -- plan 2: knock down the most populous settlement ------------------------------
  private boolean lowerEnemyGround(Player player, int[] slot) {
    if (player.getStrongestWalkerPeople() == 0) {
      return false;
    }
    final int timer = player.getAttackTimer() - 1;
    player.setAttackTimer(timer);
    if (timer > 0) {
      return false;
    }
    player.setAttackTimer(knockEvery);
    if (!(player.getMana() > calculateCostForSlot(0))) {
      return false;
    }
    final Figure target = player.getStrongestWalker();
    final int strategyIndex = knockIdx + (player.isBehaviour(Behaviour.GO_TO_MAGNET) ? knockIdxMagnet : 0);
    final int limit = gameTables.getEntryAtOffset(Table.THRESHOLD, strategyIndex);
    if (target.getPeople() < limit) {
      return false;
    }
    setCommand(slot, 4, target.getCellX(), target.getCellY());
    return true;
  }

  // -- plan 3: effects ---------------------------------------------------------------
  private boolean castEffect(Player player, int deity, int[] slot) {
    if (gameState.getProgress().getTick() < 250) {
      return false;
    }
    final Player foe = gameState.getPlayer(deity == 1 ? 2 : 1); // the enemy
    if (foe.getStrongestWalkerPeople() == 0) {
      return false;
    }
    int pending = player.getPendingStrategy();
    if (pending == 0) {
      final int random = gameRandom.applyAsInt("E71F") % Math.max(1, player.getStrategyCount());
      if (random == 0) {
        return false;
      }
      pending = 4 * random;
    }
    final StrategyEntry strategy = player.getStrategy(pending / 4);
    final int command = strategy.command();
    final int aim = strategy.aim();
    if (aim == 10) { // only early in the game, and only while ahead in population
      if (Bits.unsigned32(64L * player.getTemper()) < gameState.getProgress().getTick()
          || player.getPopulation() <= foe.getPopulation()) {
        player.setPendingStrategy(0);
        return false;
      }
    }
    if (calculateCostForCommand(command) >= player.getMana()) {
      player.setPendingStrategy(pending); // wait until it is affordable
      return false;
    }
    player.setPendingStrategy(0);
    final Figure target = foe.getStrongestWalker();
    if (aim == 0 || aim == 10) { // on the enemy's settlement
      setCommand(slot, Bits.unsignedByte(command), target.getCellX(), target.getCellY());
      return true;
    }
    if (aim == 2) { // deferred to the reflexes
      // bug list point 31: x and y are stored the wrong way round
      player.setRetryCommand(command);
      player.setRetryPosition(new CellPoint(target.getCellY(), target.getCellX()));
      return false;
    }
    if (aim == 4 || aim == 6) { // on water near it
      final int waterCell = findWater(packedPositionOf(target), aim == 4 ? 2 : 6);
      if (waterCell < 0) {
        return false;
      }
      setCommand(slot, Bits.unsignedByte(command), Position.getColumn(waterCell), Position.getRow(waterCell));
      return true;
    }
    if (aim == 8) { // needs a strong own leader
      final Figure leader = player.getLeader();
      if (!leader.isExisting() || leader.getPeople() < STRONG_LEADER) {
        return false;
      }
      final long cost = calculateCostForCommand(command); // (x, y: leftovers of the cost check)
      setCommand(
          slot, Bits.unsignedByte(command), Bits.unsignedByte(Bits.getHighWord(cost)), Bits.getHighWord(cost) / 256);
      return true;
    }
    return false;
  }

  /**
   * Look for water from `start` in four directions: the n-th cell of a run of n water cells counts, the closest one is
   * taken. Position, run counter and reference are not reset between the directions (bug list point 32).
   */
  private int findWater(int start, int steps) {
    int best = -1;
    int bestD = Short.MAX_VALUE;
    int position = start;
    int left = steps;
    int reference = start;
    for (final int direction : waterDirections) {
      while (true) {
        position = Bits.unsignedWord(position + direction);
        if (Position.isOffMap(position)) {
          break;
        }
        if (!TileFlag.WATER.isIn(tileClasses[getTileAt(position)])) {
          left = steps;
          continue;
        }
        left = Bits.unsignedWord(left - 1);
        if (left != 0) {
          continue;
        }
        reference = Bits.unsignedWord(Math.abs(signed16(Bits.unsignedWord(reference - position))));
        if (bestD >= signed16(reference)) {
          best = position;
          bestD = signed16(reference);
        }
        break;
      }
    }
    return best;
  }

  // -- plan 4: papal magnet and leader ------------------------------------------------
  private boolean placeMagnet(Player player, int deity, int[] slot) {
    final Player foe = gameState.getPlayer(deity == 1 ? 2 : 1);
    final boolean goesToMagnet = player.isBehaviour(Behaviour.GO_TO_MAGNET);
    if (manyHouses >= player.getSignedSettlements()) {
      if (goesToMagnet) { // few settlements: leave "go to magnet"
        changeBehaviour(player, slot);
        return true;
      }
      return false;
    }
    final Figure leader = player.getLeader();
    if (!leader.isExisting()) {
      final int pending = player.getPendingStrategy();
      if (pending != 0 && pending / 4 >= player.getSignedStrategyCount()) {
        player.setPendingStrategy(0); // forget a leader strategy
      }
      if (!goesToMagnet) {
        sendToMagnet(player, slot);
      }
      return levelMagnetGround(player, slot);
    }
    Figure target = player.getOldestSettlement(); // own oldest settlement
    final long population = leader.getPeople();
    if (population >= STRONG_LEADER) {
      final int magnetThreshold = player.getSignedStrategyCount();
      final int magnetChoices = player.getLeaderStrategyCount();
      boolean jump = false;
      if (magnetChoices != 0) {
        final int random = gameRandom.applyAsInt("E970") % magnetChoices;
        final int pending = player.getPendingStrategy();
        if (pending == 0 || signed16(pending / 4) < magnetThreshold) {
          player.setPendingStrategy((random + magnetThreshold) * 4);
        } else {
          jump = true;
        }
      }
      if (jump || population >= VERY_STRONG_LEADER) {
        if (foe.getOldestFounding() == 0) {
          return false;
        }
        target = foe.getOldestSettlement(); // the enemy's oldest settlement
      }
    }
    final GameObject magnet = player.getMagnet();
    if (magnet.getCellX() != target.getCellX() || magnet.getCellY() != target.getCellY()) {
      setCommand(slot, 8, target.getCellX(), target.getCellY());
      return true;
    }
    final int timer = player.getModeTimer() - 1;
    player.setModeTimer(timer);
    if (goesToMagnet) {
      if (timer > 0
          || TileFlag.FLAT.isIn(
              tileClasses[gameState.getLandMap().getCellAtPoint(leader.getCellX(), leader.getCellY()).getTile()])) {
        return levelMagnetGround(player, slot);
      }
      changeBehaviour(player, slot);
      return true;
    }
    if (timer > 0) {
      return false;
    }
    sendToMagnet(player, slot);
    return levelMagnetGround(player, slot);
  }

  private void changeBehaviour(Player player, int[] slot) {
    player.setModeTimer(modeEvery);
    slot[0] = modes[(int) player.getPopulation() % modes.length]; // chosen by the population count
  }

  private void sendToMagnet(Player player, int[] slot) {
    player.setModeTimer(modeEvery);
    slot[0] = Command.GO_TO_MAGNET.getCode();
  }

  private boolean levelMagnetGround(Player player, int[] slot) {
    final GameObject magnet = player.getMagnet();
    if (TileFlag.isAnyIn(
        tileClasses[getTileAt(packedPositionOf(magnet))],
        TileFlag.FUNGUS,
        TileFlag.CRACK,
        TileFlag.FONT,
        TileFlag.SWAMP,
        TileFlag.LAVA_CRATER)) {
      setCommand(slot, 2, magnet.getCellX(), magnet.getCellY());
      player.setModeTimer(0);
    }
    return slot[0] != 0;
  }
}
