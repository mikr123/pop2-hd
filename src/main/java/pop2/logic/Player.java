package pop2.logic;

import java.util.Arrays;

/**
 * Everything the game knows about one deity: its mana, people and leader, its looks and experience, what the level
 * gives it, and what the computer deity plans. GameState.getPlayer gives the one of a deity.
 *
 * <p>In the original's memory it is a record of 314 bytes (see Players); read and write at the end of this class turn
 * the fields into it and back.
 */
public final class Player {

  /**
   * The bytes of a record in the original's memory.
   */
  static final int SIZE = 0x13A;

  /**
   * Bytes of a level's settings for one deity in CONQUEST.DAT.
   */
  static final int LEVEL_SETTINGS_SIZE = 0x3A;

  /**
   * The effects a deity can have.
   */
  public static final int EFFECT_SLOTS = 36;

  /**
   * How many entries the strategy list has room for.
   */
  private static final int STRATEGY_ENTRIES = 40;

  private static final int LOOK_PARTS = 3;
  private static final int ELEMENTS = Element.values().length;

  /**
   * Bytes of the experience and the points.
   */
  private static final int EXPERIENCE_SIZE = 8;

  /**
   * Bytes of the looks, the experience and the points.
   */
  private static final int PROFILE_SIZE = 12;

  /**
   * The founding tick while no settlement has reported yet.
   */
  private static final int NO_FOUNDING = Bits.WORD_MAX;

  /**
   * Where some bytes lie in the record, for faults of the original that read behind the end of a list; the land rule
   * for the check sum of the two-player game.
   */
  private static final int LAND_RULE_PLACE = 0x4A;

  private static final int EXPERIENCE_PLACE = 0x52;
  private static final int AVAILABILITY_PLACE = 0x70;

  /**
   * The original adds this to the place of the fungus colony, so that the first place is not taken for "none".
   */
  private static final int COLONY_MARK = 0x64;

  private static final int BYTE_RANGE = 256;
  private static final long WORD_RANGE = 65536;

  private final GameState gameState;

  /**
   * The number of the record: 1 or 2 the deity, 0 the neutral side.
   */
  private final int number;

  // mana and people
  private long mana;
  private long population;

  /**
   * People a walker pays per decision.
   */
  private long upkeep;

  // leader, magnet, behaviour
  private Figure leader;
  private GameObject magnet;

  private Behaviour behaviour;

  /**
   * The newest colony of fungus as long as it waits for its start, or null.
   */
  private Effect fungusColony;

  /**
   * The newest piece of the city wall; see WallPiece.getNextPiece.
   */
  private WallPiece newestWallPiece;

  /**
   * The storm cloud in the sky, or null.
   */
  private Effect stormCloud;

  /**
   * The owner number (1 or 2).
   */
  private int owner;

  /**
   * Who plays the deity.
   */
  private Control control;

  // what the deity's figures report in every tick
  private int strongestWalkerPeople;
  private Figure strongestWalker;

  /**
   * The tick in which the oldest settlement was founded.
   */
  private int oldestFounding;

  private Figure oldestSettlement;
  private int settlements;
  private Figure settlementToLevel;

  /**
   * A walker held up at water or a hazard.
   */
  private Figure strandedWalker;

  private CellPoint strandedPosition;
  private Figure drowningWalker;

  // statistics
  private long largestPopulation;
  private long highestMana;
  private int popularity;
  private int leadersLost;
  private int battlesWon;
  private int effectsCast;

  /**
   * The deity's rules plus what the close-up shows (RuleBit).
   */
  private int landRule;

  // looks and experience
  private final int[] looks = new int[LOOK_PARTS];
  private final int[] experience = new int[ELEMENTS];

  /**
   * Experience points to spend.
   */
  private int points;

  // the level's settings
  private int wantedWalkers;
  private int startPeople;
  private int walkerSpeed;
  private int walkerWeapons;
  private int startMana;
  private int startUpkeep;
  private int startRules;

  /**
   * Computer deity: ticks between its actions.
   */
  private int pace;

  /**
   * Computer deity: how soon it gets angry.
   */
  private int temper;

  /**
   * Row + 256 x column; negative as a 16-bit number: the middle.
   */
  private int magnetStart;

