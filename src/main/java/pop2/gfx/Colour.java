package pop2.gfx;

import pop2.logic.Bits;

/**
 * Everything about a single colour: taking it apart and putting it together, and the few fixed ones. The pictures keep
 * colours as 32-bit numbers (ARGB: alpha in the top byte, then red, green, blue); this class spares the rest of the
 * program the shifting of bits.
 */
public final class Colour {

  /**
   * The alpha byte of a colour.
   */
  static final int ALPHA_MASK = 0xFF000000;

  /**
   * The red, green and blue bytes of a colour.
   */
  static final int RGB_MASK = 0x00FFFFFF;

  public static final int BLACK = 0xFF000000;

  public static final int WHITE = 0xFFFFFFFF;

  private Colour() {
  }

  /**
   * The colour with full alpha (its own alpha dropped).
   */
  public static int opaque(int colour) {
    return ALPHA_MASK | (colour & RGB_MASK);
  }

  /**
   * The colour from red, green and blue 0..255, opaque.
   */
  public static int of(int red, int green, int blue) {
    return ALPHA_MASK | red << 16 | green << 8 | blue;
  }

  /**
   * The colour's red, green and blue bytes with the given alpha 0..255.
   */
  public static int withAlpha(int colour, int alpha) {
    return (colour & RGB_MASK) | alpha << 24;
  }

  public static int alphaOf(int colour) {
    return colour >>> 24;
  }

  public static int redOf(int colour) {
    return Bits.unsignedByte(colour >> 16);
  }

  public static int greenOf(int colour) {
    return Bits.unsignedByte(colour >> 8);
  }

  public static int blueOf(int colour) {
    return Bits.unsignedByte(colour);
  }

  /**
   * The red, green and blue bytes without alpha.
   */
  public static int rgbOf(int colour) {
    return colour & RGB_MASK;
  }

  /**
   * Whether the colour is fully opaque (alpha 255).
   */
  public static boolean isOpaque(int colour) {
    return (colour & ALPHA_MASK) == ALPHA_MASK;
  }

  /**
   * Whether red, green and blue are all 0 (any alpha).
   */
  static boolean isBlackRgb(int colour) {
    return (colour & RGB_MASK) == 0;
  }
}
