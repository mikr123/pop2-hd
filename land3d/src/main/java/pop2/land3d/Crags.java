package pop2.land3d;

import com.jme3.math.FastMath;

/**
 * The shape of volcanic rock: what it adds to the even slopes the game gives a volcano. Ridges and gullies run down
 * from the crater, the square mountain gets nearer to a cone, and the top opens into a bowl.
 */
final class Crags {

  /**
   * How far from a crater its mountain may reach, in cells.
   */
  static final int MOUNTAIN_RADIUS = 16;

  /**
   * How much of the way from a square mountain to a round one the edges go. (Farther, and people and the pointer would
   * be seen beside their place.)
   */
  private static final float ROUNDING = 0.20f;

  /**
   * How high the ridges of a mountain are. (Higher, and nobody would see any more how high the land really is.)
   */
  private static final float RIDGES = 0.6f;

  private static final float RIM_RADIUS = 2.05f;
  private static final float LAKE_RADIUS = 1.55f;

  /**
   * How far the glowing veins in the rock reach from a crater.
   */
  static final int VEIN_RADIUS = 7;

  /**
   * How far from the crater an erupting mountain is shown higher than it is.
   */
  static final float PEAK_RADIUS = 7.5f;

  /**
   * Odd numbers with irregular bits, which mix those of a place.
   */
  private static final int COLUMN_FACTOR = 0x27D4EB2D;

  private static final int ROW_FACTOR = 0x165667B1;
  private static final int FIRST_FACTOR = 0x2C1B3C6D;
  private static final int SECOND_FACTOR = 0x297A2D39;

  /**
   * As many bits as a float holds without rounding.
   */
  private static final int VALUE_BITS = 0xFFFFFF;

  private Crags() {
  }

  /**
   * How much higher rock is at a place far from any crater.
   */
  static float getRise(float x, float z) {
    return 0.20f * (getRidge(1.1f * x, 1.1f * z) - 0.6f) + 0.10f * (getRidge(2.7f * x + 9, 2.7f * z) - 0.6f);
  }

  /**
   * The same on the mountain of a crater, given the way from its middle.
   */
  static float getRiseAround(float fromX, float fromZ, float x, float z) {
    final float away = Math.max(0.001f, FastMath.sqrt(fromX * fromX + fromZ * fromZ));
    final float bend = 0.7f * (getNoise(0.45f * x + 31, 0.45f * z) - 0.5f);
    final float directionX = (fromX - bend * fromZ) / away;
    final float directionZ = (fromZ + bend * fromX) / away;
    final float broad = getRidge(2.3f * directionX + 20, 2.3f * directionZ + 20);
    final float narrow = getRidge(5.5f * directionX + 50, 5.5f * directionZ + 50);
    final float square = Math.max(Math.abs(fromX), Math.abs(fromZ));
    final float slopes = Blend.smoothStep(1.2f, 2.6f, away);
    return slopes
            * RIDGES
            * (1.15f * (broad - 0.76f) + 0.75f * Blend.smoothStep(2, 5, away) * (narrow - 0.6f) + getRise(x, z))
        - ROUNDING * LandSurface.LEVEL_HEIGHT * (away - square);
  }

  /**
   * What an open crater adds to that: a jagged rim around its lake, lower on the side of the eye.
   */
  static float getRim(float fromX, float fromZ) {
    final float away = Math.max(0.001f, FastMath.sqrt(fromX * fromX + fromZ * fromZ));
    final float rim = Math.max(0, 1 - FastMath.sqr((away - RIM_RADIUS) / 0.60f));
    final float jagged = 0.20f + 0.75f * getNoise(4 * fromX / away + 80, 4 * fromZ / away + 80);
    final float towardsEye = Math.max(0, (fromX + fromZ) / (FastMath.sqrt(2) * away));
    return jagged * rim * (1 - 0.65f * towardsEye);
  }

  /**
   * How much of the extra height of an erupting mountain (Crater.PEAK) a place gets, 0 to 1.
   */
  static float getPeak(float fromX, float fromZ) {
    final float away = FastMath.sqrt(fromX * fromX + fromZ * fromZ);
    final float down = FastMath.clamp((away - RIM_RADIUS) / (PEAK_RADIUS - RIM_RADIUS), 0, 1);
    // (steeper towards the top)
    return (float) Math.pow(1 - down, 1.7);
  }

  /**
   * How much of a place belongs to the level lake in a crater, 0 to 1.
   */
  static float getLake(float fromX, float fromZ, float x, float z) {
    final float away = FastMath.sqrt(fromX * fromX + fromZ * fromZ) + 0.35f * (getNoise(3 * x, 3 * z) - 0.5f);
    return 1 - Blend.smoothStep(LAKE_RADIUS - 0.10f, LAKE_RADIUS + 0.30f, away);
  }

  /**
   * How much the gaps in the rock around a crater glow at a place, 0 to 1.
   */
  static float getVein(float fromX, float fromZ, float x, float z) {
    final float away = Math.max(0.001f, FastMath.sqrt(fromX * fromX + fromZ * fromZ));
    final float reach = Blend.smoothStep(1.4f, 2, away) * (1 - Blend.smoothStep(3, VEIN_RADIUS, away));
    if (reach == 0) {
      return 0;
    }
    final float bend = 0.5f * (getNoise(1.3f * x + 11, 1.3f * z) - 0.5f);
    final float directionX = (fromX - bend * fromZ) / away;
    final float directionZ = (fromZ + bend * fromX) / away;
    final float line = getRidge(3.4f * directionX + 90, 3.4f * directionZ + 90);
    return reach * Blend.smoothStep(0.55f, 0.85f, line);
  }

  /**
   * How hot the lake in a crater is so far from its middle, 1 to 0.
   */
  static float getLakeHeat(float fromX, float fromZ, float x, float z) {
    final float away = FastMath.sqrt(fromX * fromX + fromZ * fromZ);
    final float radius = LAKE_RADIUS + 0.20f - 0.35f * (getNoise(3 * x, 3 * z) - 0.5f);
    return FastMath.clamp(2.6f * (1 - away / radius), 0, 0.78f);
  }

  /**
   * Smooth random values, 0 to 1.
   */
  static float getNoise(float x, float z) {
    final int column = (int) Math.floor(x);
    final int row = (int) Math.floor(z);
    final float partX = Blend.smooth(x - column);
    final float partZ = Blend.smooth(z - row);
    final float back = Blend.mix(getValue(column, row), getValue(column + 1, row), partX);
    final float front = Blend.mix(getValue(column, row + 1), getValue(column + 1, row + 1), partX);
    return Blend.mix(back, front, partZ);
  }

  /**
   * Sharp crests of 1 with hollows down to 0 between them.
   */
  private static float getRidge(float x, float z) {
    return 1 - Math.abs(2 * getNoise(x, z) - 1);
  }

  private static float getValue(int column, int row) {
    int mixed = column * COLUMN_FACTOR ^ row * ROW_FACTOR;
    mixed = (mixed ^ mixed >>> 15) * FIRST_FACTOR;
    mixed = (mixed ^ mixed >>> 12) * SECOND_FACTOR;
    return ((mixed ^ mixed >>> 15) & VALUE_BITS) / (float) VALUE_BITS;
  }
}
