package pop2.logic;

/**
 * A group of people or a creature: a walker, a settlement, a hero, somebody who burns or drowns, a corpse, one of the
 * neutral creatures. The kind says which of them, and it can change: a walker who builds becomes a settlement.
 *
 * <p>What only walkers or only settlements have is in the Role of the figure: Walker, Settlement or Ruin. What only a
 * hero has is in Hero.
 */
public final class Figure extends GameObject {

  /**
   * The bytes of a figure in the original's memory.
   */
  static final int SIZE = 52;

  /**
   * Where the number of people lies in the original's memory.
   */
  static final int PEOPLE_PLACE = 0x1A;

  private static final int GRAPHICS_CLASSES = 8;

  /**
   * The search range of a new walker: the 8 cells around him, as for a walker from a small house (an index into the
   * table of WalkerTables.getSearchCount, not a number of cells).
   */
  private static final int NEW_WALKER_SEARCH_RANGE = 2;

  private static final long WORD_RANGE = 65536;

  /**
   * How it moves. The figure keeps it in its other roles as well.
   */
  private final Walker walker = new Walker();

  private Role role = walker;

  /**
   * What it does now.
   */
  private ObjectState state;

  /**
   * The weapons: of a walker the size of the house he left. A settlement fights with those of the walker who built it.
   */
  private int strength;

  private long people;

  /**
   * Whom it fights.
   */
  private Figure partner;

  /**
   * The effect that struck it or carries it.
   */
  private Effect effect;

  /**
   * What only a hero has; null when it is none.
   */
  private Hero hero;

  /**
   * A neutral creature: which one.
   */
  private NeutralType neutralType = NeutralType.UNKNOWN;

  /**
   * The hero who chases it.
   */
  private Figure hunter;

  /**
   * Helen and those she charmed: the next of them. The link stays when somebody is free again or dies, and the original
   * still follows it then.
   */
  private Figure charmChain;

  /**
   * Who charmed it.
   */
  private Figure charmer;

  /**
   * An extra animation drawn over it, for example the plague (ObjectFlag.OVERLAY).
   */
  private int overlaySequence;

  private int graphicsClass;

  /**
   * A number of the original without a known purpose; it is only kept for the saved games.
   */
  private int unknownAfterHunter;

  Figure(GameState gameState, int address) {
    super(gameState, address);
  }

  /**
   * The place in the list of figures.
   */
  int getSlot() {
    return getAddress() / SIZE;
  }

  /**
   * The graphics class a new walker gets from its place (even, 0 - 14).
   */
  int getDefaultGraphicsClass() {
    return 2 * (getSlot() / 2 % GRAPHICS_CLASSES);
  }

  /**
   * Becomes the same as another figure, except for its place in the list.
   */
  void copyFrom(Figure other) {
    read(new MemoryImage(other.toBytes(), 0));
  }

  /**
   * The figure as the original stores it.
   */
  byte[] toBytes() {
    final byte[] bytes = new byte[SIZE];
    write(new MemoryImage(bytes, 0));
    return bytes;
  }

  /**
   * Forgets everything, as a new game leaves the places.
   */
  void clear() {
    read(new MemoryImage(new byte[SIZE], 0));
  }

  /**
   * The record becomes a new walker of the deity in the middle of the cell, with the speed, weapons and people of the
   * deity's level settings; it decides in the next tick where to go. It still has to be linked into the cell.
   */
  void becomeWalker(int deity, int cellX, int cellY) {
    final Player player = getGameState().getPlayer(deity);
    setKind(ObjectKind.WALKER);
    setOwner(deity);
    setGraphicsClass(getDefaultGraphicsClass());
    setCellX(cellX);
    setFineX(Position.CELL_MIDDLE);
    setCellY(cellY);
    setFineY(Position.CELL_MIDDLE);
    setAnimation(0);
    setFlags(0);
    walker.setVelocity(0, 0);
    walker.setSearchRange(NEW_WALKER_SEARCH_RANGE);
    walker.setSpeed(player.getWalkerSpeed());
    setStrength(player.getWalkerWeapons());
    setPeopleLowWord(player.getStartPeople());
    setState(ObjectState.DECIDE);
    walker.setNextState(ObjectState.DECIDE);
  }

  // -- its role ------------------------------------------------------------------------------------------------------

  /**
   * How it moves; also there while it is a settlement or a ruin.
   */
  public Walker getWalker() {
    return walker;
  }

  /**
   * What only a settlement has; null when it is none.
   */
  Settlement getSettlement() {
    return role instanceof Settlement settlement ? settlement : null;
  }

