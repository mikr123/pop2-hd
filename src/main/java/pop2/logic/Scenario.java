package pop2.logic;

/**
 * The scenario of a level: the list of commands that happen by themselves at a certain tick. GameProgress knows which
 * entry comes next.
 *
 * <p>The original has room for 50 entries (0x4FDA to 0x5105); a level of CONQUEST.DAT fills only the first ten.
 */
public final class Scenario implements MemoryPart {

  /**
   * The number of entries there is room for.
   */
  public static final int ENTRIES = 50;

  /**
   * The number of entries that a level brings along.
   */
  static final int LEVEL_ENTRIES = 10;

  /**
   * Where the entries begin in the original's memory.
   */
  private static final int START = 0x4FDA;

  private final GameState gameState;
  private final ScenarioEvent[] events = new ScenarioEvent[ENTRIES];

  Scenario(GameState gameState) {
    this.gameState = gameState;
    for (int number = 0; number < ENTRIES; number++) {
      events[number] = new ScenarioEvent();
    }
  }

  /**
   * The entry with this number, from 0.
   */
  public ScenarioEvent getEvent(int number) {
    return events[number];
  }

  /**
   * Has the scenario passed the entry already?
   */
  public boolean isDone(int number) {
    return number < gameState.getProgress().getNextEventNumber();
  }

  /**
   * The next entry if its tick has come, and goes on to the one after it; else null. An empty entry (tick 0) ends the
   * scenario.
   */
  ScenarioEvent takeDueEvent() {
    final int number = gameState.getProgress().getNextEventNumber();
    if (number >= ENTRIES) {
      return null;
    }
    final ScenarioEvent event = events[number];
    if (event.getTick() == 0 || event.getTick() > gameState.getProgress().getShortTick()) {
      return null;
    }
    gameState.getProgress().setNextEventNumber(number + 1);
    return event;
  }

  /**
   * Begins the scenario of a level, whose entries are at the place start of the file.
   */
  void startLevel(byte[] conquest, int start) {
    final MemoryImage image = new MemoryImage(conquest, start);
    for (int number = 0; number < LEVEL_ENTRIES; number++) {
      events[number].read(image);
    }
    gameState.getProgress().setNextEventNumber(0);
  }

  // -- the original's memory -----------------------------------------------------------------------------------------

  @Override
  public int getStart() {
    return START;
  }

  @Override
  public int getSize() {
    return ScenarioEvent.SIZE * ENTRIES;
  }

  @Override
  public void read(MemoryImage image) {
    for (final ScenarioEvent event : events) {
      event.read(image);
    }
  }

  @Override
  public void write(MemoryImage image) {
    for (final ScenarioEvent event : events) {
      event.write(image);
    }
  }
}
