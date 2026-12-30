package pop2.logic;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToIntFunction;
import pop2.text.Text;

/**
 * One game tick, tying the parts together in the order the original runs them per frame: objects, process table,
 * computer deity, city walls, trees and rocks, timed scenario commands, then the commands of the deities, billed like
 * the original's command executor.
 */
public final class Game {

  /**
   * Commands whose x carries a direction in its top two bits.
   */
  private static final Set<Command> DIRECTIONAL = EnumSet.of(Command.EARTHQUAKE, Command.BASALT, Command.WIND);

  private static final int GUI_SLOT_BATHOLITH = 15;

  /**
   * Where the scenario of a level begins in its CONQUEST.DAT record.
   */
  private static final int LEVEL_EVENTS = 0x7A;

  private static final int LEVEL_SIZE = 250;

  /**
   * In a level record: the computer deity's experience (6 bytes) and points (word).
   */
  private static final int COMPUTER_EXPERIENCE = 0x74;

  private final GameState gameState;
  private final World world;
  private final ObjectSimulation objectSimulation;
  private final EffectTables effects;
  private final Processes processes;
  private final ComputerDeity opponentAi;

  /**
   * The command slots (cmd, x, y) of deity 1 and 2 (index 0 unused).
   */
  private final int[][] slots = {null, {0, 0, 0}, {0, 0, 0}};

  /**
   * Commands 106 / 122 of the paint palette rebuild the level; the interface does that.
   */
  private final List<Command> paintRequests = new ArrayList<>();

  /**
   * The random numbers of the effects and the computer deity: the game's generator (0xB38C, GameRandom). The argument
   * names the call site; it does not change the number. (In the verification the generator could be fed with values
   * logged from the original, by call site; the Java port keeps the hook.)
   */
  private final ToIntFunction<String> random;

  @SuppressWarnings("unchecked")
  private final ArrayDeque<int[]>[] queue = new ArrayDeque[] {null, new ArrayDeque<>(), new ArrayDeque<>()};

  /**
   * The result once the level has ended (null while it runs).
   */
  private Result result;

  /**
   * Two-player game: takes the interface's commands instead of the queues (null: none).
   */
  private CommandSink commandSink;

  /**
   * (debugging aid) Command codes without a handler, counted (shown by the checks).
   */
  private int unhandledCommandDebugCount;

  /**
   * (debugging and test aid) Every command executed, in order (the script's stats and ai).
   */
  private final List<CommandDebugLogEntry> commandDebugLog = new ArrayList<>();

  public Game(
      World world,
      ObjectSimulation objectSimulation,
      EffectTables effects,
      ProcessTables processTables,
      boolean opponentAi) {
    this.world = world;
    this.objectSimulation = objectSimulation;
    this.effects = effects;
    this.gameState = world.getGameState();
    random = objectSimulation.getGameRandom()::next;
    processes =
        new Processes(
            processTables,
            gameState,
            world,
            random,
            objectSimulation.getWalkerTables(),
            objectSimulation.getEffectTargets());
    objectSimulation.setLandAndEffects(world, processes);
    this.opponentAi = opponentAi ? new ComputerDeity(gameState, objectSimulation, effects, random) : null;
    objectSimulation.getGameTables().setWorld(gameState.getLevel().getWorldType());
  }

  /**
   * The slot a command is billed as (command 126 lies beyond the command table).
   */
  private int getChargedSlot(Command command) {
    if (command == Command.FIRE_BURST) {
      return processes.getProcessTables().getValue(CodeTable.BURST_SLOT) / 2;
    }
    return effects.getChargedSlot(command.getCode());
  }

  /**
   * The effect slot whose icon and cost belong to a command (both batholith commands: the batholith's slot).
   */
  public int getPanelSlot(Command command) {
    return command == Command.BATHOLITH || command == Command.BATHOLITH_2
        ? GUI_SLOT_BATHOLITH
        : getChargedSlot(command);
  }

  /**
   * The name of an effect command as shown to the player (pop2.text.Text; without a window as in the reference
   * program); "?" for an unknown command.
   */
  public static String getEffectLabel(Command command) {
    return command.isEffect() ? Text.get("effect." + command.getCode()) : "?";
  }

