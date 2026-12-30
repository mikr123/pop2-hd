package pop2.land3d;

import com.jme3.math.FastMath;

/**
 * Random values that are always the same for the same numbers.
 */
final class Scatter {

  /**
   * 2^32 divided by the golden ratio: multiplied with it even neighbouring numbers land far from each other.
   */
  private static final int GOLDEN_STEP = 0x9E3779B9;

  /**
   * Odd numbers with irregular bits, which mix those of the given ones.
   */
  private static final int FACTOR_X = 0x1F1F1F1F;

  private static final int FACTOR_Z = 0x5F356495;
  private static final int FACTOR_NUMBER = 0x2C1B3C6D;
  private static final int FIRST_FACTOR = 0x85EBCA6B;
  private static final int SECOND_FACTOR = 0xC2B2AE35;

  /**
   * Only so many different values fit into a float without rounding.
   */
  private static final int VALUES = 1 << Float.PRECISION;

  private static final int UNUSED = 1 << Integer.SIZE - Float.PRECISION;

  private Scatter() {
  }

  /**
   * A value of a cell of the map, 0 to 1; number: which of them.
   */
  static float get(int x, int z, int number) {
    int mixed = x * FACTOR_X ^ z * FACTOR_Z ^ number * FACTOR_NUMBER;
    mixed = (mixed ^ mixed >>> 15) * FIRST_FACTOR;
    mixed = (mixed ^ mixed >>> 13) * SECOND_FACTOR;
    return toShare(mixed);
  }

  /**
   * A value of something with a number, 0 to 1; which: which of them.
   */
  static float get(int number, int which) {
    final float mixed = 43758.547f * FastMath.sin(12.9898f * number + 78.233f * which);
    return mixed - FastMath.floor(mixed);
  }

  /**
   * 0 to 1, far apart for things with neighbouring numbers.
   */
  static float get(int number) {
    return toShare(number * GOLDEN_STEP);
  }

  private static float toShare(int mixed) {
    return Integer.divideUnsigned(mixed, UNUSED) / (float) VALUES;
  }
}
