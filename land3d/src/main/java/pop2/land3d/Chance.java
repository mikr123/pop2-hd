package pop2.land3d;

import java.util.SplittableRandom;

/**
 * Random values for models and movements: the same seed always gives the same ones.
 */
final class Chance {

  private final SplittableRandom random;

  Chance(long seed) {
    random = new SplittableRandom(seed);
  }

  /**
   * Different values every time the program runs.
   */
  Chance() {
    random = new SplittableRandom();
  }

  float between(float least, float most) {
    return least + (most - least) * (float) random.nextDouble();
  }

  /**
   * 0 to 1.
   */
  double nextShare() {
    return random.nextDouble();
  }

  /**
   * 0 to count - 1.
   */
  int nextIndex(int count) {
    return random.nextInt(count);
  }
}