  /**
   * Like clicking an effect: refused when the deity cannot afford it (the interface checks this).
   */
  public String requestCommand(int owner, Command command, int x, int y, int direction) {
    if (!command.isEffect()) {
      return Text.get("request.unknown");
    }
    final boolean paint = gameState.getProgress().isPaintMode(); // (01BA:54C3: no costs)
    if (command.getBilling() != Billing.FREE
        && !paint
        && !effects.isAffordable(gameState, owner, getPanelSlot(command))) {
      return Text.get("request.mana");
    }
    if (DIRECTIONAL.contains(command)) {
      x = CommandTarget.withDirection(x, direction);
    }
    queueCommand(owner, command, x, y);
    return Text.format("request.queued", getEffectLabel(command));
  }

  /**
   * (01BA:52C7, command 122) The next world type: 0xB386 + 1, after 3 back to 0; the tables follow. Returns it.
   */
  public int nextWorldType() {
    final int worldType = (gameState.getLevel().getWorldType() + 1) % GameTables.WORLD_TYPES;
    gameState.getLevel().setWorldType(worldType);
    objectSimulation.getGameTables().setWorld(worldType);
    return worldType;
  }

  /**
   * (01BA:47EE) "I AM": the human takes the other deity. The two records swap their control (+0x1A) and +0x18. Bug list
   * point 57: the experience bytes +0x52 to +0x59 are copied, not swapped (correction 57 swaps them). Also used with
   * the same deity after loading a save game.
   */
  public void swapHumanSide(int newHuman) {
    final int oldHuman = gameState.getScreen().getHumanDeity();
    final Player newPlayer = gameState.getPlayer(newHuman <= 2 ? newHuman : 0);
    final Player oldPlayer = gameState.getPlayer(oldHuman <= 2 ? oldHuman : 0);
    final byte[] newBlock = newPlayer.getExperienceBlock();
    final byte[] oldBlock = oldPlayer.getExperienceBlock();
    newPlayer.setExperienceBlock(oldBlock);
    if (Fixes.isActive(57)) {
      oldPlayer.setExperienceBlock(newBlock);
    }
    final Control newControl = newPlayer.getControl();
    newPlayer.setControl(oldPlayer.getControl());
    oldPlayer.setControl(newControl);
    final int newOwner = newPlayer.getOwner();
    newPlayer.setOwner(oldPlayer.getOwner());
    oldPlayer.setOwner(newOwner);
    gameState.getScreen().setHumanDeity(newHuman);
  }

  /**
   * Both deities' command queues emptied (a new level, a loaded game).
   */
  public void clearQueues() {
    queue[1].clear();
    queue[2].clear();
  }

  /**
   * Queue a raise (2) / lower (4) or any command without the interface's checks. In a two-player game the command goes
   * to the CommandSink instead (it comes back through queueCommandDirectly in the tick it belongs to).
   */
  public void queueCommand(int owner, Command command, int x, int y) {
    if (commandSink != null) {
      commandSink.accept(owner, command, Bits.unsignedByte(x), Bits.unsignedByte(y));
      return;
    }
    queueCommandDirectly(owner, command, x, y);
  }

  /**
   * Queue a command, never to the CommandSink: for the two-player game, which gives the commands of both deities in
   * their ticks.
   */
  public void queueCommandDirectly(int owner, Command command, int x, int y) {
    queue[owner].add(new int[] {command.getCode(), Bits.unsignedByte(x), Bits.unsignedByte(y)});
  }

  /**
   * Where the commands of the interface go instead of the queues (two-player game); null: into the queues.
   */
  public void setCommandSink(CommandSink sink) {
    commandSink = sink;
  }

  public boolean isCommandSinkSet() {
    return commandSink != null;
  }

  /**
   * Takes over the commands of the interface instead of the queues: in a two-player game they have to go over the
   * network first, so that both computers carry them out in the same tick.
   */
  @FunctionalInterface
  public interface CommandSink {

    /**
     * A command of a deity, x and y already cut to a byte.
     */
    void accept(int owner, Command command, int x, int y);
  }

  // -- user interface side ---------------------------------------------------------

