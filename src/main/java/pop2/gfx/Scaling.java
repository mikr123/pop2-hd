package pop2.gfx;

import java.util.function.IntConsumer;
import java.util.stream.IntStream;

/**
 * Scales pictures: smoothly, or point by point. Smoothly means each side by itself: a side that gets shorter takes the
 * mean of the old points a new point covers (a point covered in part counts in part), a side that gets longer mixes the
 * two nearest old points. Pictures are ARGB points row by row; the four channels are treated alike.
 */
public final class Scaling {

  /**
   * The shares of the old points in a new point add up to this.
   */
  private static final int WHOLE = 1 << 16;

  /**
   * The same with the coarser steps of a mix of two points.
   */
  private static final int MIX_WHOLE = 256;

  /**
   * From this many points on the rows are spread over the processor's cores.
   */
  private static final int PARALLEL_POINTS = 60_000;

  private Scaling() {
  }

  /**
   * For every new point along one side: the first old point it is made of and the shares of that and the following old
   * points (they add up to WHOLE).
   */
  private record Side(int[] firsts, int[][] shares) {

    private int getLength() {
      return firsts.length;
    }
  }

  /**
   * The points of a width x height picture scaled smoothly to newWidth x newHeight (always a new array).
   */
  public static int[] scaleSmoothly(int[] source, int width, int height, int newWidth, int newHeight) {
    final int[] wide = newWidth == width ? source : scaleRows(source, width, height, getSide(width, newWidth));
    if (newHeight == height) {
      return wide == source ? source.clone() : wide;
    }
    return scaleColumns(wide, newWidth, getSide(height, newHeight));
  }

  /**
   * The points scaled without mixing colours: every new point is the old point under its centre.
   */
  public static int[] scalePointwise(int[] source, int width, int height, int newWidth, int newHeight) {
    final int[] columns = new int[newWidth];
    for (int x = 0; x < newWidth; x++) {
      columns[x] = getPointUnderCentre(x, width, newWidth);
    }
    final int[] scaled = new int[newWidth * newHeight];
    for (int y = 0; y < newHeight; y++) {
      final int rowStart = getPointUnderCentre(y, height, newHeight) * width;
      for (int x = 0; x < newWidth; x++) {
        scaled[y * newWidth + x] = source[rowStart + columns[x]];
      }
    }
    return scaled;
  }

  private static int getPointUnderCentre(int index, int length, int newLength) {
    return (int) ((2L * index + 1) * length / (2L * newLength));
  }

  private static Side getSide(int length, int newLength) {
    return newLength < length ? getShrinkingSide(length, newLength) : getGrowingSide(length, newLength);
  }

  /**
   * A shorter side: new point i covers the old side from i * length / newLength to (i + 1) * length / newLength.
   */
  private static Side getShrinkingSide(int length, int newLength) {
    final int[] firsts = new int[newLength];
    final int[][] shares = new int[newLength][];
    for (int index = 0; index < newLength; index++) {
      // (measured in parts of 1 / newLength of an old point, so that everything is a whole number)
      final long start = (long) index * length;
      final long end = start + length;
      final int first = (int) (start / newLength);
      final int last = (int) ((end - 1) / newLength);
      final int[] own = new int[last - first + 1];
      int given = 0;
      long covered = 0;
      for (int old = first; old <= last; old++) {
        covered += Math.min(end, (old + 1L) * newLength) - Math.max(start, (long) old * newLength);
        final int givenSoFar = (int) (covered * WHOLE / length);
        own[old - first] = givenSoFar - given;
        given = givenSoFar;
      }
      firsts[index] = first;
      shares[index] = own;
    }
    return new Side(firsts, shares);
  }

  /**
   * A longer side: the centre of the new point lies between the centres of two old points; the nearer one counts more.
   * Outside the outermost centres the outermost point alone counts.
   */
  private static Side getGrowingSide(int length, int newLength) {
    final int[] firsts = new int[newLength];
    final int[][] shares = new int[newLength][];
    for (int index = 0; index < newLength; index++) {
      final double centre = (index + 0.5) * length / newLength - 0.5;
      final double position = Math.max(0, Math.min(length - 1, centre));
      final int first = (int) position;
      final int second = (int) Math.round((position - first) * WHOLE);
      firsts[index] = first;
      shares[index] = second == 0 ? new int[] {WHOLE} : new int[] {WHOLE - second, second};
    }
    return new Side(firsts, shares);
  }