  /**
   * One number per effect slot (1 to 127: given).
   */
  private final int[] availability = new int[EFFECT_SLOTS];

  // the computer deity
  private int strategyCount;
  private int leaderStrategyCount;
  private final StrategyEntry[] strategies = new StrategyEntry[STRATEGY_ENTRIES];

  /**
   * The chosen strategy (entry x 4).
   */
  private int pendingStrategy;

  /**
   * Ticks until it changes the behaviour.
   */
  private int modeTimer;

  /**
   * Ticks until it levels land.
   */
  private int levelTimer;

  /**
   * Ticks until it attacks.
   */
  private int attackTimer;

  /**
   * Ticks until it acts again.
   */
  private int paceTimer;

  /**
   * A command to repeat, and its packed position.
   */
  private int retryCommand;

  private CellPoint retryPosition;

  // numbers of the original without a known purpose; they are only kept for the saved games
  private int unknownAfterModeTimer;
  private int unknownAfterLooks;
  private int unknownLevelSetting;

  Player(GameState gameState, int number) {
    this.gameState = gameState;
    this.number = number;
    leader = GameObject.none(gameState);
    magnet = GameObject.none(gameState);
    strongestWalker = GameObject.none(gameState);
    oldestSettlement = GameObject.none(gameState);
    settlementToLevel = GameObject.none(gameState);
    strandedWalker = GameObject.none(gameState);
    drowningWalker = GameObject.none(gameState);
    Arrays.fill(strategies, new StrategyEntry(0, 0));
  }

  // -- mana and people -------------------------------------------------------------------------------------------

  public long getMana() {
    return mana;
  }

  public void setMana(long value) {
    mana = Bits.unsigned32(value);
  }

  /**
   * The upper 16 of its 32 bits (bug list point 31).
   */
  int getManaHighWord() {
    return (int) (mana / WORD_RANGE);
  }

  public long getPopulation() {
    return population;
  }

  long getSignedPopulation() {
    return Bits.signed32(population);
  }

  void setPopulation(long value) {
    population = Bits.unsigned32(value);
  }

  /**
   * People a walker pays per decision.
   */
  long getUpkeep() {
    return upkeep;
  }

  /**
   * The level begins with the mana and the upkeep from its settings (the original sets only their lower 16 bits).
   */
  void takeStartValues() {
    mana = Bits.clearLowWord(mana) + startMana;
    upkeep = Bits.clearLowWord(upkeep) + startUpkeep;
  }

  // -- leader, magnet, behaviour ---------------------------------------------------------------------------------

  /**
   * The leader (without one: "no object", Figure.isExisting is false).
   */
  public Figure getLeader() {
    return leader;
  }

  void setLeader(Figure object) {
    leader = object;
  }

  void removeLeader() {
    leader = GameObject.none(gameState);
  }

  /**
   * The papal magnet.
   */
  public GameObject getMagnet() {
    return magnet;
  }

  void setMagnet(GameObject object) {
    magnet = object;
  }

  /**
   * What the deity's walkers shall do.
   */
  public Behaviour getBehaviour() {
    return behaviour;
  }

  boolean isBehaviour(Behaviour other) {
    return behaviour == other;
  }

  void setBehaviour(Behaviour behaviour) {
    this.behaviour = behaviour;
  }

  /**
   * The newest colony of fungus as long as it waits for its start (then new fungus joins it), or null.
   */
  Effect getFungusColony() {
    return fungusColony;
  }

  void setFungusColony(Effect colony) {
    fungusColony = colony;
  }

  /**
   * The newest piece of the deity's city wall; it knows the one before (WallPiece.getNextPiece).
   */
  WallPiece getNewestWallPiece() {
    return newestWallPiece;
  }

  void setNewestWallPiece(WallPiece piece) {
    newestWallPiece = piece;
  }

  /**
   * The storm cloud, or null. It can be gone already, see WeatherEffects.findCloud.
   */
  Effect getStormCloud() {
    return stormCloud;
  }

  /**
   * Whether the deity's storm cloud is in the sky (a fading one no longer counts).
   */
  public boolean isStormCloudActive() {
    return stormCloud != null;
  }

  void setStormCloud(Effect cloud) {
    stormCloud = cloud;
  }

  int getOwner() {
    return owner;
  }