  public Result tick(boolean uiFrame) {
    if (uiFrame) {
      gameState.getScreen().tick();
    }
    // the world type's rule tables (DATA\LAND{n}.DAT)
    objectSimulation.getGameTables().setWorld(gameState.getLevel().getWorldType());
    gameState.getProgress().nextTick(); // frame start
    // (01BA:47B1) the game options of each deity into its player record +0x4A
    gameState.getPlayer(1).setLandRule(gameState.getLevel().getRules(1));
    gameState.getPlayer(2).setLandRule(gameState.getLevel().getRules(2));
    for (int owner = 1; owner <= 2; owner++) { // a click lands in the slot at any time
      if (!queue[owner].isEmpty() && slots[owner][0] == 0) {
        final int[] command = queue[owner].poll();
        System.arraycopy(command, 0, slots[owner], 0, 3);
      }
    }
    objectSimulation.tick();
    if (objectSimulation.getLoser() != 0) { // a deity has no people left
      result = createLevelResult(objectSimulation.getLoser());
      return result;
    }
    processes.tick();
    if (opponentAi != null) {
      opponentAi.tick(slots);
    }
    processes.tickWalls();
    processes.tickScenery();
    runScenario();
    for (int owner = 1; owner <= 2; owner++) {
      final int[] slot = slots[owner];
      if (slot[0] != 0) {
        execute(owner, slot[0], slot[1], slot[2]);
      }
      slot[0] = slot[1] = slot[2] = 0;
    }
    return null;
  }

  /**
   * 125C:0582: the result of a finished level, seen from the human deity. Very one-sided battles end the original with
   * a divide error; here they simply count (bug list point 42).
   */
  public Result createLevelResult(int loser) {
    final int human = gameState.getScreen().getPlayedDeity();
    final Player humanPlayer = gameState.getPlayer(human == 2 ? 2 : 1);
    final Player foe = gameState.getPlayer(human == 2 ? 1 : 2);
    final long clock = gameState.getProgress().getTick();
    final long clockHigh = Math.min(clock / 65536, 49); // (the code keeps the division from overflowing)
    final int days = (int) (Bits.unsignedWord(Bits.toDword(clockHigh, Bits.unsignedWord(clock)) / 50));
    long score = 5000 + clock;
    if (loser != human) {
      score += 5000;
    }
    score += (long) humanPlayer.getEffectsCast() * 150; // effects cast
    final long battlesMine = humanPlayer.getSignedBattlesWon();
    final long theirs = foe.getSignedBattlesWon(); // battles won
    long battleTerm = (battlesMine - theirs) * battlesMine + 1;
    if (theirs != 0) {
      battleTerm /= theirs;
    }
    score = Bits.unsigned32(score + battleTerm);
    if (Bits.signed32(score) < 0) {
      score = 0;
    }
    gameState.getProgress().setScore((int) Math.min(score, Bits.WORD_MAX));
    Integer nextLevel = null;
    if (gameState.getLevel().isKind(GameKind.CONQUEST)) { // conquest
      final int storedScore = gameState.getProgress().getScore();
      humanPlayer.setPoints(humanPlayer.getPoints() + Math.min(storedScore / 13000, 5));
      int level = gameState.getLevel().getNumber();
      if (loser != human) {
        level = Math.min(level + Math.min(storedScore / 6000 + 1, 6), 999);
      } else if (level != 999) {
        level++;
      }
      gameState.getLevel().setNumber(level);
      nextLevel = level;
    }
    // the statistics of the result requester: {human, other} each
    final long[][] statistics = {
      {humanPlayer.getLargestPopulation(), foe.getLargestPopulation()},
      {humanPlayer.getHighestMana(), foe.getHighestMana()},
      {humanPlayer.getBattlesWon(), foe.getBattlesWon()},
      {humanPlayer.getLeadersLost(), foe.getLeadersLost()},
      {humanPlayer.getEffectsCast(), foe.getEffectsCast()}
    };
    return new Result(loser, 3 - loser, loser != human, days, score, nextLevel, statistics);
  }

  /**
   * 53BD: the next scenario entry is due when its tick has come; executed by the neutral owner 3.
   */
  public void runScenario() {
    final ScenarioEvent event = gameState.getScenario().takeDueEvent();
    if (event == null) {
      return;
    }
    final int command = event.getCommandCode();
    final int x = event.getX();
    final int y = event.getY();
    processes.setScenarioRegister(y); // (register state the handlers inherit)
    execute(3, command, x, y);
    processes.setScenarioRegister(0);
  }

  // -- one tick ----------------------------------------------------------------------

