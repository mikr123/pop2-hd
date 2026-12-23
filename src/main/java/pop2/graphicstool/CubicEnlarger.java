package pop2.graphicstool;

/**
 * Enlarges the transparency of a picture smoothly (Upscayl only gets the colours). Works on one channel of 8-bit values
 * with a cubic filter (Keys, a = -0.5), first the rows, then the columns.
 */
final class CubicEnlarger {

  private static final double CUBIC = -0.5;

  /**
   * The filter reaches this many source points to each side.
   */
  private static final int REACH = 2;

  /**
   * The weights are whole numbers with this many bits behind the point.
   */
  private static final int WEIGHT_BITS = 22;

  private CubicEnlarger() {
  }

  static int[] enlarge(int[] values, int width, int height, int factor) {
    final int[] wide = enlargeRows(values, width, height, factor);
    final int[] turned = turn(wide, width * factor, height);
    return turn(enlargeRows(turned, height, width * factor, factor), height * factor, width * factor);
  }

  private static double getWeight(double distance) {
    final double x = Math.abs(distance);
    if (x < 1.0) {
      return ((CUBIC + 2.0) * x - (CUBIC + 3.0)) * x * x + 1;
    }
    return x < 2.0 ? (((x - 5) * x + 8) * x - 4) * CUBIC : 0.0;
  }

  private static int[] enlargeRows(int[] values, int width, int height, int factor) {
    final int outWidth = width * factor;
    final int[] out = new int[outWidth * height];
    for (int x = 0; x < outWidth; x++) {
      final double centre = (x + 0.5) / factor;
      final int first = Math.max(0, (int) (centre - REACH + 0.5));
      final int end = Math.min(width, (int) (centre + REACH + 0.5));
      final int[] weights = getWeights(first, end, centre);
      for (int y = 0; y < height; y++) {
        int sum = 1 << (WEIGHT_BITS - 1);
        for (int index = first; index < end; index++) {
          sum += values[y * width + index] * weights[index - first];
        }
        out[y * outWidth + x] = Math.max(0, Math.min(255, sum >> WEIGHT_BITS));
      }
    }
    return out;
  }

  private static int[] getWeights(int first, int end, double centre) {
    final double[] exact = new double[end - first];
    double sum = 0;
    for (int index = 0; index < exact.length; index++) {
      exact[index] = getWeight(first + index - centre + 0.5);
      sum += exact[index];
    }
    final int[] weights = new int[exact.length];
    for (int index = 0; index < exact.length; index++) {
      final double scaled = exact[index] / sum * (1 << WEIGHT_BITS);
      weights[index] = (int) (scaled < 0 ? scaled - 0.5 : scaled + 0.5);
    }
    return weights;
  }

  /**
   * Rows and columns exchanged.
   */
  private static int[] turn(int[] values, int width, int height) {
    final int[] turned = new int[values.length];
    for (int y = 0; y < height; y++) {
      for (int x = 0; x < width; x++) {
        turned[x * height + y] = values[y * width + x];
      }
    }
    return turned;
  }
}
