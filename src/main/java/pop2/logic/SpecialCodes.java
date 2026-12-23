package pop2.logic;

/**
 * Which of the special codes from GAME OPTIONS are switched on. They are not part of a saved game.
 */
public final class SpecialCodes implements MemoryVariables {

  private static final int CODES = 0xC244;

  /**
   * One bit for each code (SpecialCode.getBit).
   */
  private int bits;

  public boolean isOn(SpecialCode code) {
    return (bits & code.getBit()) != 0;
  }

  /**
   * Switches a code on, or off again. A code without a bit is never on.
   */
  public void toggle(SpecialCode code) {
    bits ^= code.getBit();
  }

  /**
   * Switches off every other code.
   */
  public void keepOnly(SpecialCode code) {
    bits &= code.getBit();
  }

  public int getBits() {
    return bits;
  }

  @Override
  public void read(MemoryImage image) {
    bits = image.at(CODES).readWord();
  }

  @Override
  public void write(MemoryImage image) {
    image.at(CODES).writeWord(bits);
  }
}
