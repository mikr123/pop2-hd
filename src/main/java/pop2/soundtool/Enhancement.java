package pop2.soundtool;

import java.util.Locale;
import java.util.Random;

/**
 * Improves a recording by signal processing alone, in three steps: less of the noise of its 4-bit samples, the missing
 * high frequencies, clearer attacks.
 */
final class Enhancement {

  /**
   * How strongly the sounds are changed (option --style).
   */
  enum Style {

    /**
     * Bright: clearly less noise, many high frequencies.
     */
    BRIGHT(0.35, 6, 0.75, 0.5),

    /**
     * Soft: closer to the original.
     */
    SOFT(0.5, 0, 1, 0.25);

    /**
     * Noise is lowered at most to this part of its strength.
     */
    private final double noiseFloor;

    /**
     * Level of the added frequencies in dB: at the recording's upper limit, and how fast it falls (1: as usual).
     */
    private final double trebleLevel;

    private final double trebleSlope;

    /**
     * How much louder attacks become (0: not at all).
     */
    private final double attackStrength;

    Style(double noiseFloor, double trebleLevel, double trebleSlope, double attackStrength) {
      this.noiseFloor = noiseFloor;
      this.trebleLevel = trebleLevel;
      this.trebleSlope = trebleSlope;
      this.attackStrength = attackStrength;
    }

    /**
     * The style with the name (any case); null when there is none.
     */
    static Style of(String name) {
      for (final Style style : values()) {
        if (style.getName().equalsIgnoreCase(name)) {
          return style;
        }
      }
      return null;
    }

    String getName() {
      return name().toLowerCase(Locale.ROOT);
    }

    private double getNoiseFloor() {
      return noiseFloor;
    }

    private double getTrebleLevel() {
      return trebleLevel;
    }

    private double getTrebleSlope() {
      return trebleSlope;
    }

    private double getAttackStrength() {
      return attackStrength;
    }
  }

  /**
   * Frames for the noise last about so long (seconds).
   */
  private static final double NOISE_FRAME_SECONDS = 0.02;

  /**
   * From one frame to the next the noise reduction may fall to this part of its gain (no sudden holes).
   */
  private static final double GAIN_RELEASE = 0.6;

  private static final int TREBLE_FRAME = 512;

  /**
   * A recording holds sound up to this part of its rate (just below half of it).
   */
  private static final double UPPER_LIMIT = 0.44;

  private static final double HIGHEST_FREQUENCY = 19000;

  /**
   * How the level falls above the recording's limit, in dB per octave and per squared octave.
   */
  private static final double LEVEL_AT_LIMIT = 3;

  private static final double LEVEL_PER_OCTAVE = 5;
  private static final double LEVEL_PER_SQUARE_OCTAVE = 4;

  /**
   * The part of noise in the first copy of the upper octave, and how much more in each further one.
   */
  private static final double FIRST_NOISE_PART = 0.25;

  private static final double MORE_NOISE_PER_COPY = 0.35;

  /**
   * Added to divisors, so that silence does not divide by 0.
   */
  private static final double TINY_POWER = 1e-15;

  private static final double TINY_ENERGY = 1e-20;
  private static final double TINY_LEVEL = 1e-4;

  /**
   * The attacks: how fast the two level meters follow (seconds), the highest ratio of the two, how fast the gain
   * follows per sample.
   */
  private static final double FAST_RISE = 0.001;

  private static final double FAST_FALL = 0.020;
  private static final double SLOW = 0.030;
  private static final double HIGHEST_RATIO = 2;
  private static final double GAIN_SPEED = 0.02;

  private Enhancement() {
  }

  /**
   * Lowers the noise. Its strength is known exactly: every sample was rounded to a multiple of its step size. What a
   * frame holds beyond that is sound and stays (a Wiener filter).
   */
  static float[] reduceNoise(float[] samples, float[] noisePower, double rate, Style style) {
    final int frameLength = Spectrum.getFrameLength(rate * NOISE_FRAME_SECONDS);
    final double[] lastGains = new double[frameLength / 2 + 1];
    return Spectrum.process(
        samples,
        frameLength,
        (start, real, imaginary) -> {
          double noise = 0;
          for (int index = Math.max(0, -start); index < frameLength && start + index < noisePower.length; index++) {
            noise += noisePower[start + index] * Spectrum.getPowerWeight(index, frameLength);
          }
          lowerFrame(real, imaginary, noise, lastGains, style.getNoiseFloor());
        });
  }