  /**
   * Whoever becomes something else than a settlement moves as a walker again, with the count of its old role.
   */
  @Override
  void setKind(ObjectKind kind) {
    super.setKind(kind);
    if (kind != ObjectKind.SETTLEMENT) {
      setStepsLeft(role.getCounter());
    }
  }

  void becomeSettlement(int foundingTick) {
    setKind(ObjectKind.SETTLEMENT);
    role = new Settlement(role.getCounter(), foundingTick);
  }

  void becomeRuin(int ticksLeft) {
    role = new Ruin(ticksLeft);
  }

  /**
   * A ruin for as many ticks as its old role has just counted: the original forgets to set the time (bug list point
   * 36).
   */
  void becomeRuinWithOldCounter() {
    becomeRuin(role.getCounter());
  }

  /**
   * One tick less until the ruin disappears.
   *
   * @return the ticks left
   */
  int countDownRuin() {
    final int ticksLeft = Bits.signed16(role.getCounter()) - 1;
    becomeRuin(ticksLeft);
    return ticksLeft;
  }

  int getStepsLeft() {
    return Bits.signed16(role.getCounter());
  }

  /**
   * It goes or waits for so many ticks. A settlement or a ruin becomes a walker by that, whatever its kind says: after
   * a fight without a winner the people of a house walk away, and the original still calls them a settlement.
   */
  void setStepsLeft(int value) {
    walker.setStepsLeft(value);
    role = walker;
  }

  // -- what it is and does -------------------------------------------------------------------------------------------

  /**
   * Whether the kind lies in the range of the figures (walkers to corpses).
   */
  public boolean isFigure() {
    return getKind().isFigure();
  }

  /**
   * Whether it is a walker or a settlement, and not somebody who dies.
   */
  boolean isWalkerOrSettlement() {
    return isKind(ObjectKind.WALKER) || isKind(ObjectKind.SETTLEMENT);
  }

  public ObjectState getState() {
    return state;
  }

  boolean isState(ObjectState other) {
    return state == other;
  }

  void setState(ObjectState state) {
    this.state = state;
  }

  // -- a hero or a creature ------------------------------------------------------------------------------------------

  /**
   * With the flag HERO it is a hero, without it none. The original keeps the numbers of a hero when he is none any
   * more, and once takes a walker with an old number for Helen (bug list point 76, always corrected).
   */
  @Override
  void setFlags(int value) {
    super.setFlags(value);
    if (!isFlag(ObjectFlag.HERO)) {
      hero = null;
    } else if (hero == null) {
      hero = new Hero(HeroType.PERSEUS, none(getGameState())); // (number 0)
    }
  }

  void becomeHero(HeroType type) {
    addFlag(ObjectFlag.HERO);
    hero.setType(type);
  }

  boolean isHero(HeroType type) {
    return hero != null && hero.getType() == type;
  }

  /**
   * Which hero it is; only for a hero.
   */
  public HeroType getHeroType() {
    return hero.getType();
  }

  /**
   * Whom a hero chases; nobody when it is no hero.
   */
  Figure getHeroTarget() {
    return hero != null ? hero.getTarget() : none(getGameState());
  }

  void setHeroTarget(Figure other) {
    hero.setTarget(other);
  }

  void clearHeroTarget() {
    hero.setTarget(none(getGameState()));
  }

  public NeutralType getNeutralType() {
    return neutralType;
  }

  /**
   * The original does not take the flag HERO from a creature in the place of a dead hero (bug list point 76, always
   * corrected).
   */
  void becomeCreature(NeutralType type) {
    setKind(ObjectKind.NEUTRAL);
    removeFlags(ObjectFlag.HERO);
    neutralType = type;
  }

  public boolean isNeutralType(NeutralType type) {
    return neutralType == type;
  }

  // -- its people and whom they fight --------------------------------------------------------------------------------

  /**
   * The effect record that struck or carries the record.
   */
  Effect getEffect() {
    return effect;
  }

  void setEffect(Effect other) {
    effect = other;
  }

  /**
   * Strength: the size of the house a walker left, its "weapons".
   */
  public int getStrength() {
    return strength;
  }

  int getSignedStrength() {
    return Bits.signed8(strength);
  }

  void setStrength(int value) {
    strength = Bits.unsignedByte(value);
  }

  /**
   * The people.
   */
  @Override
  public long getPeople() {
    return people;
  }

  int getPeopleLowWord() {
    return (int) Bits.unsignedWord(people);
  }

  int getSignedPeople() {
    return (int) people;
  }

  int getSignedPeopleLowWord() {
    return Bits.signed16(getPeopleLowWord());
  }

  void setPeople(long value) {
    people = Bits.unsigned32(value);
  }

