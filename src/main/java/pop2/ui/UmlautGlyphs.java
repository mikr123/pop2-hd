package pop2.ui;

import java.util.Arrays;
import pop2.gfx.Colour;
import pop2.gfx.Scaling;

/**
 * The German umlauts Ä, Ö and Ü for the original's font, which has capitals only: the letter A, O or U, five of its
 * rows left out so that it is squeezed into the lower eleven rows, with two dots above it. The hi-res version is put
 * together the same way from the hi-res letter and the hi-res full stop.
 */
final class UmlautGlyphs {

  /**
   * The glyph size of the original's font.
   */
  private static final int SIZE = 16;

  /**
   * The letters the umlauts are made of, in the order of {@link Sign#UMLAUTS}.
   */
  private static final String LETTERS = "AOU";

  /**
   * The rows left out of each letter (row 0 is empty in all three): A loses rows of its point, O and U rows of their
   * straight sides.
   */
  private static final int[][] LEFT_OUT_ROWS = {{0, 2, 4, 7, 8}, {0, 6, 7, 8, 9}, {0, 4, 5, 6, 7}};

  /**
   * The rows above the squeezed letter: the dots and one free row.
   */
  private static final int TOP_ROWS = 5;

  /**
   * The left columns of the two dots.
   */
  private static final int[] DOT_COLUMNS = {2, 10};

  /**
   * Colour numbers of the font: the requester background (transparent), the dark edge, the light top, the letter
   * colour, its shade and black.
   */
  private static final int BACKGROUND = 13;

  private static final int EDGE = 1;
  private static final int LIGHT = 5;
  private static final int GOLD = 10;
  private static final int SHADE = 9;
  private static final int BLACK = 0;

  /**
   * A dot in the font's colours (5 x 4; the background stays as it is).
   */
  private static final int[][] DOT = {
    {BACKGROUND, EDGE, EDGE, EDGE, BACKGROUND},
    {EDGE, LIGHT, GOLD, GOLD, EDGE},
    {EDGE, GOLD, GOLD, SHADE, BLACK},
    {BACKGROUND, BLACK, BLACK, BLACK, BACKGROUND}
  };

  /**
   * The full stop's dot in the original's font lies in its lower half: from this row on (the hi-res dots are made of
   * it).
   */
  private static final int STOP_TOP = 8;

  private UmlautGlyphs() {
  }

  /**
   * The font with the three umlauts appended (glyphs {@link Sign#FIRST_UMLAUT_GLYPH} on).
   */
  static byte[][] appendTo(byte[][] font) {
    final byte[][] extended = Arrays.copyOf(font, Sign.FIRST_UMLAUT_GLYPH + LETTERS.length());
    for (int umlaut = 0; umlaut < LETTERS.length(); umlaut++) {
      final byte[] letter = font[Sign.glyphIndex(LETTERS.charAt(umlaut))];
      final byte[] glyph = new byte[SIZE * SIZE];
      Arrays.fill(glyph, (byte) BACKGROUND);
      int target = TOP_ROWS;
      for (int row = 0; row < SIZE; row++) {
        if (!isLeftOut(umlaut, row)) {
          System.arraycopy(letter, SIZE * row, glyph, SIZE * target, SIZE);
          target++;
        }
      }
      for (final int left : DOT_COLUMNS) {
        for (int row = 0; row < DOT.length; row++) {
          for (int column = 0; column < DOT[row].length; column++) {
            if (DOT[row][column] != BACKGROUND) {
              glyph[SIZE * row + left + column] = (byte) DOT[row][column];
            }
          }
        }
      }
      extended[Sign.FIRST_UMLAUT_GLYPH + umlaut] = glyph;
    }
    return extended;
  }

  private static boolean isLeftOut(int umlaut, int row) {
    for (final int leftOut : LEFT_OUT_ROWS[umlaut]) {
      if (leftOut == row) {
        return true;
      }
    }
    return false;
  }

  /**
   * The letter an umlaut glyph is made of (its glyph number).
   */
  static int getLetterGlyph(int umlautGlyph) {
    return Sign.glyphIndex(LETTERS.charAt(umlautGlyph - Sign.FIRST_UMLAUT_GLYPH));
  }

  /**
   * The full stop's glyph number (the hi-res dots).
   */
  static int getStopGlyph() {
    return Sign.glyphIndex('.');
  }

  /**
   * The smallest box around the full stop's dot (left, top, right, bottom; the pixels that are not transparent).
   */
  private static int[] getOpaqueBox(int[] stop, int side, int factor) {
    int left = side;
    int top = side;
    int right = 0;
    int bottom = 0;
    for (int row = factor * STOP_TOP; row < side; row++) {
      for (int column = 0; column < side; column++) {
        if (Colour.alphaOf(stop[side * row + column]) != 0) {
          left = Math.min(left, column);
          top = Math.min(top, row);
          right = Math.max(right, column + 1);
          bottom = Math.max(bottom, row + 1);
        }
      }
    }
    return right > left && bottom > top ? new int[] {left, top, right, bottom} : new int[] {0, 0, side, side};
  }

  /**
   * The hi-res umlaut in the given size, from the letter and the full stop in a size of a multiple of 16 (ARGB, the
   * background transparent): the letter's rows moved as in the original's size, the stop's dot made smaller and put
   * twice above it.
   *
   * @param umlautGlyph the umlaut's glyph number
   * @param letter the letter in side x side pixels
   * @param stop the full stop in side x side pixels
   * @param side a multiple of 16
   */
  static int[] buildHighRes(int umlautGlyph, int[] letter, int[] stop, int side) {
    final int umlaut = umlautGlyph - Sign.FIRST_UMLAUT_GLYPH;
    final int factor = side / SIZE;
    final int[] out = new int[side * side];
    int target = TOP_ROWS;
    for (int row = 0; row < SIZE; row++) {
      if (!isLeftOut(umlaut, row)) {
        System.arraycopy(letter, side * factor * row, out, side * factor * target, side * factor);
        target++;
      }
    }
    final int[] box = getOpaqueBox(stop, side, factor);
    final int stopWidth = box[2] - box[0];
    final int stopHeight = box[3] - box[1];
    final int[] stopPart = new int[stopWidth * stopHeight];
    for (int row = 0; row < stopHeight; row++) {
      System.arraycopy(stop, side * (box[1] + row) + box[0], stopPart, stopWidth * row, stopWidth);
    }
    final int dotWidth = factor * DOT[0].length;
    final int dotHeight = factor * DOT.length;
    final int[] dot = Scaling.scaleSmoothly(stopPart, stopWidth, stopHeight, dotWidth, dotHeight);
    for (final int left : DOT_COLUMNS) {
      for (int row = 0; row < dotHeight; row++) {
        for (int column = 0; column < dotWidth; column++) {
          final int pixel = dot[dotWidth * row + column];
          if (Colour.alphaOf(pixel) != 0) {
            out[side * row + factor * left + column] = pixel;
          }
        }
      }
    }
    return out;
  }
}
