package pop2.land3d;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import java.util.List;
import java.util.stream.IntStream;
import pop2.gfx.LandScene;
import pop2.logic.Position;

/**
 * The middle of a volcano, whether there is still lava in it, how high that stands, and how much higher than in the
 * game the top is shown.
 *
 * @param guessed whether its lava was never seen, only its mountain
 */
record Crater(Vector2f middle, boolean open, boolean guessed, float lakeHeight, float peak) {

  private static final int VENTS = 6;
  private static final float FIRST_VENT = 3.2f;
  private static final float LAST_VENT = 6.4f;

  /**
   * How far below the top of its mountain the lava stands, in levels.
   */
  private static final float LAKE_DEPTH = 1.9f;

  /**
   * So many levels higher than in the game the crater of an erupting mountain is shown: more than twice as high. It
   * takes its true height again when a deity digs there.
   */
  private static final float PEAK = 7;

  static Crater atLava(Vector2f middle) {
    return new Crater(middle, true, false, 0, 0);
  }

  static Crater onMountain(Vector2f middle) {
    return new Crater(middle, false, true, 0, 0);
  }

  Crater withOpen(boolean isOpen) {
    return new Crater(middle, isOpen, guessed, lakeHeight, peak);
  }

  /**
   * Where smoke rises from its slopes. (On the map or not.)
   */
  List<Vector2f> getVents() {
    return IntStream.range(0, VENTS)
        .mapToObj(
            vent -> {
              final float angle = 2.4f * vent + middle.x + 0.7f * middle.y;
              final float away = FIRST_VENT + (LAST_VENT - FIRST_VENT) * vent / (VENTS - 1);
              return new Vector2f(middle.x + away * FastMath.cos(angle), middle.y + away * FastMath.sin(angle));
            })
        .toList();
  }

  /**
   * The same with its lake as high as the mountain has it now.
   */
  Crater filled(int[] heights) {
    final float higher = open ? PEAK * LandSurface.LEVEL_HEIGHT : 0;
    return new Crater(middle, open, guessed, getLakeHeight(heights) + higher, higher);
  }

  private float getLakeHeight(int[] heights) {
    int top = 0;
    for (int y = Math.max(0, (int) middle.y - 1); y <= Math.min(Position.MAP_CELLS, (int) middle.y + 2); y++) {
      for (int x = Math.max(0, (int) middle.x - 1); x <= Math.min(Position.MAP_CELLS, (int) middle.x + 2); x++) {
        top = Math.max(top, heights[y * LandScene.MAP_POINTS + x]);
      }
    }
    return Math.max(0.1f, (top - LAKE_DEPTH) * LandSurface.LEVEL_HEIGHT);
  }

  boolean isOnMountain(Vector2f place) {
    return getDistance(place.x, place.y) < Crags.MOUNTAIN_RADIUS;
  }

  /**
   * How far a place is from its middle. (Mountains are square.)
   */
  float getDistance(float x, float z) {
    return Math.max(Math.abs(middle.x - x), Math.abs(middle.y - z));
  }
}
