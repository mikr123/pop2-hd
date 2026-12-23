package pop2.fx;

import java.util.stream.IntStream;

/**
 * GPU ACCELERATED: shrinks a hi-res picture to the size it has on the screen before it becomes a texture. The graphics
 * card itself shrinks with one smoothed look-up per point of the screen and skips the points of the texture in between
 * (thin lines break up, outlines change from position to position while the land scrolls); here every new point is the
 * average of the whole area it covers.
 */
final class TextureShrinking {

  /**
   * Alpha, red, green, blue.
   */
  private static final int CHANNELS = 4;

  private static final int ALPHA = 0;
  private static final int RED = 1;
  private static final int GREEN = 2;
  private static final int BLUE = 3;

  private static final int ALPHA_SHIFT = 24;
  private static final int RED_SHIFT = 16;
  private static final int GREEN_SHIFT = 8;

  private static final int MAX_CHANNEL = 255;

  /**
   * Below this alpha (of 255) a point counts as see-through (its colour is not divided out).
   */
  private static final float SEE_THROUGH = 0.5f;

  /**
   * With hard edges: from this alpha a new point is opaque (half of it covered by opaque points).
   */
  private static final float HALF_COVERED = MAX_CHANNEL / 2f;

  private TextureShrinking() {
  }

  /**
   * The points of the picture a new point covers: from the first, each with its share of the new point (the shares add
   * up to 1).
   */
  private record Coverage(int[] firsts, float[][] shares) {

    private int getFirst(int index) {
      return firsts[index];
    }

    private float[] getShares(int index) {
      return shares[index];
    }
  }

  /**
   * The ARGB points of a width x height picture shrunk to newWidth x newHeight (each at most as large): every new point
   * the average of the area it covers, the colours weighted by their alpha (see-through points add no colour).
   *
   * <p>hardEdges (blocks of the land): a new point is opaque when the picture covers at least half of it, else
   * see-through. Blocks side by side meet on a slant; with soft edges the point on the seam would be partly covered by
   * each block, and the background would show through both (a fine stripe, e.g. coast slopes over the sea).
   */
  static int[] shrink(int[] pixels, int width, int height, int newWidth, int newHeight, boolean hardEdges) {
    final Coverage columns = getCoverage(width, newWidth);
    final Coverage rows = getCoverage(height, newHeight);
    // first the width: per row of the picture, the new columns (alpha and the colours times alpha)
    final float[] narrow = new float[height * newWidth * CHANNELS];
    IntStream.range(0, height).parallel().forEach(row -> shrinkRow(pixels, width, row, columns, newWidth, narrow));
    // then the height
    final int[] shrunk = new int[newWidth * newHeight];
    IntStream.range(0, newHeight)
        .parallel()
        .forEach(newRow -> shrinkColumns(narrow, newWidth, newRow, rows, hardEdges, shrunk));
    return shrunk;
  }

  /**
   * For every new point along a side of the given length: the old points it covers and their shares.
   */
  private static Coverage getCoverage(int length, int newLength) {
    final int[] firsts = new int[newLength];
    final float[][] shares = new float[newLength][];
    final double step = length / (double) newLength;
    for (int index = 0; index < newLength; index++) {
      final double start = index * step;
      final double end = Math.min(length, (index + 1) * step);
      final int first = (int) Math.floor(start);
      final int last = Math.min(length - 1, (int) Math.ceil(end) - 1);
      final float[] own = new float[last - first + 1];
      for (int old = first; old <= last; old++) {
        own[old - first] = (float) ((Math.min(end, old + 1) - Math.max(start, old)) / step);
      }
      firsts[index] = first;
      shares[index] = own;
    }
    return new Coverage(firsts, shares);
  }

  private static void shrinkRow(int[] pixels, int width, int row, Coverage columns, int newWidth, float[] narrow) {
    for (int newColumn = 0; newColumn < newWidth; newColumn++) {
      final int first = columns.getFirst(newColumn);
      final float[] shares = columns.getShares(newColumn);
      float alpha = 0;
      float red = 0;
      float green = 0;
      float blue = 0;
      for (int index = 0; index < shares.length; index++) {
        final int pixel = pixels[row * width + first + index];
        final float weight = shares[index] * (pixel >>> ALPHA_SHIFT);
        alpha += weight;
        red += weight * (pixel >> RED_SHIFT & MAX_CHANNEL);
        green += weight * (pixel >> GREEN_SHIFT & MAX_CHANNEL);
        blue += weight * (pixel & MAX_CHANNEL);
      }
      final int at = (row * newWidth + newColumn) * CHANNELS;
      narrow[at + ALPHA] = alpha;
      narrow[at + RED] = red;
      narrow[at + GREEN] = green;
      narrow[at + BLUE] = blue;
    }
  }

  private static void shrinkColumns(
      float[] narrow, int newWidth, int newRow, Coverage rows, boolean hardEdges, int[] shrunk) {
    final int first = rows.getFirst(newRow);
    final float[] shares = rows.getShares(newRow);
    for (int column = 0; column < newWidth; column++) {
      float alpha = 0;
      float red = 0;
      float green = 0;
      float blue = 0;
      for (int index = 0; index < shares.length; index++) {
        final int at = ((first + index) * newWidth + column) * CHANNELS;
        alpha += shares[index] * narrow[at + ALPHA];
        red += shares[index] * narrow[at + RED];
        green += shares[index] * narrow[at + GREEN];
        blue += shares[index] * narrow[at + BLUE];
      }
      final boolean seeThrough = hardEdges ? alpha < HALF_COVERED : alpha < SEE_THROUGH;
      shrunk[newRow * newWidth + column] =
          seeThrough
              ? 0
              : toByte(hardEdges ? MAX_CHANNEL : alpha) << ALPHA_SHIFT
                  | toByte(red / alpha) << RED_SHIFT
                  | toByte(green / alpha) << GREEN_SHIFT
                  | toByte(blue / alpha);
    }
  }

  private static int toByte(float value) {
    return Math.max(0, Math.min(MAX_CHANNEL, Math.round(value)));
  }
}