  void setOwner(int newOwner) {
    owner = Bits.unsignedWord(newOwner);
  }

  Control getControl() {
    return control;
  }

  public boolean isControl(Control other) {
    return control == other;
  }

  /**
   * From now on somebody else plays the deity.
   */
  public void setControl(Control control) {
    this.control = control;
  }

  // -- what the deity's figures report ---------------------------------------------------------------------------

  /**
   * A new tick begins: the figures report again what is written here.
   */
  void clearReports() {
    population = 0;
    strongestWalkerPeople = 0;
    settlements = 0;
    drowningWalker = GameObject.none(gameState);
    settlementToLevel = GameObject.none(gameState);
    strandedWalker = GameObject.none(gameState);
    oldestFounding = NO_FOUNDING;
  }

  int getStrongestWalkerPeople() {
    return strongestWalkerPeople;
  }

  int getSignedStrongestWalkerPeople() {
    return Bits.signed16(strongestWalkerPeople);
  }

  void setStrongestWalkerPeople(int value) {
    strongestWalkerPeople = Bits.unsignedWord(value);
  }

  Figure getStrongestWalker() {
    return strongestWalker;
  }

  void setStrongestWalker(Figure object) {
    strongestWalker = object;
  }

  /**
   * The founding tick of the oldest settlement (0xFFFF: none yet this tick).
   */
  int getOldestFounding() {
    return oldestFounding;
  }

  void setOldestFounding(int tick) {
    oldestFounding = Bits.unsignedWord(tick);
  }

  Figure getOldestSettlement() {
    return oldestSettlement;
  }

  void setOldestSettlement(Figure object) {
    oldestSettlement = object;
  }

  public int getSettlements() {
    return settlements;
  }

  int getSignedSettlements() {
    return Bits.signed16(settlements);
  }

  void setSettlements(int count) {
    settlements = Bits.unsignedWord(count);
  }

  /**
   * The settlement the computer deity levels the land around next.
   */
  Figure getSettlementToLevel() {
    return settlementToLevel;
  }

  void setSettlementToLevel(Figure object) {
    settlementToLevel = object;
  }

  /**
   * A walker held up at water or a hazard (the computer deity raises the land there).
   */
  Figure getStrandedWalker() {
    return strandedWalker;
  }

  void setStrandedWalker(Figure object) {
    strandedWalker = object;
  }

  /**
   * The cell it could not enter.
   */
  CellPoint getStrandedPosition() {
    return strandedPosition;
  }

  void setStrandedPosition(CellPoint cell) {
    strandedPosition = cell;
  }

  Figure getDrowningWalker() {
    return drowningWalker;
  }

  void setDrowningWalker(Figure object) {
    drowningWalker = object;
  }

  // -- statistics ------------------------------------------------------------------------------------------------

  long getLargestPopulation() {
    return largestPopulation;
  }

  long getSignedLargestPopulation() {
    return Bits.signed32(largestPopulation);
  }

  void setLargestPopulation(long value) {
    largestPopulation = Bits.unsigned32(value);
  }

  long getHighestMana() {
    return highestMana;
  }

  void setHighestMana(long value) {
    highestMana = Bits.unsigned32(value);
  }

  /**
   * Popularity: trees + count, roads and walls + 1, deaths - 2, a lost leader - 10.
   */
  int getPopularity() {
    return popularity;
  }

  void setPopularity(int value) {
    popularity = Bits.unsignedWord(value);
  }

  int getLeadersLost() {
    return leadersLost;
  }

  void setLeadersLost(int value) {
    leadersLost = Bits.unsignedWord(value);
  }

  int getBattlesWon() {
    return battlesWon;
  }

  void setBattlesWon(int value) {
    battlesWon = Bits.unsignedWord(value);
  }

  int getSignedBattlesWon() {
    return Bits.signed16(battlesWon);
  }

  int getEffectsCast() {
    return effectsCast;
  }

  void setEffectsCast(int value) {
    effectsCast = Bits.unsignedWord(value);
  }

  // -- rules -----------------------------------------------------------------------------------------------------

  /**
   * The land rule: 1 the human may change the land anywhere, 2 only at sea level (RuleBit).
   */
  public int getLandRule() {
    return Bits.unsignedByte(landRule);
  }

