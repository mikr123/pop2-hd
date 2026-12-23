package pop2.logic;

import java.util.Arrays;

/**
 * Arithmetic with the 8, 16 and 32 bit numbers of the original in Java, whose int has 32 bits and a sign. The original
 * often relies on a value running over the end of its byte or word; the methods here cut it off in the same way and say
 * by their names what is meant. Also small helpers for byte arrays.
 */
public final class Bits {

  /**
   * The largest unsigned 16-bit value.
   */
  public static final int WORD_MAX = 0xFFFF;

  /**
   * The largest unsigned 8-bit value.
   */
  static final int BYTE_MAX = 0xFF;

  private static final int EVEN_BYTE_BITS = 0xFE;
  private static final int EVEN_WORD_BITS = 0xFFFE;
  private static final int HIGH_BYTE_BITS = 0xFF00;

  private Bits() {
  }

  public static int signed8(int value) {
    return (byte) value;
  }

  public static int signed16(int value) {
    return (short) value;
  }

  /**
   * Is the 16-bit value negative as a signed word?
   */
  public static boolean isNegativeWord(int value) {
    return signed16(value) < 0;
  }

  /**
   * Signed view of an unsigned 32-bit value.
   */
  public static long signed32(long value) {
    return (int) value;
  }

  public static int sign(long value) {
    return value > 0 ? 1 : value < 0 ? -1 : 0;
  }

  /**
   * The low 8 bits as an unsigned value 0..255 (also: a byte read without sign).
   */
  public static int unsignedByte(int value) {
    return value & 0xFF;
  }

  /**
   * The low 8 bits as an unsigned value 0..255.
   */
  public static long unsignedByte(long value) {
    return value & 0xFF;
  }

  /**
   * The low 16 bits as an unsigned value 0..65535 (a word of the original, as it wraps around).
   */
  public static int unsignedWord(int value) {
    return value & 0xFFFF;
  }

  /**
   * The low 16 bits as an unsigned value 0..65535.
   */
  public static long unsignedWord(long value) {
    return value & 0xFFFF;
  }

  /**
   * The value as an unsigned 32-bit number (a double word of the original).
   */
  public static long unsigned32(int value) {
    return value & 0xFFFFFFFFL;
  }

  /**
   * The low 32 bits as an unsigned value (a double word of the original, as it wraps around).
   */
  public static long unsigned32(long value) {
    return value & 0xFFFFFFFFL;
  }

  /**
   * The byte with bit 0 cleared (an even byte offset).
   */
  public static int evenByte(int value) {
    return value & EVEN_BYTE_BITS;
  }

  /**
   * The word with bit 0 cleared (an even word offset).
   */
  public static int evenWord(int value) {
    return value & EVEN_WORD_BITS;
  }

  /**
   * The high byte of a word with a new low byte.
   */
  public static int withLowByte(int word, int lowByte) {
    return (word & HIGH_BYTE_BITS) | lowByte;
  }

  /**
   * The value with its low 16 bits cleared (the high word of a double word in place).
   */
  public static long clearLowWord(long value) {
    return value & 0xFFFF0000L;
  }

  /**
   * The upper 16 of the lower 32 bits as an unsigned value.
   */
  static int getHighWord(long value) {
    return unsignedWord((int) (value >> Short.SIZE));
  }

  /**
   * The number with this upper and this lower word.
   */
  public static long toDword(long highWord, long lowWord) {
    return highWord * (WORD_MAX + 1) + lowWord;
  }

  /**
   * Word from a byte array, little endian.
   */
  public static int wordLittleEndian(byte[] bytes, int offset) {
    return unsignedByte(bytes[offset]) + 256 * unsignedByte(bytes[offset + 1]);
  }

  /**
   * Word from a byte array, big endian (the animation sequences of HSEQ.ANI).
   */
  public static int wordBigEndian(byte[] bytes, int offset) {
    return 256 * unsignedByte(bytes[offset]) + unsignedByte(bytes[offset + 1]);
  }

  public static int signedWordBigEndian(byte[] bytes, int offset) {
    return signed16(wordBigEndian(bytes, offset));
  }

  /**
   * Is this bit of the number set (0: the lowest one)?
   */
  public static boolean isBitSet(int value, int bit) {
    return (value & 1 << bit) != 0;
  }

  /**
   * Bytes from a hex string ("d0c0...").
   */
  public static byte[] toHex(String text) {
    final byte[] bytes = new byte[text.length() / 2];
    for (int index = 0; index < bytes.length; index++) {
      bytes[index] = (byte) Integer.parseInt(text.substring(2 * index, 2 * index + 2), 16);
    }
    return bytes;
  }

  /**
   * Where the bytes begin in the data (their first place), or -1.
   */
  public static int findBytes(byte[] data, byte[] wanted) {
    for (int start = 0; start + wanted.length <= data.length; start++) {
      if (Arrays.equals(data, start, start + wanted.length, wanted, 0, wanted.length)) {
        return start;
      }
    }
    return -1;
  }
}