  private static int[] scaleRows(int[] source, int width, int height, Side columns) {
    final int newWidth = columns.getLength();
    final int[] scaled = new int[newWidth * height];
    forEachRow(
        height,
        (long) Math.max(width, newWidth) * height,
        y -> {
          for (int x = 0; x < newWidth; x++) {
            scaled[y * newWidth + x] = getMean(source, y * width + columns.firsts()[x], 1, columns.shares()[x]);
          }
        });
    return scaled;
  }

  private static int[] scaleColumns(int[] source, int width, Side rows) {
    final int newHeight = rows.getLength();
    final int[] scaled = new int[width * newHeight];
    forEachRow(
        newHeight,
        Math.max(source.length, scaled.length),
        y -> {
          for (int x = 0; x < width; x++) {
            scaled[y * width + x] = getMean(source, rows.firsts()[y] * width + x, width, rows.shares()[y]);
          }
        });
    return scaled;
  }

  /**
   * The mean of the points start, start + step, ... with the given shares, rounded per channel.
   */
  private static int getMean(int[] source, int start, int step, int[] shares) {
    if (shares.length == 1) {
      return source[start];
    }
    int alpha = WHOLE / 2;
    int red = WHOLE / 2;
    int green = WHOLE / 2;
    int blue = WHOLE / 2;
    int index = start;
    for (final int share : shares) {
      final int colour = source[index];
      alpha += share * Colour.alphaOf(colour);
      red += share * Colour.redOf(colour);
      green += share * Colour.greenOf(colour);
      blue += share * Colour.blueOf(colour);
      index += step;
    }
    return alpha / WHOLE << 24 | red / WHOLE << 16 | green / WHOLE << 8 | blue / WHOLE;
  }

  /**
   * Runs body for the rows 0 to count - 1, on several cores when there is enough to do (points: the points worked on).
   * Every row writes only its own part of the result, so the order does not matter.
   */
  static void forEachRow(int count, long points, IntConsumer body) {
    final IntStream rows = IntStream.range(0, count);
    (points < PARALLEL_POINTS ? rows : rows.parallel()).forEach(body);
  }

  /**
   * Takes the points of a light that is being enlarged, one after the other: the caller adds each to its picture.
   */
  interface LightSink {

    void addLight(int x, int y, int colour);
  }

  /**
   * An opaque picture of light on black, enlarged a whole number of times and handed over point by point, without ever
   * making the big picture: the light of small point (x, y) is full at big point (x * times, y * times) and fades
   * towards its neighbours. Black points are left out; only big points inside bigWidth x bigHeight are handed over
   * (from several cores, every point once).
   */
  static void enlargeLight(int[] light, int width, int height, int times, int bigWidth, int bigHeight, LightSink sink) {
    final int rows = Math.min(bigHeight, height * times);
    final int columns = Math.min(bigWidth, width * times);
    forEachRow(
        rows,
        (long) rows * columns,
        y -> {
          final int upper = y / times;
          final int lower = Math.min(height - 1, upper + 1);
          final int lowerShare = y % times * MIX_WHOLE / times;
          // the light of this row, still small, with one more point at its end
          final int[] row = new int[width + 1];
          boolean dark = true;
          for (int x = 0; x < width; x++) {
            row[x] = mix(light[upper * width + x], light[lower * width + x], lowerShare);
            dark &= Colour.isBlackRgb(row[x]);
          }
          if (dark) {
            return;
          }
          row[width] = row[width - 1];
          for (int small = 0; small * times < columns; small++) {
            final int left = row[small];
            final int right = row[small + 1];
            if (Colour.isBlackRgb(left) && Colour.isBlackRgb(right)) {
              continue;
            }
            for (int step = 0; step < times && small * times + step < columns; step++) {
              sink.addLight(small * times + step, y, mix(left, right, step * MIX_WHOLE / times));
            }
          }
        });
  }

  /**
   * Two opaque colours mixed; secondShare: how much of the second, of MIX_WHOLE.
   */
  private static int mix(int first, int second, int secondShare) {
    if (first == second || secondShare == 0) {
      return first;
    }
    final int firstShare = MIX_WHOLE - secondShare;
    final int red = (Colour.redOf(first) * firstShare + Colour.redOf(second) * secondShare) / MIX_WHOLE;
    final int green = (Colour.greenOf(first) * firstShare + Colour.greenOf(second) * secondShare) / MIX_WHOLE;
    final int blue = (Colour.blueOf(first) * firstShare + Colour.blueOf(second) * secondShare) / MIX_WHOLE;
    return Colour.of(red, green, blue);
  }
}