  /**
   * The part of a conquest level start that concerns the game logic (4459, then 48B5).
   */
  public void loadLevel(byte[] conquest, int level) {
    final int recordOffset = LEVEL_SIZE * level;
    for (int deity = 1; deity <= 2; deity++) {
      final int deityOffset = (deity - 1) * Player.LEVEL_SETTINGS_SIZE;
      final Player player = gameState.getPlayer(deity);
      player.loadLevelSettings(conquest, recordOffset + deityOffset);
      if (!gameState.getLevel().isKind(GameKind.TWO_PLAYER) && player.isControl(Control.COMPUTER)) {
        // (bug list point 38) the computer deity's experience and points from the record
        player.loadExperience(conquest, recordOffset + COMPUTER_EXPERIENCE);
      }
    }
    gameState.getScenario().startLevel(conquest, recordOffset + LEVEL_EVENTS);
    ComputerDeity.buildStrategies(gameState, objectSimulation.getGameTables());
  }

  /**
   * Commands 2 / 4: raise or lower the corner (x, y). Game options of the deity (0xB390 / 0xB392): 8 forbids raising,
   * 0x10 lowering; with 4 no corner next to the other deity's farmland. City walls always block. Lowering on an own
   * house tells it to send people out (unless option 0x80). A refused change bills the count of the previous land
   * change again (bug list point 34).
   */
  public CommandResult changeLand(int owner, Command command, int x, int y) {
    final int options = gameState.getLevel().getRules(owner);
    final int tile = getBlockingTile(owner, options);
    boolean done = false;
    if (command == Command.RAISE) {
      if (GameRule.CANNOT_RAISE_LAND.isIn(options)) {
        return CommandResult.NOTHING;
      }
      if (!world.isLandBlocked(x, y, true, tile)) {
        final int changed = world.raisePoint(x, y);
        gameState.getProgress().setChangedCorners(changed);
        done = changed != 0;
      }
    } else {
      final Figure house = findAddressedHouse(owner, options, x, y);
      if (house != null) {
        house.addFlag(ObjectFlag.WALKER_REQUESTED); // send people out
        done = true;
      } else {
        if (GameRule.CANNOT_LOWER_LAND.isIn(options)) {
          return CommandResult.NOTHING;
        }
        if (!world.isLandBlocked(x, y, false, tile)) {
          final int changed = world.lowerPoint(x, y);
          gameState.getProgress().setChangedCorners(changed);
          done = changed != 0;
        }
      }
    }
    final int corners = gameState.getProgress().getChangedCorners();
    // (the cost of one corner in units times the corners, as a 16-bit word, then in mana)
    final long unitCost = effects.calculateCost(gameState, owner, 0) / EffectTables.MANA_PER_COST_UNIT;
    final long amount = Bits.unsignedWord(unitCost * corners) * EffectTables.MANA_PER_COST_UNIT;
    final Player player = gameState.getPlayer(owner);
    final long mana = player.getMana();
    player.setMana(Math.max(mana - amount, 0));
    return new CommandResult(done, amount);
  }

  /**
   * Would changeLand move the corner (x, y)? Unlike a refused change the question costs nothing, and no house sends
   * people out.
   */
  public boolean isLandChangeable(int owner, Command command, int x, int y) {
    final int options = gameState.getLevel().getRules(owner);
    final boolean up = command == Command.RAISE;
    final GameRule forbidding = up ? GameRule.CANNOT_RAISE_LAND : GameRule.CANNOT_LOWER_LAND;
    return !forbidding.isIn(options)
        && (up || findAddressedHouse(owner, options, x, y) == null)
        && !world.isLandBlocked(x, y, up, getBlockingTile(owner, options));
  }

  /**
   * The tile no changed corner may touch: the other deity's farmland if the rules protect it, else 0.
   */
  private static int getBlockingTile(int owner, int options) {
    if (!GameRule.CANNOT_CHANGE_OPPONENTS_LAND.isIn(options)) {
      return 0;
    }
    return owner == 1 ? Tile.FARMLAND_2 : Tile.FARMLAND_1;
  }

  /**
   * The own house that lowering the corner (x, y) tells to send people out, or null.
   */
  private Figure findAddressedHouse(int owner, int options, int x, int y) {
    if (GameRule.NO_SPROG_WITH_RIGHT_BUTTON.isIn(options) || x >= 64 || y >= 64) {
      return null;
    }
    GameObject other = objectSimulation.getObjects().getFirstInCell(y * 64 + x);
    for (int visited = 0; other.isExisting() && visited < 400; visited++) {
      if (other instanceof Figure figure && figure.isKind(ObjectKind.SETTLEMENT) && figure.getOwner() == owner) {
        return figure;
      }
      other = other.getNextInCell();
    }
    return null;
  }

