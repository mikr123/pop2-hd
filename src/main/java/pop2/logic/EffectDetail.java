package pop2.logic;

/**
 * What only one kind of effect needs, in a type of its own for each of them. The original keeps all of that in the same
 * places, whose meaning depends on the effect; the methods here give the numbers for these places.
 */
interface EffectDetail {

  /**
   * For the effects that need nothing of their own: an erupting volcano, bombs and rays of fire.
   */
  EffectDetail NONE = new EffectDetail() {};

  /**
   * An offset that means "no bolt".
   */
  int NO_BOLT = Bits.WORD_MAX;

  /**
   * Some places hold two numbers of one byte each: first + 256 * second.
   */
  int BYTE_RANGE = 256;

  /**
   * +0x12: a speed or the ticks between two steps.
   */
  default int getInterval() {
    return 0;
  }

  /**
   * +0x1A.
   */
  default int getParameter() {
    return 0;
  }

  /**
   * +0x1C.
   */
  default int getSecondParameter() {
    return 0;
  }

  /**
   * +0x1E.
   */
  default int getVariant() {
    return 0;
  }

  /**
   * +0x14: the timer of the effect, unless it needs this place for something else.
   */
  default int getTimerPlace(int timer) {
    return timer;
  }

  /**
   * The detail of an effect of this type from the places of the original.
   */
  static EffectDetail read(
      GameState gameState, ProcessType type, int interval, int timer, int parameter, int secondParameter, int variant) {
    return switch (type) {
      case VOLCANO_GROW -> new Volcano(timer / Volcano.UNIT);
      case FIRE_RISE, FIRE_MOVE, FIRE_END, WHIRLWIND_RISE, WHIRLWIND_MOVE, WHIRLWIND_END -> new Drift(interval);
      case WHIRLPOOL, WHIRLPOOL_2 -> new Whirlpool(interval);
      case QUAKE_SPREAD, QUAKE_HOLD, QUAKE_HEAL -> new Crack(parameter / BYTE_RANGE, interval);
      case LAVA, BASALT -> new Stream(Direction.of(parameter / Stream.UNIT));
      case WAVE, WAVE_NEXT_TICK -> new Wave(Direction.of(parameter / Wave.UNIT));
      case WIND -> new Wind(Direction.of(parameter / Wind.UNIT), interval);
      case CLOUD, CLOUD_FADE -> new Cloud(readBolt(gameState, parameter));
      case BOLT -> new Bolt(gameState.getEffect(secondParameter), readBolt(gameState, parameter), variant);
      case STORM, STORM_END -> new Storm(parameter);
      case FUNGUS_WAIT, FUNGUS -> new Colony(interval, parameter, secondParameter);
      default -> NONE;
    };
  }

  private static Effect readBolt(GameState gameState, int place) {
    return Bits.isNegativeWord(place) ? null : gameState.getEffect(place);
  }

  private static int getPlace(Effect bolt) {
    return bolt == null ? NO_BOLT : bolt.getPlace();
  }

  /**
   * A fire column or a whirlwind, which wanders about.
   *
   * @param speed how far it moves in a tick, in 1/256 of a cell
   */
  record Drift(int speed) implements EffectDetail {

    public Drift {
      speed = Bits.unsignedByte(speed);
    }

    @Override
    public int getInterval() {
      return speed;
    }
  }

  /**
   * A volcano that is still growing.
   *
   * @param stage how far it has grown: a row of the table of its stages
   */
  record Volcano(int stage) implements EffectDetail {

    private static final int UNIT = 4;

    @Override
    public int getTimerPlace(int timer) {
      return UNIT * stage;
    }
  }

  /**
   * A whirlpool.
   *
   * @param interval the ticks until it moves on
   */
  record Whirlpool(int interval) implements EffectDetail {

    public Whirlpool {
      interval = Bits.unsignedByte(interval);
    }

    @Override
    public int getInterval() {
      return interval;
    }
  }

  /**
   * A crack of an earthquake.
   *
   * @param direction the direction it runs in, 0 to 15
   * @param interval the ticks between two steps
   */
  record Crack(int direction, int interval) implements EffectDetail {

    public Crack {
      direction = Bits.unsignedByte(direction);
      interval = Bits.unsignedByte(interval);
    }

    @Override
    public int getInterval() {
      return interval;
    }

    @Override
    public int getParameter() {
      return BYTE_RANGE * direction;
    }
  }

  /**
   * Flowing lava, or the basalt it becomes over water.
   *
   * @param direction where it flows
   */
  record Stream(Direction direction) implements EffectDetail {

    private static final int UNIT = 2;