  /**
   * Each tick the deity's game rules come here.
   */
  void setLandRule(int rules) {
    landRule = Bits.unsignedWord(rules);
  }

  /**
   * Adds flags to the land rule (what the close-up shows: RuleBit).
   */
  public void addLandRule(int flags) {
    landRule |= Bits.unsignedByte(flags);
  }

  // -- looks and experience --------------------------------------------------------------------------------------

  /**
   * Look of part 0 (hair), 1 (eyes) or 2 (mouth).
   */
  int getLook(int part) {
    return looks[part];
  }

  void setLook(int part, int value) {
    looks[part] = Bits.unsignedByte(value);
  }

  /**
   * The experience in an element. An effect slot that belongs to none has a number above 5; there the original takes
   * one of the next bytes of its memory for the experience (bug list point 8).
   */
  int getExperience(int element) {
    return element < experience.length ? experience[element] : getByteAt(EXPERIENCE_PLACE + element);
  }

  /**
   * The experience of the six elements and the points as bytes (for "I AM").
   */
  byte[] getExperienceBlock() {
    final byte[] block = new byte[EXPERIENCE_SIZE];
    writeExperience(new MemoryImage(block, 0));
    return block;
  }

  void setExperienceBlock(byte[] block) {
    loadExperience(block, 0);
  }

  /**
   * Takes experience and points from a file, where they begin at the place start.
   */
  void loadExperience(byte[] file, int start) {
    readExperience(new MemoryImage(file, start));
  }

  int getExperience(Element element) {
    return getExperience(element.ordinal());
  }

  void setExperience(int element, int value) {
    experience[element] = Bits.unsignedByte(value);
  }

  int getPoints() {
    return points;
  }

  /**
   * The low byte of the points (the deity code packs only that).
   */
  int getPointsLowByte() {
    return Bits.unsignedByte(points);
  }

  public void setPoints(int value) {
    points = Bits.unsignedWord(value);
  }

  void setPointsLowByte(int value) {
    points = Bits.withLowByte(points, Bits.unsignedByte(value));
  }

  /**
   * Looks, experience and points as bytes: they are kept over a level start.
   */
  public byte[] getProfile() {
    final byte[] profile = new byte[PROFILE_SIZE];
    writeProfile(new MemoryImage(profile, 0));
    return profile;
  }

  public void setProfile(byte[] profile) {
    readProfile(new MemoryImage(profile, 0));
  }

  // -- the level's settings (CONQUEST.DAT) -----------------------------------------------------------------------

  /**
   * Takes the settings of a level from the file, where they begin at the place start.
   */
  void loadLevelSettings(byte[] conquest, int start) {
    readLevelSettings(new MemoryImage(conquest, start));
  }

  /**
   * Walkers the level start puts on the land.
   */
  int getWantedWalkers() {
    return wantedWalkers;
  }

  int getStartPeople() {
    return startPeople;
  }

  int getWalkerSpeed() {
    return Bits.unsignedByte(walkerSpeed);
  }

  int getWalkerWeapons() {
    return Bits.unsignedByte(walkerWeapons);
  }

  public int getStartRules() {
    return startRules;
  }

  /**
   * Computer deity: ticks between its actions.
   */
  public int getPace() {
    return pace;
  }

  public void setPace(int ticks) {
    pace = Bits.unsignedWord(ticks);
  }

  public int getSignedPace() {
    return Bits.signed16(pace);
  }

  /**
   * Computer deity: how soon it gets angry.
   */
  public int getTemper() {
    return temper;
  }

  /**
   * Is the magnet's start given? (else it starts in the middle)
   */
  boolean isMagnetStartGiven() {
    return !Bits.isNegativeWord(magnetStart);
  }

  int getMagnetStartX() {
    return magnetStart / BYTE_RANGE;
  }

  int getMagnetStartY() {
    return magnetStart % BYTE_RANGE;
  }

  // -- effects ---------------------------------------------------------------------------------------------------

  /**
   * The availability byte of an effect slot (1..0x7F: given). One strategy of the computer deity has a command without
   * a slot; there the original reads a byte of the map (bug list point 45).
   */
  public int getAvailability(int slot) {
    return slot < availability.length ? availability[slot] : getByteAt(AVAILABILITY_PLACE + slot);
  }

  public void setAvailability(int slot, int value) {
    availability[slot] = Bits.unsignedByte(value);
  }

