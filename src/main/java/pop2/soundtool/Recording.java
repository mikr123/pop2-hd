package pop2.soundtool;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import pop2.sound.SoundBank;

/**
 * One recording of the sound driver and the sound numbers that play it, each at its own rate. The first number is the
 * one with the highest rate; the recording is improved at that rate.
 */
record Recording(List<Integer> numbers, List<SoundBank.Entry> sounds) {

  private static final float FULL_SCALE = 32768f;

  /**
   * The driver's samples use half of the 16-bit range.
   */
  private static final int LEVEL = 2;

  /**
   * The mean square of an error spread evenly over a step is the step's square divided by 12.
   */
  private static final int ROUNDING_ERROR_DIVISOR = 12;

  /**
   * The recordings of the driver, ordered by name.
   */
  static List<Recording> findAll(SoundBank bank) {
    final Map<Integer, List<Integer>> numbersByPlace = new TreeMap<>();
    for (int number = 0; number < bank.getSounds().size(); number++) {
      final SoundBank.Entry sound = bank.getSounds().get(number);
      if (sound.samples().length > 0) {
        numbersByPlace.computeIfAbsent(sound.vocOffset(), unusedKey -> new ArrayList<>()).add(number);
      }
    }
    final List<Recording> recordings = new ArrayList<>();
    for (final List<Integer> numbers : numbersByPlace.values()) {
      numbers.sort(Comparator.comparingDouble(number -> -bank.getSounds().get(number).realRate()));
      recordings.add(new Recording(numbers, numbers.stream().map(bank.getSounds()::get).toList()));
    }
    recordings.sort(Comparator.comparing(Recording::getName));
    return recordings;
  }

  /**
   * The recording's name in the output.
   */
  String getName() {
    return String.format("rec_%02d", numbers.getFirst());
  }

  int getRate() {
    return getRate(0);
  }

  /**
   * The rate (Hz) of the number at the given place in the list.
   */
  int getRate(int index) {
    return (int) Math.rint(sounds.get(index).realRate());
  }

  /**
   * The samples from -1 to 1.
   */
  float[] getSamples() {
    final int[] samples = sounds.getFirst().samples();
    final float[] scaled = new float[samples.length];
    for (int index = 0; index < scaled.length; index++) {
      scaled[index] = LEVEL * samples[index] / FULL_SCALE;
    }
    return scaled;
  }

  /**
   * How strong the noise is at each sample (its mean square): the sample was rounded to a multiple of its step size, so
   * the error is spread evenly over one step.
   */
  float[] getNoisePower() {
    final int[] stepSizes = sounds.getFirst().stepSizes();
    final float[] power = new float[stepSizes.length];
    for (int index = 0; index < power.length; index++) {
      final double step = LEVEL * stepSizes[index] / (double) FULL_SCALE;
      power[index] = (float) (step * step / ROUNDING_ERROR_DIVISOR);
    }
    return power;
  }

  double getSeconds() {
    return sounds.getFirst().getSeconds();
  }
}
