package pop2.logic;

/**
 * Properties of an object that can apply at the same time, such as leader or hero: one bit each in byte +0x0D of its
 * record.
 */
public enum ObjectFlag {

  /**
   * The deity's leader (the sun or the medusa over the figure).
   */
  LEADER(0x01),
  /**
   * A hero (with his hero type in +0x28).
   */
  HERO(0x02),
  /**
   * A settlement asked to send out a walker.
   */
  WALKER_REQUESTED(0x04),
  /**
   * A walker charmed by Helen.
   */
  CHARMED(0x08),
  /**
   * An extra sequence is drawn over the record (+0x30), e.g. the plague.
   */
  OVERLAY(0x10);

  /**
   * The bit in byte +0x0D.
   */
  private final int bit;

  ObjectFlag(int bit) {
    this.bit = bit;
  }

  /**
   * Whether the flags byte has this flag.
   */
  boolean isIn(int flags) {
    return (flags & bit) != 0;
  }

  /**
   * The bits of these flags together.
   */
  public static int maskOf(ObjectFlag... flags) {
    int mask = 0;
    for (final ObjectFlag flag : flags) {
      mask |= flag.bit;
    }
    return mask;
  }

  int getBit() {
    return bit;
  }
}