  /**
   * Does the deity have the effect (availability a signed byte above 0)?
   */
  public boolean isEffectGiven(int slot) {
    return Bits.signed8(getAvailability(slot)) > 0;
  }

  // -- the computer deity ----------------------------------------------------------------------------------------

  /**
   * The strategies without a leader, entry 0 included; those that need one follow in the list.
   */
  int getStrategyCount() {
    return strategyCount;
  }

  int getSignedStrategyCount() {
    return Bits.signed16(strategyCount);
  }

  void setStrategyCount(int count) {
    strategyCount = Bits.unsignedWord(count);
  }

  int getLeaderStrategyCount() {
    return leaderStrategyCount;
  }

  void setLeaderStrategyCount(int count) {
    leaderStrategyCount = Bits.unsignedWord(count);
  }

  /**
   * An entry of the strategy list, from 1 (entry 0 is never chosen).
   */
  StrategyEntry getStrategy(int entry) {
    return strategies[entry];
  }

  void setStrategy(int entry, StrategyEntry strategy) {
    strategies[entry] = strategy;
  }

  /**
   * Offset of the chosen strategy (entry x 4).
   */
  int getPendingStrategy() {
    return pendingStrategy;
  }

  void setPendingStrategy(int offset) {
    pendingStrategy = Bits.unsignedWord(offset);
  }

  int getModeTimer() {
    return modeTimer;
  }

  void setModeTimer(int ticks) {
    modeTimer = Bits.signed16(ticks);
  }

  int getLevelTimer() {
    return levelTimer;
  }

  void setLevelTimer(int ticks) {
    levelTimer = Bits.signed16(ticks);
  }

  int getAttackTimer() {
    return attackTimer;
  }

  void setAttackTimer(int ticks) {
    attackTimer = Bits.signed16(ticks);
  }

  int getPaceTimer() {
    return paceTimer;
  }

  int getSignedPaceTimer() {
    return Bits.signed16(paceTimer);
  }

  void setPaceTimer(int ticks) {
    paceTimer = Bits.unsignedWord(ticks);
  }

  int getRetryCommand() {
    return retryCommand;
  }

  void setRetryCommand(int command) {
    retryCommand = Bits.unsignedWord(command);
  }

  /**
   * Where to repeat it.
   */
  CellPoint getRetryPosition() {
    return retryPosition;
  }

  void setRetryPosition(CellPoint cell) {
    retryPosition = cell;
  }

  // -- the original's memory: the fields in this order ----------------------------------------------------------------

  /**
   * The address of the land rule in the record of a deity.
   */
  static int getLandRuleAddress(int deity) {
    return Players.getAddress(deity) + LAND_RULE_PLACE;
  }

  /**
   * A byte that the original finds this far from the start of the record, even behind its end; behind the end of the
   * memory: 0.
   */
  private int getByteAt(int place) {
    final int address = Players.getAddress(number) + place;
    return address < GameState.SEGMENT_SIZE ? gameState.getByte(address) : 0;
  }

  void read(MemoryImage image) {
    mana = image.readDword();
    population = image.readDword();
    leader = image.readFigure(gameState);
    magnet = image.readObject(gameState);
    behaviour = Behaviour.of(image.readWord());
    final int colony = image.readWord();
    fungusColony = colony == 0 ? null : gameState.getEffect(colony - COLONY_MARK);
    newestWallPiece = image.readWallPiece(gameState);
    stormCloud = image.readEffectOrNull(gameState);
    upkeep = image.readDword();
    owner = image.readWord();
    control = Control.of(image.readWord());
    strongestWalkerPeople = image.readWord();
    strongestWalker = image.readFigure(gameState);
    oldestFounding = image.readWord();
    oldestSettlement = image.readFigure(gameState);
    settlements = image.readWord();
    pendingStrategy = image.readWord();
    modeTimer = image.readSignedWord();
    unknownAfterModeTimer = image.readWord();
    levelTimer = image.readSignedWord();
    settlementToLevel = image.readFigure(gameState);
    attackTimer = image.readSignedWord();
    strandedWalker = image.readFigure(gameState);
    strandedPosition = image.readCellPoint();
    drowningWalker = image.readFigure(gameState);
    retryCommand = image.readWord();
    retryPosition = image.readCellPoint();
    largestPopulation = image.readDword();
    highestMana = image.readDword();
    popularity = image.readWord();
    leadersLost = image.readWord();
    battlesWon = image.readWord();
    landRule = image.readWord();
    paceTimer = image.readWord();
    readProfile(image);
    readLevelSettings(image);
    strategyCount = image.readWord();
    leaderStrategyCount = image.readWord();
    for (int entry = 0; entry < STRATEGY_ENTRIES; entry++) {
      strategies[entry] = new StrategyEntry(image.readWord(), image.readWord());
    }
    effectsCast = image.readWord();
  }

