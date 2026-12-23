package pop2.soundtool;

/**
 * Changes a sound by way of its spectrum: the sound is cut into overlapping frames, each is transformed, changed and
 * transformed back, and the frames are added up again. Without a change the sound stays as it is.
 */
final class Spectrum {

  /**
   * Each frame begins a quarter of its length after the one before.
   */
  private static final int OVERLAP = 4;

  /**
   * What the squared windows of overlapping frames add up to.
   */
  private static final double WINDOW_SUM = 2;

  /**
   * What is to be done to the frequencies of one short piece of the sound; the caller of Spectrum gives it, for example
   * to lower the noise.
   */
  @FunctionalInterface
  interface FrameChange {

    /**
     * start: the frame's first sample (negative at the beginning of the sound). real, imaginary: the frequencies from 0
     * up to half the frame length, which are to be changed; the values behind them are not used.
     */
    void change(int start, double[] real, double[] imaginary);
  }

  private Spectrum() {
  }

  /**
   * The smallest usable frame length that is not shorter than wanted (a power of two).
   */
  static int getFrameLength(double wanted) {
    int length = 64;
    while (length < wanted) {
      length *= 2;
    }
    return length;
  }

  /**
   * The weight of a frame's sample in the power of the frame (a Hann window).
   */
  static double getPowerWeight(int index, int frameLength) {
    return 0.5 - 0.5 * Math.cos(2 * Math.PI * index / frameLength);
  }

  static float[] process(float[] samples, int frameLength, FrameChange change) {
    final double[] window = new double[frameLength];
    for (int index = 0; index < frameLength; index++) {
      window[index] = Math.sqrt(getPowerWeight(index, frameLength));
    }
    final int half = frameLength / 2;
    final int step = frameLength / OVERLAP;
    final double[] sums = new double[samples.length];
    for (int start = step - frameLength; start < samples.length; start += step) {
      final int first = Math.max(0, -start);
      final int end = Math.min(frameLength, samples.length - start);
      final double[] real = new double[frameLength];
      final double[] imaginary = new double[frameLength];
      for (int index = first; index < end; index++) {
        real[index] = samples[start + index] * window[index];
      }
      transform(real, imaginary, false);
      change.change(start, real, imaginary);
      for (int index = 1; index < half; index++) { // (the spectrum of a real signal is symmetrical)
        real[frameLength - index] = real[index];
        imaginary[frameLength - index] = -imaginary[index];
      }
      imaginary[0] = 0;
      imaginary[half] = 0;
      transform(real, imaginary, true);
      for (int index = first; index < end; index++) {
        sums[start + index] += real[index] * window[index] / WINDOW_SUM;
      }
    }
    final float[] result = new float[samples.length];
    for (int index = 0; index < result.length; index++) {
      result[index] = (float) sums[index];
    }
    return result;
  }

  /**
   * The fast Fourier transform (radix 2, in place) or its inverse.
   */
  private static void transform(double[] real, double[] imaginary, boolean inverse) {
    final int length = real.length;
    sortForTransform(real, imaginary);
    for (int size = 2; size <= length; size *= 2) {
      final double angle = 2 * Math.PI / size * (inverse ? 1 : -1);
      for (int block = 0; block < length; block += size) {
        for (int index = 0; index < size / 2; index++) {
          final double cosine = Math.cos(angle * index);
          final double sine = Math.sin(angle * index);
          final int upper = block + index;
          final int lower = upper + size / 2;
          final double turnedReal = real[lower] * cosine - imaginary[lower] * sine;
          final double turnedImaginary = real[lower] * sine + imaginary[lower] * cosine;
          real[lower] = real[upper] - turnedReal;
          imaginary[lower] = imaginary[upper] - turnedImaginary;
          real[upper] += turnedReal;
          imaginary[upper] += turnedImaginary;
        }
      }
    }
    for (int index = 0; inverse && index < length; index++) {
      real[index] /= length;
      imaginary[index] /= length;
    }
  }

  /**
   * Puts every value at the place whose number has the same bits in reverse order.
   */
  private static void sortForTransform(double[] real, double[] imaginary) {
    final int bits = Integer.numberOfTrailingZeros(real.length);
    for (int index = 0; index < real.length; index++) {
      final int partner = Integer.reverse(index) >>> (Integer.SIZE - bits);
      if (index < partner) {
        final double keptReal = real[index];
        real[index] = real[partner];
        real[partner] = keptReal;
        final double keptImaginary = imaginary[index];
        imaginary[index] = imaginary[partner];
        imaginary[partner] = keptImaginary;
      }
    }
  }
}
