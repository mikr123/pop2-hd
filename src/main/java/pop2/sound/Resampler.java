package pop2.sound;

/**
 * Band-limited resampling for the high-quality sound: a Kaiser-windowed sinc filter with 32 zero crossings on each side
 * (stop band about -90 dB), read from a table of 512 phases per zero crossing with linear interpolation between them.
 * The pass band ends at 95 % of the lower Nyquist frequency of the two rates, so upsampling leaves no mirror images of
 * the source's spectrum (repeating the source samples would add them as a harsh hiss) and downsampling no aliasing.
 */
public final class Resampler {

  private static final int ZERO_CROSSINGS = 32;
  private static final int PHASES = 512;
  private static final double BETA = 9.0;
  private static final double ROLLOFF = 0.95;

  /**
   * The windowed sinc at index / PHASES zero crossings, from 0 to ZERO_CROSSINGS (one more entry for the
   * interpolation).
   */
  private static final float[] KERNEL = buildKernel();

  private Resampler() {
  }

  private static float[] buildKernel() {
    final float[] table = new float[ZERO_CROSSINGS * PHASES + 2];
    final double norm = besselI0(BETA);
    for (int index = 0; index < table.length; index++) {
      final double crossings = index / (double) PHASES;
      if (crossings > ZERO_CROSSINGS) {
        table[index] = 0f;
        continue;
      }
      final double sinc = crossings == 0 ? 1.0 : Math.sin(Math.PI * crossings) / (Math.PI * crossings);
      final double ratio = crossings / ZERO_CROSSINGS;
      final double window = besselI0(BETA * Math.sqrt(Math.max(0.0, 1.0 - ratio * ratio))) / norm;
      table[index] = (float) (sinc * window);
    }
    return table;
  }

  /**
   * The modified Bessel function of the first kind, order 0 (power series).
   */
  private static double besselI0(double x) {
    double sum = 1.0;
    double term = 1.0;
    final double quarter = x * x / 4.0;
    for (int number = 1; number < 64; number++) {
      term *= quarter / (number * (double) number);
      sum += term;
      if (term < sum * 1e-17) {
        break;
      }
    }
    return sum;
  }

  /**
   * The source (at sourceRate) at targetRate, `count` samples long. periodic: the source repeats (a looping sound: the
   * filter reaches across the seam), else silence lies around it.
   */
  public static float[] resample(float[] source, double sourceRate, double targetRate, int count, boolean periodic) {
    final float[] out = new float[count];
    final int length = source.length;
    if (length == 0) {
      return out;
    }
    final double step = sourceRate / targetRate;
    final double cutoff = Math.min(1.0, targetRate / sourceRate) * ROLLOFF; // (of the source's Nyquist frequency)
    final double reach = ZERO_CROSSINGS / cutoff; // (source samples on each side)
    for (int index = 0; index < count; index++) {
      final double position = index * step;
      final int first = (int) Math.ceil(position - reach);
      final int last = (int) Math.floor(position + reach);
      double sum = 0.0;
      for (int sample = first; sample <= last; sample++) {
        final int at = periodic ? Math.floorMod(sample, length) : sample;
        if (at < 0 || at >= length) {
          continue;
        }
        final double phase = Math.abs(position - sample) * cutoff * PHASES;
        final int tableIndex = (int) phase;
        if (tableIndex >= ZERO_CROSSINGS * PHASES) {
          continue;
        }
        final double fraction = phase - tableIndex;
        final double weight = KERNEL[tableIndex] + (KERNEL[tableIndex + 1] - KERNEL[tableIndex]) * fraction;
        sum += source[at] * weight;
      }
      out[index] = (float) (sum * cutoff);
    }
    return out;
  }
}
