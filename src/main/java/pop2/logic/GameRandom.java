package pop2.logic;

/**
 * The game's random generator: every step multiplies the 32-bit state; the number is bits 8 - 22. The effects, the
 * objects, the computer deity and the level building all draw from it.
 */
public final class GameRandom implements MemoryVariables {

  /**
   * The state when it is 0, and the multiplier of each step.
   */
  private static final long START_SEED = 12_345_678L; // (0x00BC614E)

  private static final long MULTIPLIER = 3_141_592_621L; // (0xBB40E62D)

  /**
   * The number: bits 8 - 22 of the state.
   */
  private static final int DIVISOR = 256;

  private static final int RANGE = 32768;

  /**
   * Where the original keeps the state.
   */
  private static final int STATE = 0xB38C;

  private long state;

  long getState() {
    return state;
  }

  /**
   * The same state always gives the same numbers again.
   */
  public void setState(long state) {
    this.state = Bits.unsigned32(state);
  }

  /**
   * The next number, 0 to 32767.
   */
  public int next() {
    state = Bits.unsigned32((state == 0 ? START_SEED : state) * MULTIPLIER);
    return (int) (state / DIVISOR % RANGE);
  }

  /**
   * The next number, drawn at a call site of the original (`callSite`, its code address). The call site does not change
   * the number; it names the place in the reports and in the verification, which could feed values logged from the
   * original by call site.
   */
  int next(String callSite) {
    return next();
  }

  @Override
  public void read(MemoryImage image) {
    state = image.at(STATE).readDword();
  }

  @Override
  public void write(MemoryImage image) {
    image.at(STATE).writeDword(state);
  }
}
