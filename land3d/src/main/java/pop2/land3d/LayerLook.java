package pop2.land3d;

import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;

/**
 * The colours of the four world types in the layered looks, in the order of their numbers; what does not differ from
 * the natural look comes from WorldLook. In all of them the first deity's fields lie between free land and those of the
 * second one, which are the darkest.
 */
enum LayerLook {

  FERTILE(
      new Ground(srgb(0.61f, 0.73f, 0.24f), srgb(0.80f, 0.68f, 0.26f), srgb(0.91f, 0.81f, 0.61f)),
      new Slopes(srgb(0.61f, 0.66f, 0.19f), srgb(0.81f, 0.55f, 0.24f)),
      new Slopes(srgb(0.62f, 0.60f, 0.24f), srgb(0.79f, 0.52f, 0.25f)),
      new Fields(srgb(0.42f, 0.58f, 0.21f), srgb(0.24f, 0.43f, 0.25f)),
      new Sea(srgb(0.19f, 0.77f, 0.71f), srgb(0.10f, 0.52f, 0.56f), srgb(0.05f, 0.28f, 0.36f))),

  WINTER(
      new Ground(srgb(0.88f, 0.92f, 0.96f), srgb(0.97f, 0.98f, 1), srgb(0.72f, 0.69f, 0.65f)),
      new Slopes(srgb(0.68f, 0.75f, 0.83f), srgb(0.56f, 0.62f, 0.72f)),
      new Slopes(srgb(0.66f, 0.73f, 0.82f), srgb(0.49f, 0.56f, 0.68f)),
      new Fields(srgb(0.67f, 0.78f, 0.87f), srgb(0.49f, 0.60f, 0.73f)),
      new Sea(srgb(0.40f, 0.72f, 0.85f), srgb(0.15f, 0.45f, 0.65f), srgb(0.06f, 0.24f, 0.42f))),

  BARREN(
      new Ground(srgb(0.93f, 0.74f, 0.45f), srgb(0.90f, 0.58f, 0.33f), srgb(0.96f, 0.86f, 0.66f)),
      new Slopes(srgb(0.87f, 0.60f, 0.34f), srgb(0.73f, 0.36f, 0.22f)),
      new Slopes(srgb(0.83f, 0.60f, 0.36f), srgb(0.72f, 0.38f, 0.24f)),
      new Fields(srgb(0.80f, 0.55f, 0.29f), srgb(0.60f, 0.36f, 0.20f)),
      new Sea(srgb(0.19f, 0.77f, 0.71f), srgb(0.10f, 0.52f, 0.56f), srgb(0.05f, 0.28f, 0.36f))),

  SLUDGE(
      new Ground(srgb(0.60f, 0.66f, 0.34f), srgb(0.66f, 0.60f, 0.36f), srgb(0.62f, 0.56f, 0.40f)),
      new Slopes(srgb(0.50f, 0.53f, 0.28f), srgb(0.48f, 0.38f, 0.26f)),
      new Slopes(srgb(0.52f, 0.49f, 0.29f), srgb(0.49f, 0.39f, 0.27f)),
      new Fields(srgb(0.42f, 0.54f, 0.29f), srgb(0.27f, 0.39f, 0.25f)),
      new Sea(srgb(0.50f, 0.58f, 0.36f), srgb(0.33f, 0.43f, 0.30f), srgb(0.17f, 0.26f, 0.20f)));

  private final Ground ground;
  private final Slopes slopes;

  /**
   * With one layer to a level: darker than level land, as such broad layers would else look as if a house had room
   * there.
   */
  private final Slopes broadSlopes;

  private final Fields fields;
  private final Sea sea;

  LayerLook(Ground ground, Slopes slopes, Slopes broadSlopes, Fields fields, Sea sea) {
    this.ground = ground;
    this.slopes = slopes;
    this.broadSlopes = broadSlopes;
    this.fields = fields;
    this.sea = sea;
  }

  static LayerLook of(int worldType) {
    return values()[worldType];
  }

  void applyToLand(Material material, Layers layers) {
    final Slopes shown = layers.isOnePerLevel() ? broadSlopes : slopes;
    material.setColor("LowLand", ground.low());
    material.setColor("HighLand", ground.high());
    material.setColor("Beach", ground.beach());
    material.setColor("LowSlope", shown.low());
    material.setColor("HighSlope", shown.high());
    material.setColor("Field1", fields.first());
    material.setColor("Field2", fields.second());
  }

  void applyToSea(Material material) {
    material.setColor("ShoreWater", sea.shore());
    material.setColor("MiddleWater", sea.middle());
    material.setColor("DeepWater", sea.deep());
  }

  private static ColorRGBA srgb(float red, float green, float blue) {
    return new ColorRGBA().setAsSrgb(red, green, blue, 1);
  }

  /**
   * Flat land that nobody owns, at the coast and in the mountains.
   */
  private record Ground(ColorRGBA low, ColorRGBA high, ColorRGBA beach) {
  }

  private record Slopes(ColorRGBA low, ColorRGBA high) {
  }

  /**
   * The farmland of the two deities.
   */
  private record Fields(ColorRGBA first, ColorRGBA second) {
  }

  private record Sea(ColorRGBA shore, ColorRGBA middle, ColorRGBA deep) {
  }
}
