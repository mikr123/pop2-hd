package pop2.logic;

/**
 * An effect that is going on, such as a whirlwind that moves on, a volcano that still spits, a cloud, a tidal wave, a
 * fungus colony or a crack of an earthquake. The type says which one it is and what it does next, the detail holds what
 * only this kind of effect needs.
 */
public final class Effect extends GameObject {

  /**
   * The bytes of an effect in the original's memory.
   */
  static final int SIZE = 32;

  private int velocityX;
  private int velocityY;

  /**
   * Ticks to the next step, or the remaining life.
   */
  private int timer;

  private ProcessType type;

  private int strength;

  private EffectDetail detail = EffectDetail.NONE;

  /**
   * A number of the original without a known purpose; it is only kept for the saved games.
   */
  private int unknownAfterType;

  Effect(GameState gameState, int address) {
    super(gameState, address);
  }

  int getVelocityX() {
    return velocityX;
  }

  /**
   * How far it moves in a tick, in 1/256 of a cell.
   */
  public int getSignedVelocityX() {
    return Bits.signed16(velocityX);
  }

  void setVelocityX(int value) {
    velocityX = Bits.unsignedWord(value);
  }

  int getVelocityY() {
    return velocityY;
  }

  public int getSignedVelocityY() {
    return Bits.signed16(velocityY);
  }

  void setVelocityY(int value) {
    velocityY = Bits.unsignedWord(value);
  }

  public int getTimer() {
    return timer;
  }

  private int getSignedTimer() {
    return Bits.signed16(timer);
  }

  void setTimer(int value) {
    timer = Bits.unsignedWord(value);
  }

  /**
   * One tick less; the new value (signed).
   */
  int decrementTimer() {
    final int value = getSignedTimer() - 1;
    setTimer(value);
    return value;
  }

  ProcessType getType() {
    return type;
  }

  /**
   * A new effect begins in this place; it needs nothing of its own.
   */
  void start(ProcessType newType) {
    start(newType, EffectDetail.NONE);
  }

  void start(ProcessType newType, EffectDetail newDetail) {
    type = newType;
    detail = newDetail;
  }

  /**
   * What only this kind of effect has. The type of the effect says which kind that is.
   */
  <T extends EffectDetail> T getDetail(Class<T> kind) {
    return kind.cast(detail);
  }

  /**
   * From the next tick on the same effect does something else.
   */
  void setType(ProcessType type) {
    this.type = type;
  }

  /**
   * The strength or remaining length.
   */
  int getStrength() {
    return strength;
  }

  int getSignedStrength() {
    return Bits.signed16(strength);
  }

  void setStrength(int value) {
    strength = Bits.unsignedWord(value);
  }

  /**
   * One less; the new value (signed).
   */
  int decrementStrength() {
    final int value = getSignedStrength() - 1;
    setStrength(value);
    return value;
  }

  /**
   * A storm: the animation where its lightning strikes the ground, or 0.
   */
  public int getImpactAnimation() {
    return getDetail(EffectDetail.Storm.class).getImpact();
  }

  /**
   * A number that changes with every stroke of lightning from it, or 0 while there is none. The timer does not tell for
   * a bolt: it still has the value of the effect that was in its place before.
   */
  public int getStroke() {
    return detail instanceof EffectDetail.Bolt bolt ? bolt.getShape() + 1 : timer;
  }

  /**
   * Which part of the map it blows over if it is a wind that is still blowing, else null.
   */
  public WindFront getWindFront() {
    if (type != ProcessType.WIND || getOwner() == 0) {
      return null;
    }
    final Direction direction = getDetail(EffectDetail.Wind.class).direction();
    // (the line of cells it begins in is the last one it pushes to the left, but is left out on its way up)
    final int start =
        switch (direction) {
          case UP -> -getCellY();
          case RIGHT -> getCellX();
          case DOWN -> getCellY();
          case LEFT -> -(getCellX() + 1);
        };
    return new WindFront(direction.getDx(), direction.getDy(), start);
  }

  /**
   * How the original names an effect: how many bytes it lies after the first one.
   */
  int getPlace() {
    return getAddress() - GameState.EFFECTS_START;
  }

  /**
   * A crack: which crack tile it lays, counted from Tile.CRACK. (A crack has no picture of its own, so the original
   * keeps this number in the place of the animation.)
   */
  int getCrackTile() {
    return getAnimation();
  }

  void setCrackTile(int tile) {
    setAnimation(tile);
  }

  // -- the original's memory: the fields in this order ---------------------------------------------------------------

  @Override
  void read(MemoryImage image) {
    super.read(image);
    velocityX = image.readWord();
    velocityY = image.readWord();
    final int interval = image.readWord();
    timer = image.readWord();
    type = ProcessType.of(image.readByte());
    unknownAfterType = image.readByte();
    strength = image.readWord();
    detail =
        EffectDetail.read(getGameState(), type, interval, timer, image.readWord(), image.readWord(), image.readWord());
  }

  /**
   * What an effect does not need is 0; the original leaves there what the effect before it had.
   */
  @Override
  void write(MemoryImage image) {
    super.write(image);
    image.writeWord(velocityX);
    image.writeWord(velocityY);
    image.writeWord(detail.getInterval());
    image.writeWord(detail.getTimerPlace(timer));
    image.writeByte(type.getCode());
    image.writeByte(unknownAfterType);
    image.writeWord(strength);
    image.writeWord(detail.getParameter());
    image.writeWord(detail.getSecondParameter());
    image.writeWord(detail.getVariant());
  }
}