  /**
   * Commands 106 (new map) and 122 (next world type) of the paint palette since the last call; the interface carries
   * them out (it rebuilds the level or changes the pictures).
   */
  public List<Command> takePaintRequests() {
    final List<Command> requests = new ArrayList<>(paintRequests);
    paintRequests.clear();
    return requests;
  }

  /**
   * The mouse in the original's coordinates (320 x 200): the computer deity mixes x + y into one decision (plan 1).
   */
  public void setMouse(java.util.function.IntSupplier lowResSum) {
    if (opponentAi != null) {
      opponentAi.setMouseSum(lowResSum);
    }
  }

  // -- end of a level -------------------------------------------------------

  /**
   * Execute the command with this number for `owner` (as the command slots hold it, also unknown numbers); returns
   * whether it worked and what it cost.
   */
  public CommandResult execute(int owner, int commandCode, int x, int y) {
    final Command command = Command.of(commandCode);
    if (command == Command.RAISE || command == Command.LOWER) {
      final CommandResult landResult = changeLand(owner, command, x, y);
      addToCommandDebugLog(owner, command == Command.RAISE ? "raise" : "lower", x, y, landResult);
      return landResult;
    }
    if (!command.isEffect()) {
      if (commandCode != 0) {
        unhandledCommandDebugCount++;
      }
      addToCommandDebugLog(owner, "unknown " + commandCode, x, y, CommandResult.NOTHING);
      return CommandResult.NOTHING;
    }
    Billing billing = command.getBilling();
    if ((Fixes.isActive(33)
            && (command == Command.FIRE_COLUMN || command == Command.WHIRLWIND || command == Command.WHIRLPOOL))
        || (Fixes.isActive(12) && command == Command.LIGHTNING)) {
      billing = Billing.SUCCESS;
    }
    int result;
    if (command == Command.NEW_MAP || command == Command.LANDSCAPE) {
      paintRequests.add(command);
      result = 1;
    } else {
      result = processes.runCommand(command, owner, x, y);
    }
    final boolean done = result != 0;
    final boolean builds = command == Command.WALL || command == Command.ROAD;
    if (builds && result != 0) {
      result = 1;
    }
    if ((builds || command == Command.TREES) && result != 0) {
      final Player player = gameState.getPlayerOfOwner(owner);
      player.setPopularity(player.getPopularity() + result);
    }
    long paid = 0;
    if (gameState.getProgress().isPaintMode()) {
      billing = Billing.FREE; // (01BA:5336: the paint mode bills nothing)
    }
    if (billing == Billing.ALWAYS || (billing == Billing.SUCCESS && done)) {
      paid = effects.pay(gameState, owner, getChargedSlot(command), 1, command);
    }
    final CommandResult effectResult = new CommandResult(done, paid);
    addToCommandDebugLog(owner, command.getLogName(), x, y, effectResult);
    return effectResult;
  }

  /**
   * Process kinds without a handler, with their count.
   */
  public Map<Object, Integer> getUnhandledProcessDebugCounts() {
    return processes.getUnhandledDebugCounts();
  }

  /**
   * A conquest level's settings and scenario list into the data, then the strategy lists; returns the list of each
   * deity.
   */
  public List<List<StrategyEntry>> loadLevelLists(byte[] conquest, int level) {
    loadLevel(conquest, level);
    final List<List<StrategyEntry>> lists = new ArrayList<>();
    for (int deity = 1; deity <= 2; deity++) {
      final Player player = gameState.getPlayer(deity);
      final int count = player.getStrategyCount() - 1 + player.getLeaderStrategyCount();
      final List<StrategyEntry> pairs = new ArrayList<>();
      for (int entry = 0; entry < count; entry++) {
        pairs.add(player.getStrategy(entry + 1));
      }
      lists.add(pairs);
    }
    return lists;
  }

  /**
   * The entries of the scenario list that the level brought along; the empty ones (tick 0) are left out.
   */
  public List<ScenarioEvent> getScenarioEntries() {
    final List<ScenarioEvent> entries = new ArrayList<>();
    for (int number = 0; number < Scenario.LEVEL_ENTRIES; number++) {
      final ScenarioEvent event = gameState.getScenario().getEvent(number);
      if (!event.isEmpty()) {
        entries.add(event);
      }
    }
    return entries;
  }