  void write(MemoryImage image) {
    image.writeDword(mana);
    image.writeDword(population);
    image.writeObject(leader);
    image.writeObject(magnet);
    image.writeWord(behaviour.getCode());
    image.writeWord(fungusColony == null ? 0 : fungusColony.getPlace() + COLONY_MARK);
    image.writeWallPiece(newestWallPiece);
    image.writeEffectOrNull(stormCloud);
    image.writeDword(upkeep);
    image.writeWord(owner);
    image.writeWord(control.getCode());
    image.writeWord(strongestWalkerPeople);
    image.writeObject(strongestWalker);
    image.writeWord(oldestFounding);
    image.writeObject(oldestSettlement);
    image.writeWord(settlements);
    image.writeWord(pendingStrategy);
    image.writeWord(modeTimer);
    image.writeWord(unknownAfterModeTimer);
    image.writeWord(levelTimer);
    image.writeObject(settlementToLevel);
    image.writeWord(attackTimer);
    image.writeObject(strandedWalker);
    image.writeCellPoint(strandedPosition);
    image.writeObject(drowningWalker);
    image.writeWord(retryCommand);
    image.writeCellPoint(retryPosition);
    image.writeDword(largestPopulation);
    image.writeDword(highestMana);
    image.writeWord(popularity);
    image.writeWord(leadersLost);
    image.writeWord(battlesWon);
    image.writeWord(landRule);
    image.writeWord(paceTimer);
    writeProfile(image);
    writeLevelSettings(image);
    image.writeWord(strategyCount);
    image.writeWord(leaderStrategyCount);
    for (final StrategyEntry strategy : strategies) {
      image.writeWord(strategy.command());
      image.writeWord(strategy.aim());
    }
    image.writeWord(effectsCast);
  }

  private void readProfile(MemoryImage image) {
    for (int part = 0; part < LOOK_PARTS; part++) {
      looks[part] = image.readByte();
    }
    unknownAfterLooks = image.readByte();
    readExperience(image);
  }

  private void writeProfile(MemoryImage image) {
    for (final int look : looks) {
      image.writeByte(look);
    }
    image.writeByte(unknownAfterLooks);
    writeExperience(image);
  }

  private void readExperience(MemoryImage image) {
    for (int element = 0; element < ELEMENTS; element++) {
      experience[element] = image.readByte();
    }
    points = image.readWord();
  }

  private void writeExperience(MemoryImage image) {
    for (final int value : experience) {
      image.writeByte(value);
    }
    image.writeWord(points);
  }

  private void readLevelSettings(MemoryImage image) {
    wantedWalkers = image.readWord();
    startPeople = image.readWord();
    walkerSpeed = image.readWord();
    walkerWeapons = image.readWord();
    startMana = image.readWord();
    startUpkeep = image.readWord();
    startRules = image.readWord();
    pace = image.readWord();
    temper = image.readWord();
    unknownLevelSetting = image.readWord();
    magnetStart = image.readWord();
    for (int slot = 0; slot < EFFECT_SLOTS; slot++) {
      availability[slot] = image.readByte();
    }
  }

  private void writeLevelSettings(MemoryImage image) {
    image.writeWord(wantedWalkers);
    image.writeWord(startPeople);
    image.writeWord(walkerSpeed);
    image.writeWord(walkerWeapons);
    image.writeWord(startMana);
    image.writeWord(startUpkeep);
    image.writeWord(startRules);
    image.writeWord(pace);
    image.writeWord(temper);
    image.writeWord(unknownLevelSetting);
    image.writeWord(magnetStart);
    for (final int value : availability) {
      image.writeByte(value);
    }
  }
}