  private static void lowerFrame(
      double[] real, double[] imaginary, double noise, double[] lastGains, double noiseFloor) {
    final double[] power = new double[lastGains.length];
    for (int index = 0; index < power.length; index++) {
      power[index] = real[index] * real[index] + imaginary[index] * imaginary[index];
    }
    for (int index = 0; index < power.length; index++) {
      double sum = 0;
      int count = 0;
      for (int near = Math.max(0, index - 1); near <= Math.min(power.length - 1, index + 1); near++) {
        sum += power[near];
        count++;
      }
      final double kept = Math.sqrt(Math.max(0, 1 - noise / (sum / count + TINY_POWER)));
      final double gain = Math.max(Math.max(noiseFloor, kept), GAIN_RELEASE * lastGains[index]);
      lastGains[index] = gain;
      real[index] *= gain;
      imaginary[index] *= gain;
    }
  }

  /**
   * Adds the frequencies the recording cannot hold: its upper octave is copied upwards again and again, each copy
   * softer and more mixed with noise. So the new frequencies come and go with the sound. samples: at 48000 Hz; rate:
   * the recording's own; seed: the noise is the same at every run.
   */
  static float[] addTreble(float[] samples, double rate, Style style, long seed) {
    final double binWidth = SoundProcessing.RESULT_RATE / (double) TREBLE_FRAME;
    final double limit = UPPER_LIMIT * rate;
    final int limitBin = (int) (limit / binWidth);
    // (whole multiples of 4 keep the phases of overlapping frames in step)
    final int width = Math.max(4, (limitBin - Math.max(4, limitBin / 2 / 4 * 4)) / 4 * 4);
    final Random random = new Random(seed);
    return Spectrum.process(
        samples,
        TREBLE_FRAME,
        (start, real, imaginary) -> {
          final double[] sourceReal = java.util.Arrays.copyOfRange(real, limitBin - width, limitBin);
          final double[] sourceImaginary = java.util.Arrays.copyOfRange(imaginary, limitBin - width, limitBin);
          final double octave = getMeanPower(real, imaginary, limitBin - width, limitBin);
          final double top = getMeanPower(real, imaginary, limitBin - width / 2, limitBin);
          final double connection = Math.sqrt(Math.min(top, octave) / (octave + TINY_ENERGY));
          final double noiseLevel = Math.sqrt(octave / 2);
          for (int bin = limitBin; bin < TREBLE_FRAME / 2; bin++) {
            final int source = (bin - limitBin) % width;
            final int copy = (bin - limitBin) / width;
            if (copy > 0 || source >= 2) { // (the first two hold the rest of the recording)
              real[bin] = 0;
              imaginary[bin] = 0;
            }
            if (bin * binWidth <= HIGHEST_FREQUENCY) {
              final double level = connection * getTrebleLevel(bin * binWidth / limit, style);
              final double noisePart = Math.min(1, FIRST_NOISE_PART + MORE_NOISE_PER_COPY * copy);
              final double copiedPart = Math.sqrt(1 - noisePart * noisePart);
              real[bin] += level * (copiedPart * sourceReal[source] + noisePart * noiseLevel * random.nextGaussian());
              imaginary[bin] +=
                  level * (copiedPart * sourceImaginary[source] + noisePart * noiseLevel * random.nextGaussian());
            }
          }
        });
  }

  private static double getMeanPower(double[] real, double[] imaginary, int start, int end) {
    double sum = 0;
    for (int bin = start; bin < end; bin++) {
      sum += real[bin] * real[bin] + imaginary[bin] * imaginary[bin];
    }
    return sum / (end - start);
  }

  /**
   * The factor for a frequency given as a multiple of the recording's limit.
   */
  private static double getTrebleLevel(double ratio, Style style) {
    final double octaves = Math.log(ratio) / Math.log(2);
    final double fall = LEVEL_AT_LIMIT + LEVEL_PER_OCTAVE * octaves + LEVEL_PER_SQUARE_OCTAVE * octaves * octaves;
    return Math.pow(10, (style.getTrebleLevel() - fall * style.getTrebleSlope()) / 20);
  }

  /**
   * Makes attacks clearer: louder where the level rises quickly (a fast level meter ahead of a slow one).
   */
  static float[] sharpenAttacks(float[] samples, Style style) {
    final double rise = getDecay(FAST_RISE);
    final double fall = getDecay(FAST_FALL);
    final double slowly = getDecay(SLOW);
    final float[] result = samples.clone();
    double fast = 0;
    double slow = 0;
    double gain = 1;
    for (int index = 0; index < samples.length; index++) {
      final double level = Math.abs(samples[index]);
      final double follow = level > fast ? rise : fall;
      fast = follow * fast + (1 - follow) * level;
      slow = slowly * slow + (1 - slowly) * level;
      final double ratio = Math.max(1, Math.min(HIGHEST_RATIO, (fast + TINY_LEVEL) / (slow + TINY_LEVEL)));
      gain += GAIN_SPEED * (Math.pow(ratio, style.getAttackStrength()) - gain);
      result[index] *= (float) gain;
    }
    return result;
  }

  /**
   * What a level meter keeps per sample when it follows in the given time.
   */
  private static double getDecay(double seconds) {
    return Math.exp(-1 / (seconds * SoundProcessing.RESULT_RATE));
  }
}
