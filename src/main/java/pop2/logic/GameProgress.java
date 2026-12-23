package pop2.logic;

/**
 * How far the game has come: the clock, what happens next, and the switches and counters that hold for the whole game.
 */
public final class GameProgress implements MemoryVariables {

  // where the original keeps the values
  private static final int FIGURE_LIST_FULL = 0xB328;
  private static final int SCORE = 0xB32C;
  private static final int CHANGED_CORNERS = 0xB32E;
  private static final int NEXT_NEUTRAL_TICK = 0xB334;
  private static final int NEXT_EVENT = 0xB33A;
  private static final int PAINT_MODE = 0xB33E;
  private static final int ARMAGEDDON = 0xB342;
  private static final int LAND_CHANGES = 0xB35E;
  private static final int PAUSED = 0xB368;
  private static final int TICK = 0xB36C;
  private static final int SPEED = 0xB3AC;

  private long tick;
  private int speed;
  private boolean paused;
  private boolean paintMode;
  private boolean armageddon;
  private int score;
  private int nextEventNumber;
  private long nextNeutralTick;
  private boolean figureListFull;
  private int changedCorners;
  private int landChanges;

  /**
   * The ticks since the level began.
   */
  public long getTick() {
    return tick;
  }

  /**
   * The lower 16 bits of the tick: most places of the original look only at them, so for them the count starts again
   * after 65536 ticks.
   */
  public int getShortTick() {
    return (int) Bits.unsignedWord(tick);
  }

  void nextTick() {
    tick = Bits.unsigned32(tick + 1);
  }

  /**
   * GAME SPEED, 0 to 15: how many beats of the original's timer (72.8 in a second) one tick takes.
   */
  public int getSpeed() {
    return speed;
  }

  public void setSpeed(int speed) {
    this.speed = Bits.unsignedWord(speed);
  }

  /**
   * Notes for the saved game that the pause has begun or ended. The game itself does not ask for it.
   */
  public void togglePaused() {
    paused = !paused;
  }

  /**
   * The paint mode: land, people, trees and rocks can be set freely.
   */
  public boolean isPaintMode() {
    return paintMode;
  }

  public void setPaintMode(boolean paintMode) {
    this.paintMode = paintMode;
  }

  /**
   * Has Armageddon been cast?
   */
  boolean isArmageddon() {
    return armageddon;
  }

  void beginArmageddon() {
    armageddon = true;
  }

  /**
   * The score of the last level that was finished, at most 65535.
   */
  int getScore() {
    return score;
  }

  void setScore(int score) {
    this.score = score;
  }

  /**
   * The number of the entry of the scenario that comes next.
   */
  int getNextEventNumber() {
    return nextEventNumber;
  }

  void setNextEventNumber(int number) {
    nextEventNumber = number;
  }

  /**
   * The tick from which on the next neutral creature may appear.
   */
  long getNextNeutralTick() {
    return nextNeutralTick;
  }

  void setNextNeutralTick(long tick) {
    nextNeutralTick = Bits.unsigned32(tick);
  }

  /**
   * Was there no free place for another figure in this tick? Then nobody looks for one again until the next tick.
   */
  boolean isFigureListFull() {
    return figureListFull;
  }

  void setFigureListFull(boolean full) {
    figureListFull = full;
  }

  /**
   * How many corners the last change of the land moved; the next one is charged for them (bug list point 34).
   */
  public int getChangedCorners() {
    return changedCorners;
  }

  void setChangedCorners(int corners) {
    changedCorners = Bits.unsignedWord(corners);
  }

  /**
   * Counts the changes of the land. The number itself is only kept for the saved game.
   */
  void addLandChanges(int changes) {
    landChanges = Bits.unsignedWord(landChanges + changes);
  }

  @Override
  public void read(MemoryImage image) {
    figureListFull = image.at(FIGURE_LIST_FULL).readWord() != 0;
    score = image.at(SCORE).readWord();
    changedCorners = image.at(CHANGED_CORNERS).readWord();
    nextNeutralTick = image.at(NEXT_NEUTRAL_TICK).readDword();
    nextEventNumber = image.at(NEXT_EVENT).readWord() / ScenarioEvent.SIZE; // (the original counts the bytes)
    paintMode = image.at(PAINT_MODE).readWord() != 0;
    armageddon = image.at(ARMAGEDDON).readWord() != 0;
    landChanges = image.at(LAND_CHANGES).readWord();
    paused = image.at(PAUSED).readWord() != 0;
    tick = image.at(TICK).readDword();
    speed = image.at(SPEED).readWord();
  }

  @Override
  public void write(MemoryImage image) {
    image.at(FIGURE_LIST_FULL).writeWord(figureListFull ? 1 : 0);
    image.at(SCORE).writeWord(score);
    image.at(CHANGED_CORNERS).writeWord(changedCorners);
    image.at(NEXT_NEUTRAL_TICK).writeDword(nextNeutralTick);
    image.at(NEXT_EVENT).writeWord(nextEventNumber * ScenarioEvent.SIZE);
    image.at(PAINT_MODE).writeWord(paintMode ? Bits.WORD_MAX : 0);
    image.at(ARMAGEDDON).writeWord(armageddon ? 1 : 0);
    image.at(LAND_CHANGES).writeWord(landChanges);
    image.at(PAUSED).writeWord(paused ? Bits.WORD_MAX : 0);
    image.at(TICK).writeDword(tick);
    image.at(SPEED).writeWord(speed);
  }
}
