package pop2.logic;

/**
 * What only a settlement has: when it pays its deity and when it was founded. Its size is the sub type of the figure.
 */
final class Settlement implements Role {

  private int ticksSincePayment;
  private final int foundingTick;

  /**
   * Its size when the computer deity last levelled the land around it; 0 when it has not yet done so.
   */
  private int levelledSize;

  /**
   * A new settlement does not start to count at 0 but goes on with the steps its walker had left. So most of them pay
   * for the first time after a few ticks already.
   */
  Settlement(int walkerSteps, int foundingTick) {
    this(walkerSteps, foundingTick, 0);
  }

  Settlement(int ticksSincePayment, int foundingTick, int levelledSize) {
    this.ticksSincePayment = Bits.unsignedWord(ticksSincePayment);
    this.foundingTick = Bits.unsignedWord(foundingTick);
    this.levelledSize = Bits.unsignedByte(levelledSize);
  }

  /**
   * Counts one tick on; true when it is time to pay.
   *
   * @param period the ticks between two payments
   */
  boolean countTick(int period) {
    // a 16-bit counter: a house just taken in battle still has
    // the walker's 0xFF FF there, which wraps to 0 (no payout)
    final int counter = Bits.unsignedWord(ticksSincePayment + 1);
    final boolean payment = counter >= period;
    ticksSincePayment = payment ? 0 : counter;
    return payment;
  }

  @Override
  public int getCounter() {
    return ticksSincePayment;
  }

  int getFoundingTick() {
    return foundingTick;
  }

  int getLevelledSize() {
    return levelledSize;
  }

  void setLevelledSize(int size) {
    levelledSize = Bits.unsignedByte(size);
  }
}
