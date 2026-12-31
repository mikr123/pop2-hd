package pop2.land3d;

import pop2.gfx.LandLook;

/**
 * The level layers that the land consists of in the layered looks. All of them are equally thick: where a level appears
 * as high as in the original it has three, where it is flatter just one, so that every edge is one click. Below the
 * water, where the shape has no levels, a layer is as thick as its part of the shape. A height in layers is a whole
 * number in the middle of the slope's part that becomes this layer; the edges lie halfway between two of them.
 */
final class Layers {

  private static final int IN_FULL_LEVEL = 3;
  private static final float THICKNESS = LandSurface.LEVEL_HEIGHT / IN_FULL_LEVEL;

  /**
   * A little above the water, or the two would flicker.
   */
  private static final float BEACH_HEIGHT = 0.03f;

  /**
   * Below DEEP_FROM the sea floor is one single layer: small bumps would only make spots.
   */
  private static final float DEEP_FROM = -5.8f * THICKNESS;

  private static final float DEEP_FLOOR = -7 * THICKNESS;

  /**
   * What stands on the land takes this part of a cell to step up from one layer to the next, where the land rises by a
   * level per cell.
   */
  private static final float STEP_SHARE = 0.10f;

  /**
   * The same for the shape of rock.
   */
  private static final float ROCK_STEP_SHARE = 0.16f;

  private final int perLevel;

  Layers(LandLook look) {
    perLevel = (int) Math.round(IN_FULL_LEVEL * look.getLevelShare());
  }

  int getPerLevel() {
    return perLevel;
  }

  boolean isOnePerLevel() {
    return perLevel == 1;
  }

  /**
   * How high a level appears.
   */
  float getLevelHeight() {
    return perLevel * THICKNESS;
  }

  float toLayers(float shape) {
    return shape < 0 ? shape / THICKNESS : perLevel * shape / LandSurface.LEVEL_HEIGHT;
  }

  /**
   * How far a height of the shape is above the nearest edge, in layers (-0.5 to 0.5).
   */
  float getHeightAboveEdge(float shape) {
    final float layers = toLayers(shape);
    return layers - (float) Math.floor(layers) - 0.5f;
  }

  static float getTop(int layer) {
    return layer == 0 ? BEACH_HEIGHT : layer * THICKNESS;
  }

  /**
   * The shape that is cut into layers, from the height the land would have without them. rock: how much of the place is
   * rock (0 to 1), which breaks into coarser steps.
   */
  static float toShape(float height, float rock) {
    if (height < DEEP_FROM) {
      return DEEP_FLOOR;
    }
    return rock == 0
        ? height
        : Blend.mix(height, step(height / LandSurface.LEVEL_HEIGHT, ROCK_STEP_SHARE) * LandSurface.LEVEL_HEIGHT, rock);
  }

  /**
   * How high something stands on a place of this shape.
   */
  float toGround(float shape) {
    final float layers = toLayers(shape);
    final int below = (int) Math.floor(layers);
    return Blend.mix(getTop(below), getTop(below + 1), step(layers, perLevel * STEP_SHARE) - below);
  }

  private static float step(float value, float share) {
    final float below = (float) Math.floor(value);
    return below + Blend.smoothStep(0.5f - share / 2, 0.5f + share / 2, value - below);
  }
}
