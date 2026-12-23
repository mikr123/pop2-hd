package pop2.soundtool;

import java.util.Arrays;
import pop2.sound.Resampler;

/**
 * What happens to a recording before and after its improvement ({@link Enhancement}): the drift of the game's 4-bit
 * ADPCM is removed; the result gets the original's loudness. Samples are from -1 to 1.
 */
final class SoundProcessing {

  /**
   * The rate of the results.
   */
  static final int RESULT_RATE = 48000;

  /**
   * Everything below this frequency (Hz) is drift, not sound.
   */
  private static final double DRIFT_LIMIT = 25.0;

  /**
   * Samples by which a recording is continued at both ends for the filter.
   */
  private static final int FILTER_MARGIN = 9;

  /**
   * Peaks above this level are bent towards 1.
   */
  private static final float LIMIT_START = 0.8f;

  /**
   * A short fade at both ends, so that nothing clicks where a recording starts or ends with a step.
   */
  private static final double FADE_SECONDS = 0.002;

  private SoundProcessing() {
  }

  /**
   * Removes the drift: the decoded ADPCM wanders far from zero (by up to three quarters of the full scale). That is no
   * sound, but it spoils the levels and the loudness. A Butterworth high-pass of the second order run forwards and
   * backwards (so nothing is shifted in time).
   */
  static float[] removeDrift(float[] samples, double rate) {
    final int length = samples.length;
    if (length <= FILTER_MARGIN + 1) {
      double mean = 0;
      for (final float sample : samples) {
        mean += sample / (double) length;
      }
      final float[] centred = samples.clone();
      for (int index = 0; index < length; index++) {
        centred[index] -= (float) mean;
      }
      return centred;
    }
    double[] extended = new double[length + 2 * FILTER_MARGIN];
    for (int index = 0; index < extended.length; index++) {
      final int position = index - FILTER_MARGIN;
      if (position < 0) {
        extended[index] = 2.0 * samples[0] - samples[-position];
      } else if (position >= length) {
        extended[index] = 2.0 * samples[length - 1] - samples[2 * (length - 1) - position];
      } else {
        extended[index] = samples[position];
      }
    }
    extended = reverse(filterDrift(reverse(filterDrift(extended, rate)), rate));
    final float[] result = new float[length];
    for (int index = 0; index < length; index++) {
      result[index] = (float) extended[index + FILTER_MARGIN];
    }
    return result;
  }

  private static double[] reverse(double[] samples) {
    final double[] reversed = new double[samples.length];
    for (int index = 0; index < samples.length; index++) {
      reversed[index] = samples[samples.length - 1 - index];
    }
    return reversed;
  }

  private static double[] filterDrift(double[] samples, double rate) {
    final double warped = Math.tan(Math.PI * DRIFT_LIMIT / rate);
    final double norm = 1 + Math.sqrt(2) * warped + warped * warped;
    final double gain = 1 / norm;
    final double feedback1 = 2 * (warped * warped - 1) / norm;
    final double feedback2 = (1 - Math.sqrt(2) * warped + warped * warped) / norm;
    // (the filter starts as if the first sample had lasted for ever: its output is 0 then)
    double state1 = -gain * samples[0];
    double state2 = gain * samples[0];
    final double[] result = new double[samples.length];
    for (int index = 0; index < samples.length; index++) {
      final double input = samples[index];
      final double output = gain * input + state1;
      state1 = -2 * gain * input - feedback1 * output + state2;
      state2 = gain * input - feedback2 * output;
      result[index] = output;
    }
    return result;
  }

  /**
   * The result with the loudness of the original, its peaks limited softly, faded in and out for a moment.
   */
  static float[] fitToOriginal(float[] result, float[] original, double originalRate) {
    final int length = (int) Math.rint(original.length / originalRate * RESULT_RATE);
    final float[] fitted = Arrays.copyOf(result, length);
    final double loudness = getLoudness(fitted, 0, length);
    final double factor = loudness > 1e-9 ? getLoudness(original, 0, original.length) / loudness : 1;
    final int fade = Math.min(length / 4, (int) (FADE_SECONDS * RESULT_RATE));
    for (int index = 0; index < length; index++) {
      fitted[index] = limit((float) (fitted[index] * factor));
      final int fromEnd = Math.min(index, length - 1 - index);
      if (fade > 1 && fromEnd < fade) {
        fitted[index] *= fromEnd / (float) (fade - 1);
      }
    }
    return fitted;
  }

  private static float limit(float sample) {
    final float level = Math.abs(sample);
    if (level <= LIMIT_START) {
      return sample;
    }
    final double room = 1 - LIMIT_START;
    return (float) Math.copySign(LIMIT_START + room * Math.tanh((level - LIMIT_START) / room), sample);
  }

  /**
   * The root of the mean square.
   */
  private static double getLoudness(float[] samples, int start, int end) {
    double sum = 0;
    for (int index = start; index < end; index++) {
      sum += samples[index] * (double) samples[index];
    }
    return end > start ? Math.sqrt(sum / (end - start)) : 0;
  }

  /**
   * The same recording played faster or slower (and so higher or lower), as the game does it: with the original
   * recorded at originalRate and played at playedRate.
   */
  static float[] changeSpeed(float[] samples, double originalRate, double playedRate, boolean repeating) {
    final int length = (int) Math.rint(samples.length * originalRate / playedRate);
    return length == samples.length ? samples : Resampler.resample(samples, samples.length, length, length, repeating);
  }
}