    @Override
    public int getParameter() {
      return UNIT * direction.getIndex();
    }
  }

  /**
   * A piece of a tidal wave.
   *
   * @param direction where it runs
   */
  record Wave(Direction direction) implements EffectDetail {

    private static final int UNIT = 4;

    @Override
    public int getParameter() {
      return UNIT * direction.getIndex();
    }
  }

  /**
   * The wind.
   *
   * @param direction where it blows
   * @param speed how far it pushes everything in a tick, in 1/256 of a cell
   */
  record Wind(Direction direction, int speed) implements EffectDetail {

    private static final int UNIT = 2;

    public Wind {
      speed = Bits.unsignedByte(speed);
    }

    @Override
    public int getInterval() {
      return speed;
    }

    @Override
    public int getParameter() {
      return UNIT * direction.getIndex();
    }
  }

  /**
   * The storm cloud of a deity.
   */
  final class Cloud implements EffectDetail {

    /**
     * The newest of its bolts; each bolt knows the one before it. Null: none.
     */
    private Effect newestBolt;

    Cloud(Effect newestBolt) {
      this.newestBolt = newestBolt;
    }

    Effect getNewestBolt() {
      return newestBolt;
    }

    void setNewestBolt(Effect bolt) {
      newestBolt = bolt;
    }

    @Override
    public int getParameter() {
      return getPlace(newestBolt);
    }
  }

  /**
   * A bolt of lightning.
   */
  final class Bolt implements EffectDetail {

    private final Effect cloud;

    /**
     * The bolt of the same cloud before it, or null.
     */
    private final Effect previousBolt;

    /**
     * A random number for the shape; only the original uses it, so it is kept for the saved games.
     */
    private int shape;

    Bolt(Effect cloud, Effect previousBolt, int shape) {
      this.cloud = cloud;
      this.previousBolt = previousBolt;
      this.shape = Bits.unsignedWord(shape);
    }

    Effect getCloud() {
      return cloud;
    }

    Effect getPreviousBolt() {
      return previousBolt;
    }

    void setShape(int value) {
      shape = Bits.unsignedWord(value);
    }

    @Override
    public int getParameter() {
      return getPlace(previousBolt);
    }

    @Override
    public int getSecondParameter() {
      return cloud.getPlace();
    }

    @Override
    public int getVariant() {
      return shape;
    }
  }

  /**
   * One of the clouds of a storm.
   */
  final class Storm implements EffectDetail {

    /**
     * The animation where its lightning strikes the ground; 0: none at the moment.
     */
    private int impact;

    Storm(int impact) {
      setImpact(impact);
    }

    int getImpact() {
      return impact;
    }

    void setImpact(int animation) {
      impact = Bits.unsignedWord(animation);
    }

    @Override
    public int getParameter() {
      return impact;
    }
  }

  /**
   * A colony of fungus: how large its areas are. The upper left cell of the area is the cell of the effect, that of the
   * area before is in its fine position. Width and height are the distance to the last column and row.
   */
  final class Colony implements EffectDetail {

    /**
     * The ticks between two generations.
     */
    private final int interval;

    private int areaWidth;
    private int areaHeight;

    /**
     * The same for the area of the generation before.
     */
    private int lastAreaWidth;

    private int lastAreaHeight;

    Colony(int interval) {
      this(interval, 0, 0);
    }

    Colony(int interval, int area, int lastArea) {
      this.interval = Bits.unsignedByte(interval);
      setAreaWidth(area);
      setAreaHeight(area / BYTE_RANGE);
      setLastAreaWidth(lastArea);
      setLastAreaHeight(lastArea / BYTE_RANGE);
    }

    @Override
    public int getInterval() {
      return interval;
    }

    int getAreaWidth() {
      return areaWidth;
    }

    void setAreaWidth(int value) {
      areaWidth = Bits.unsignedByte(value);
    }

    int getAreaHeight() {
      return areaHeight;
    }

    void setAreaHeight(int value) {
      areaHeight = Bits.unsignedByte(value);
    }

    int getLastAreaWidth() {
      return lastAreaWidth;
    }

    void setLastAreaWidth(int value) {
      lastAreaWidth = Bits.unsignedByte(value);
    }

    int getLastAreaHeight() {
      return lastAreaHeight;
    }

    void setLastAreaHeight(int value) {
      lastAreaHeight = Bits.unsignedByte(value);
    }

    @Override
    public int getParameter() {
      return areaWidth + BYTE_RANGE * areaHeight;
    }

    @Override
    public int getSecondParameter() {
      return lastAreaWidth + BYTE_RANGE * lastAreaHeight;
    }
  }
}
