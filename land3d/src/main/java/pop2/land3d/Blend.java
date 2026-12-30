package pop2.land3d;

import com.jme3.math.FastMath;

/**
 * Values between two others.
 */
final class Blend {

  private static final int MOST_OF_BYTE = 255;

  private Blend() {
  }

  static float mix(float first, float second, float part) {
    return first + (second - first) * part;
  }

  /**
   * 0 up to from, 1 beyond to, between them without a bend at either end.
   */
  static float smoothStep(float from, float to, float value) {
    return smooth(FastMath.clamp((value - from) / (to - from), 0, 1));
  }

  /**
   * The same for a part that is known to lie between 0 and 1.
   */
  static float smooth(float part) {
    return part * part * (3 - 2 * part);
  }

  /**
   * A share of 0 to 1 as a value of a texture.
   */
  static byte toByte(float share) {
    return (byte) Math.round(MOST_OF_BYTE * FastMath.clamp(share, 0, 1));
  }
}