  /**
   * (debugging aid) Notes an executed command in the command log.
   */
  private void addToCommandDebugLog(int owner, String name, int x, int y, CommandResult result) {
    commandDebugLog.add(
        new CommandDebugLogEntry(
            gameState.getProgress().getShortTick(), owner, name, x, y, result.isDone(), result.paid()));
  }

  /**
   * Debugging aid: one command that was carried out. Tick, deity, command (effect name, raise / lower, "unknown N"),
   * corner, whether it worked and the mana paid.
   */
  public record CommandDebugLogEntry(int tick, int owner, String name, int x, int y, boolean ok, long paid) {
  }

  // -- timed scenario commands ------------------------------------------------

  /**
   * Summary: houses, walkers, other objects, effects, mana of both deities.
   */
  public ObjectCounts getObjectCounts() {
    int houses = 0;
    int walkers = 0;
    int other = 0;
    int procsN = 0;
    for (final Figure object : gameState.getFigures()) {
      if (object.getOwner() == 0) {
        continue;
      }
      final ObjectKind kind = object.getKind();
      if (kind == ObjectKind.SETTLEMENT) {
        houses++;
      } else if (kind == ObjectKind.WALKER) {
        walkers++;
      } else {
        other++;
      }
    }
    for (final Effect effect : gameState.getEffects()) {
      if (effect.getOwner() != 0) {
        procsN++;
      }
    }
    return new ObjectCounts(
        houses, walkers, other, procsN, gameState.getPlayer(1).getMana(), gameState.getPlayer(2).getMana());
  }

  /**
   * How a level ended: who won, after how many days, and the figures for the result screen. statistics: largest
   * population, highest mana, battles won, leader died, effects cast, each {human, other}.
   */
  public record Result(
      int loser, int winner, boolean humanWon, int days, long score, Integer nextLevel, long[][] statistics) {}

  public GameState getGameState() {
    return gameState;
  }

  public World getWorld() {
    return world;
  }

  public ObjectSimulation getObjectSimulation() {
    return objectSimulation;
  }

  public EffectTables getEffects() {
    return effects;
  }

  Processes getProcesses() {
    return processes;
  }

  public Result getResult() {
    return result;
  }

  public void setResult(Result result) {
    this.result = result;
  }

  /**
   * Everything needed to go on from here (see GameSnapshot).
   */
  public GameSnapshot takeSnapshot() {
    final int[] slotValues = new int[2 * slots[1].length];
    System.arraycopy(slots[1], 0, slotValues, 0, slots[1].length);
    System.arraycopy(slots[2], 0, slotValues, slots[1].length, slots[2].length);
    return new GameSnapshot(
        gameState.toImage(),
        slotValues,
        List.of(List.copyOf(queue[1]), List.copyOf(queue[2])),
        result,
        objectSimulation.getLoser(),
        objectSimulation.getSettlements().copyFarmBuffer());
  }

  /**
   * Back to a snapshot: the data segment, the slots and queues, the result; the land heights and the world's rule
   * tables follow the restored cells and world type.
   */
  public void restoreSnapshot(GameSnapshot snapshot) {
    snapshot.copyMemoryTo(gameState);
    restoreBesidesMemory(snapshot);
  }

  /**
   * Back to a snapshot of the shared game, keeping this computer's screen values (view, Colosseum, tools, which deity
   * sits here): for going back a few ticks in a two-player game.
   */
  public void restoreSharedSnapshot(GameSnapshot snapshot) {
    snapshot.copySharedMemoryTo(gameState);
    restoreBesidesMemory(snapshot);
  }

  private void restoreBesidesMemory(GameSnapshot snapshot) {
    final int[] slotValues = snapshot.slots();
    System.arraycopy(slotValues, 0, slots[1], 0, slots[1].length);
    System.arraycopy(slotValues, slots[1].length, slots[2], 0, slots[2].length);
    for (int owner = 1; owner <= 2; owner++) {
      queue[owner].clear();
      queue[owner].addAll(snapshot.queuedCommands().get(owner - 1));
    }
    result = snapshot.result();
    objectSimulation.setLoser(snapshot.loser());
    objectSimulation.getSettlements().restoreFarmBuffer(snapshot.farmBuffer());
    objectSimulation.getGameTables().setWorld(gameState.getLevel().getWorldType());
    world.updateAllHeightsFromCells();
  }

  int getUnhandledCommandDebugCount() {
    return unhandledCommandDebugCount;
  }

  public List<CommandDebugLogEntry> getCommandDebugLog() {
    return commandDebugLog;
  }
}
