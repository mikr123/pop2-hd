package pop2.land3d;

import java.util.SplittableRandom;
import pop2.logic.Position;

/**
 * What makes the even land of the game look grown: every place takes its height from a spot a little beside it, so
 * coasts and slopes run crooked, and small bumps lie on top. Always the same for a place, whatever happens to the land.
 */
final class Roughness {

  /**
   * How far beside a place its height may come from: well below half a cell, so that a corner point stays the nearest
   * one to its hill.
   */
  private static final float MOST_SHIFT = 0.3f;

  private static final float MOST_BUMP = 0.035f;

  private static final int POINTS_PER_CELL = 8;
  private static final int SIDE = Position.MAP_CELLS * POINTS_PER_CELL + 1;

  /**
   * The waves of the noise: their length in points, and how much less each finer one counts.
   */
  private static final int[] WAVE_LENGTHS = {12, 6, 3};

  private static final float FINER_SHARE = 0.5f;

  private final float[] shiftX = createNoise(1, MOST_SHIFT);
  private final float[] shiftZ = createNoise(2, MOST_SHIFT);
  private final float[] bumps = createNoise(3, MOST_BUMP);

  float getShiftX(float x, float z) {
    return lookUp(shiftX, x, z);
  }

  float getShiftZ(float x, float z) {
    return lookUp(shiftZ, x, z);
  }

  float getBump(float x, float z) {
    return lookUp(bumps, x, z);
  }

  private static float lookUp(float[] values, float x, float z) {
    final float pointX = x * POINTS_PER_CELL;
    final float pointZ = z * POINTS_PER_CELL;
    final int column = Math.min((int) pointX, SIDE - 2);
    final int row = Math.min((int) pointZ, SIDE - 2);
    final int index = row * SIDE + column;
    final float partX = pointX - column;
    final float back = Blend.mix(values[index], values[index + 1], partX);
    final float front = Blend.mix(values[index + SIDE], values[index + SIDE + 1], partX);
    return Blend.mix(back, front, pointZ - row);
  }

  /**
   * Smooth random values between -most and most.
   */
  private static float[] createNoise(long seed, float most) {
    final float[] values = new float[SIDE * SIDE];
    final SplittableRandom random = new SplittableRandom(seed);
    float share = most * (1 - FINER_SHARE);
    for (final int length : WAVE_LENGTHS) {
      final int knots = SIDE / length + 2;
      final float[] heights = new float[knots * knots];
      for (int knot = 0; knot < heights.length; knot++) {
        heights[knot] = 2 * (float) random.nextDouble() - 1;
      }
      for (int row = 0; row < SIDE; row++) {
        for (int column = 0; column < SIDE; column++) {
          final int knot = row / length * knots + column / length;
          final float partX = Blend.smooth((float) (column % length) / length);
          final float back = Blend.mix(heights[knot], heights[knot + 1], partX);
          final float front = Blend.mix(heights[knot + knots], heights[knot + knots + 1], partX);
          values[row * SIDE + column] += share * Blend.mix(back, front, Blend.smooth((float) (row % length) / length));
        }
      }
      share *= FINER_SHARE;
    }
    return values;
  }
}