  private void setPeopleLowWord(int value) {
    people = Bits.clearLowWord(people) + Bits.unsignedWord(value);
  }

  /**
   * The high word of the people.
   */
  int getSignedPeopleHighWord() {
    return Bits.signed16((int) (people / WORD_RANGE));
  }

  /**
   * The fight partner.
   */
  Figure getPartner() {
    return partner;
  }

  void setPartner(Figure other) {
    partner = other;
  }

  /**
   * The hero that chases this record.
   */
  Figure getHunter() {
    return hunter;
  }

  void setHunter(Figure other) {
    hunter = other;
  }

  public void clearHunter() {
    hunter = getGameState().getFigures().get(0);
  }

  /**
   * The chain of walkers charmed by Helen.
   */
  Figure getCharmChain() {
    return charmChain;
  }

  void setCharmChain(Figure other) {
    charmChain = other;
  }

  public void clearCharmChain() {
    charmChain = getGameState().getFigures().get(0);
  }

  /**
   * The hero who charmed this walker.
   */
  Figure getCharmer() {
    return charmer;
  }

  void setCharmer(Figure other) {
    charmer = other;
  }

  /**
   * An extra sequence drawn over the record, with flag 0x10.
   */
  public int getOverlaySequence() {
    return overlaySequence;
  }

  void setOverlaySequence(int value) {
    overlaySequence = Bits.unsignedWord(value);
  }

  /**
   * The graphics class of a walker.
   */
  int getGraphicsClass() {
    return graphicsClass;
  }

  public int getGraphicsClassLowByte() {
    return Bits.unsignedByte(graphicsClass);
  }

  void setGraphicsClass(int value) {
    graphicsClass = Bits.unsignedWord(value);
  }

  // -- the original's memory: the fields in this order ---------------------------------------------------------------

  @Override
  void read(MemoryImage image) {
    super.read(image);
    walker.setVelocity(image.readWord(), image.readWord());
    walker.setSpeed(image.readByte());
    final int levelledSize = image.readByte();
    final int counter = image.readWord();
    state = ObjectState.of(image.readByte());
    walker.setNextState(ObjectState.of(image.readByte()));
    walker.setSearchRange(image.readByte());
    strength = image.readByte();
    people = image.readDword();
    partner = image.readFigure(getGameState());
    effect = image.readEffect(getGameState());
    final Figure heroTarget = image.readFigure(getGameState());
    hunter = image.readFigure(getGameState());
    unknownAfterHunter = image.readWord();
    final int typeCode = image.readWord();
    charmChain = image.readFigure(getGameState());
    charmer = image.readFigure(getGameState());
    final int foundingTick = image.readWord();
    overlaySequence = image.readWord();
    graphicsClass = image.readWord();
    if (isKind(ObjectKind.NEUTRAL)) {
      becomeCreature(NeutralType.of(typeCode));
    }
    hero = isFlag(ObjectFlag.HERO) ? new Hero(HeroType.of(typeCode), heroTarget) : null;
    setStepsLeft(counter);
    if (state.isRuin()) {
      becomeRuin(counter);
    } else if (isKind(ObjectKind.SETTLEMENT)) {
      role = new Settlement(counter, foundingTick, levelledSize);
    }
  }

  /**
   * The numbers of a settlement or a hero are 0 for everybody else; the original leaves old ones there.
   */
  @Override
  void write(MemoryImage image) {
    super.write(image);
    final Settlement settlement = getSettlement();
    image.writeWord(walker.getVelocityX());
    image.writeWord(walker.getVelocityY());
    image.writeByte(walker.getSpeed());
    image.writeByte(settlement != null ? settlement.getLevelledSize() : 0);
    image.writeWord(role.getCounter());
    image.writeByte(state.getCode());
    image.writeByte(walker.getNextState().getCode());
    image.writeByte(walker.getSearchRange());
    image.writeByte(strength);
    image.writeDword(people);
    image.writeObject(partner);
    image.writeEffect(effect);
    image.writeObject(getHeroTarget());
    image.writeObject(hunter);
    image.writeWord(unknownAfterHunter);
    image.writeWord(getTypeCode());
    image.writeObject(charmChain);
    image.writeObject(charmer);
    image.writeWord(settlement != null ? settlement.getFoundingTick() : 0);
    image.writeWord(overlaySequence);
    image.writeWord(graphicsClass);
  }

  /**
   * The original has one place for the number of a hero and that of a neutral creature.
   */
  private int getTypeCode() {
    if (isKind(ObjectKind.NEUTRAL)) {
      return neutralType.getCode();
    }
    return hero != null ? hero.getType().getCode() : 0;
  }
}
