package pop2.logic;

/**
 * An entry of the scenario (Scenario): at its tick the neutral owner gives a command at a point of the map.
 */
public final class ScenarioEvent {

  /**
   * The bytes of an entry in the original's memory.
   */
  static final int SIZE = 6;

  /**
   * Command codes are even and below this limit.
   */
  private static final int COMMAND_LIMIT = 0x80;

  /**
   * The tick the entry is due at (0: an empty entry).
   */
  private int tick;

  private int command;
  private int x;
  private int y;

  /**
   * May a code entered by hand be stored as the command of an entry?
   */
  public static boolean isValidCommandCode(int code) {
    return code % 2 == 0 && code < COMMAND_LIMIT;
  }

  boolean isEmpty() {
    return tick == 0;
  }

  public int getTick() {
    return tick;
  }

  public void setTick(int newTick) {
    tick = Bits.unsignedWord(newTick);
  }

  /**
   * The number of the command. The original stores a word but uses only its low byte.
   */
  public int getCommandCode() {
    return Bits.unsignedByte(command);
  }

  public void setCommandCode(int code) {
    command = Bits.unsignedWord(code);
  }

  public int getX() {
    return x;
  }

  public void setX(int newX) {
    x = Bits.unsignedByte(newX);
  }

  public int getY() {
    return y;
  }

  public void setY(int newY) {
    y = Bits.unsignedByte(newY);
  }

  // -- the original's memory: the fields in this order ---------------------------------------------------------------

  void read(MemoryImage image) {
    tick = image.readWord();
    command = image.readWord();
    x = image.readByte();
    y = image.readByte();
  }

  void write(MemoryImage image) {
    image.writeWord(tick);
    image.writeWord(command);
    image.writeByte(x);
    image.writeByte(y);
  }
}
