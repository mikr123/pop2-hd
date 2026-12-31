package pop2.land3d;

import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector4f;
import com.jme3.scene.Mesh;

/**
 * What the four world types of the original look like, in the order of their numbers. The names are the original's. The
 * basic colours come from its pictures (LandColours); this is what the pictures only hint at.
 */
enum WorldLook {

  /**
   * Green meadows that climb the hills, bright water.
   */
  FERTILE(
      new Ground(
          new ColorRGBA(0.98f, 1.56f, 7.21f, 1),
          new ColorRGBA(0.79f, 1.25f, 5.77f, 1),
          srgb(0.80f, 0.66f, 0.47f),
          0.55f,
          0,
          1,
          0.8f),
      new Flecks(srgb(0.25f, 0.31f, 0.03f), 0.12f, 0.60f),
      new Growth(new ColorRGBA(1.10f, 1.04f, 0.95f, 1), new ColorRGBA(0.90f, 0.98f, 1.02f, 1), 1, 0.9f, 0.8f),
      new Damage(srgb(0.31f, 0.34f, 0.13f), srgb(0.24f, 0.31f, 0.10f), srgb(0.07f, 0.08f, 0.02f)),
      new Paving(srgb(0.56f, 0.47f, 0.32f), srgb(0.60f, 0.56f, 0.46f), srgb(0.64f, 0.60f, 0.50f)),
      new Light(new ColorRGBA(2.55f, 1.95f, 1.30f, 1), new ColorRGBA(0.34f, 0.42f, 0.56f, 1), 0.20f),
      new Sea(new ColorRGBA(0.015f, 0.21f, 0.17f, 1), new ColorRGBA(0, 0.016f, 0.014f, 1), 3.4f, 1),
      new Gale(
          srgb(0.93f, 0.95f, 0.90f),
          0.60f,
          srgb(0.78f, 0.74f, 0.55f),
          0.20f,
          srgb(0.52f, 0.60f, 0.12f),
          srgb(0.72f, 0.42f, 0.10f),
          0.075f,
          false),
      new Mire(srgb(0.13f, 0.15f, 0.07f), srgb(0.36f, 0.43f, 0.12f), srgb(0.31f, 0.24f, 0.13f), false),
      new Stone(srgb(0.62f, 0.59f, 0.52f), srgb(0.46f, 0.45f, 0.41f), srgb(0.42f, 0.46f, 0.15f), 0.70f, 0.30f, 0),
      new Spring(srgb(0.16f, 0.56f, 0.55f), false)),

  /**
   * Frozen flat land with a little snow on it, snow on the hills, rock and earth only where it is steep; a pale sun.
   */
  WINTER(
      new Ground(
          new ColorRGBA(0.86f, 0.83f, 0.80f, 1),
          new ColorRGBA(1.30f, 1.42f, 1.65f, 1),
          srgb(0.68f, 0.60f, 0.50f),
          0.66f,
          0.15f,
          0.35f,
          1),
      new Flecks(srgb(0.76f, 0.81f, 0.83f), 0.70f, 0.62f),
      new Growth(new ColorRGBA(1.10f, 1.00f, 0.86f, 1), new ColorRGBA(0.92f, 1, 1.08f, 1), 0.35f, 0, 0),
      new Damage(srgb(0.52f, 0.51f, 0.47f), srgb(0.60f, 0.61f, 0.59f), srgb(0.17f, 0.16f, 0.16f)),
      new Paving(srgb(0.38f, 0.31f, 0.25f), srgb(0.45f, 0.43f, 0.41f), srgb(0.74f, 0.71f, 0.66f)),
      new Light(new ColorRGBA(1.85f, 1.70f, 1.52f, 1), new ColorRGBA(0.40f, 0.52f, 0.74f, 1), 0.30f),
      new Sea(new ColorRGBA(0.03f, 0.12f, 0.17f, 1), new ColorRGBA(0, 0.016f, 0.014f, 1), 4.5f, 0.8f),
      new Gale(
          srgb(0.95f, 0.97f, 1),
          0.66f,
          srgb(0.93f, 0.96f, 1),
          0.60f,
          srgb(0.96f, 0.98f, 1),
          srgb(0.88f, 0.93f, 1),
          0.040f,
          true),
      new Mire(srgb(0.10f, 0.15f, 0.16f), srgb(0.66f, 0.76f, 0.80f), srgb(0.33f, 0.29f, 0.25f), true),
      new Stone(srgb(0.52f, 0.53f, 0.56f), srgb(0.37f, 0.38f, 0.42f), srgb(0.50f, 0.50f, 0.40f), 0.25f, 0.25f, 0),
      new Spring(srgb(0.30f, 0.55f, 0.66f), true)),

  /**
   * Orange desert with dunes on flat land and hills alike, hardly a cloud.
   */
  BARREN(
      new Ground(
          new ColorRGBA(0.82f, 0.80f, 2.20f, 1),
          new ColorRGBA(0.82f, 0.80f, 2.20f, 1),
          srgb(0.86f, 0.62f, 0.40f),
          0.74f,
          0.5f,
          0.6f,
          0.35f),
      new Flecks(srgb(0.58f, 0.34f, 0.08f), 0.55f, 0.60f),
      new Growth(new ColorRGBA(1.10f, 1.06f, 1, 1), new ColorRGBA(0.88f, 0.84f, 0.80f, 1), 0, 0, 0),
      new Damage(srgb(0.68f, 0.43f, 0.19f), srgb(0.62f, 0.45f, 0.24f), srgb(0.27f, 0.13f, 0.06f)),
      new Paving(srgb(0.76f, 0.60f, 0.42f), srgb(0.76f, 0.67f, 0.54f), srgb(0.80f, 0.72f, 0.60f)),
      new Light(new ColorRGBA(2.80f, 2.05f, 1.30f, 1), new ColorRGBA(0.38f, 0.40f, 0.46f, 1), 0.12f),
      new Sea(new ColorRGBA(0.015f, 0.21f, 0.17f, 1), new ColorRGBA(0, 0.016f, 0.014f, 1), 3.4f, 1),
      new Gale(
          srgb(0.98f, 0.86f, 0.66f),
          0.62f,
          srgb(0.97f, 0.80f, 0.55f),
          0.62f,
          srgb(0.95f, 0.74f, 0.45f),
          srgb(0.80f, 0.55f, 0.28f),
          0.028f,
          true),
      new Mire(srgb(0.11f, 0.08f, 0.05f), srgb(0.52f, 0.46f, 0.18f), srgb(0.40f, 0.25f, 0.13f), false),
      new Stone(srgb(0.86f, 0.64f, 0.44f), srgb(0.68f, 0.44f, 0.28f), srgb(0.60f, 0.45f, 0.25f), 0, 0.85f, 0),
      new Spring(srgb(0.14f, 0.55f, 0.50f), false)),

  /**
   * Swamp: moss with dark streaks, cloudy water without surf, dull light.
   */
  SLUDGE(
      new Ground(
          new ColorRGBA(0.95f, 0.88f, 1.20f, 1),
          new ColorRGBA(0.62f, 0.66f, 1.20f, 1),
          srgb(0.50f, 0.42f, 0.28f),
          0.72f,
          0,
          1.3f,
          0.2f),
      new Flecks(srgb(0.04f, 0.20f, 0.06f), 0.75f, 0.70f),
      new Growth(new ColorRGBA(1.25f, 1.05f, 0.80f, 1), new ColorRGBA(0.72f, 0.95f, 0.85f, 1), 0.7f, 0.12f, 0),
      new Damage(srgb(0.40f, 0.33f, 0.16f), srgb(0.32f, 0.31f, 0.14f), srgb(0.07f, 0.06f, 0.03f)),
      new Paving(srgb(0.44f, 0.36f, 0.23f), srgb(0.50f, 0.48f, 0.38f), srgb(0.56f, 0.54f, 0.44f)),
      new Light(new ColorRGBA(1.80f, 1.68f, 1.15f, 1), new ColorRGBA(0.38f, 0.45f, 0.42f, 1), 0.55f),
      new Sea(new ColorRGBA(0.075f, 0.055f, 0.022f, 1), new ColorRGBA(0.040f, 0.022f, 0.010f, 1), 9, 0.3f),
      new Gale(
          srgb(0.86f, 0.88f, 0.74f),
          0.55f,
          srgb(0.66f, 0.64f, 0.44f),
          0.24f,
          srgb(0.42f, 0.44f, 0.12f),
          srgb(0.46f, 0.28f, 0.10f),
          0.075f,
          false),
      new Mire(srgb(0.10f, 0.10f, 0.05f), srgb(0.44f, 0.50f, 0.16f), srgb(0.24f, 0.19f, 0.11f), false),
      new Stone(srgb(0.62f, 0.60f, 0.49f), srgb(0.46f, 0.46f, 0.38f), srgb(0.42f, 0.48f, 0.17f), 0.72f, 0.25f, 0.45f),
      new Spring(srgb(0.24f, 0.47f, 0.40f), false));

  /**
   * The farmland of the two deities where it has colours of its own: both darker than free land, the second one the
   * darkest.
   */
  private static final ColorRGBA FIELD_1 = srgb(0.34f, 0.45f, 0.26f);

  private static final ColorRGBA FIELD_2 = srgb(0.20f, 0.32f, 0.24f);

  private final Ground ground;
  private final Flecks flecks;
  private final Growth growth;
  private final Damage damage;
  private final Paving paving;
  private final Light light;
  private final Sea sea;
  private final Gale gale;
  private final Mire mire;
  private final Stone stone;
  private final Spring spring;

  WorldLook(
      Ground ground,
      Flecks flecks,
      Growth growth,
      Damage damage,
      Paving paving,
      Light light,
      Sea sea,
      Gale gale,
      Mire mire,
      Stone stone,
      Spring spring) {
    this.ground = ground;
    this.flecks = flecks;
    this.growth = growth;
    this.damage = damage;
    this.paving = paving;
    this.light = light;
    this.sea = sea;
    this.gale = gale;
    this.mire = mire;
    this.stone = stone;
    this.spring = spring;
  }

  static WorldLook of(int worldType) {
    return values()[worldType];
  }

  /**
   * Whether farmland has the colour of its deity. What grows on it is the same as on free land.
   */
  boolean isWithOwnFields() {
    return this == FERTILE;
  }

  ColorRGBA getSand() {
    return ground.sand();
  }

  ColorRGBA getEarth() {
    return paving.earth();
  }

  /**
   * The stones around a baptismal font.
   */
  Mesh createFontRing() {
    return FontModels.createRing(paving.road(), stone.moss());
  }

  void applyToLand(Material material, LandColours colours) {
    material.setColor("Cover", colours.getGrass().mult(ground.flatTint()));
    material.setColor("SlopeCover", colours.getGrass().mult(ground.slopeTint()));
    material.setColor("Coast", colours.getCoast());
    material.setColor("Hill", colours.getHill());
    material.setColor("Sand", ground.sand());
    material.setVector4(
        "CoverForm", new Vector4f(ground.onSlopes(), ground.dunes(), ground.roughness(), flecks.rareness()));
    material.setFloat("Rock", ground.rock());
    final ColorRGBA fleckColour = flecks.colour().clone();
    fleckColour.a = flecks.strength();
    material.setColor("Flecks", fleckColour);
    material.setColor("Sunny", growth.sunny());
    material.setColor("Lush", growth.lush());
    material.setVector2("Meadow", new Vector2f(growth.blades(), growth.blossoms()));
    material.setFloat("Evenness", growth.evenness());
    material.setColor("Field1", isWithOwnFields() ? FIELD_1 : ColorRGBA.BlackNoAlpha);
    material.setColor("Field2", isWithOwnFields() ? FIELD_2 : ColorRGBA.BlackNoAlpha);
    material.setColor("DamagedSoil", damage.soil());
    material.setColor("DamagedSoil2", damage.otherSoil());
    material.setColor("DamageCracks", damage.cracks());
    material.setColor("PathEarth", paving.earth());
    material.setColor("PathPaving", paving.slabs());
    material.setColor("RoadPaving", paving.road());
    material.setColor("Drift", withAlpha(gale.drift(), gale.drifting()));
    material.setColor("FontWater", withAlpha(spring.water(), spring.icy() ? 1 : 0));
    material.setColor("MarshWater", mire.water());
    material.setColor("MarshScum", withAlpha(mire.scum(), mire.frozen() ? 1 : 0));
    material.setColor("MarshMud", mire.mud());
    applyLight(material);
  }

  void applyToSea(Material material, LandColours colours) {
    material.setColor("Water", colours.getSea());
    material.setColor("Shallow", sea.shallow());
    material.setColor("Deep", sea.deep());
    material.setFloat("Murk", sea.murk());
    material.setFloat("Foam", sea.foam());
    applyLight(material);
  }

  /**
   * The colour of foam in full light: muddy where the water is.
   */
  ColorRGBA getSpume() {
    return new ColorRGBA(0.62f, 0.60f, 0.46f, 1)
        .interpolateLocal(new ColorRGBA(0.84f, 0.89f, 0.88f, 1), Blend.smoothStep(0.25f, 0.8f, sea.foam()));
  }

  /**
   * The earth in the walls of a crack.
   */
  void applyToFaults(Material material) {
    material.setColor("Soil", paving.earth());
    applyLight(material);
  }

  void applyToBasalt(Material material) {
    applyLight(material);
    material.setFloat("Foam", sea.foam());
    material.setColor("Spume", getSpume());
  }

  void applyToRocks(Material material) {
    applyToModels(material);
    material.setColor("Stone", stone.colour());
    material.setColor("OtherStone", stone.otherColour());
    material.setColor("Moss", withAlpha(stone.moss(), stone.mossiness()));
    material.setVector2("StoneForm", new Vector2f(stone.layers(), stone.dampness()));
    material.setColor("Soil", paving.earth());
  }

  /**
   * What a whirlwind tears up: earth, and as much of the loose stuff on it as the wind carries along the ground.
   */
  void applyToWhirlwinds(Material material) {
    material.setColor("Dust", paving.earth().clone().interpolateLocal(gale.drift(), gale.drifting()));
    applyLight(material);
  }

  /**
   * What the wind carries.
   */
  void applyToWind(Material material) {
    material.setColor("Veil", withAlpha(gale.veil(), gale.density()));
    material.setColor("Leaf", gale.leaf());
    material.setColor("OtherLeaf", gale.otherLeaf());
    material.setVector2("LeafForm", new Vector2f(gale.leafSize(), gale.round() ? 1 : 0));
    applyLight(material);
  }

  void applyToModels(Material material) {
    material.setFloat("Snow", this == WINTER ? 1 : 0);
    applyLight(material);
  }

  /**
   * For a material that only needs to know the light.
   */
  void applyLight(Material material) {
    material.setColor("SunLight", light.sun());
    material.setColor("SkyLight", light.sky());
    material.setFloat("Clouds", light.clouds());
  }

  private static ColorRGBA withAlpha(ColorRGBA colour, float alpha) {
    return new ColorRGBA(colour.r, colour.g, colour.b, alpha);
  }

  private static ColorRGBA srgb(float red, float green, float blue) {
    return new ColorRGBA().setAsSrgb(red, green, blue, 1);
  }

  /**
   * The land. Its cover is what grows or lies on it above the beach: grass, snow, desert sand or moss.
   *
   * @param flatTint factors for the original's colour of flat land: the cover there
   * @param slopeTint the same for the cover of the slopes
   * @param sand the beach and the earth that runs when the land moves
   * @param onSlopes how much of the hills' slopes is covered (0 to 1)
   * @param dunes how strong the ripples of the wind on the cover are
   * @param roughness how crumbly the cover is
   * @param rock how much rock breaks through the slopes
   */
  private record Ground(
      ColorRGBA flatTint,
      ColorRGBA slopeTint,
      ColorRGBA sand,
      float onSlopes,
      float dunes,
      float roughness,
      float rock) {}

  /**
   * What is strewn over flat land that nobody has built on. Farmland has none: so the two can be told apart.
   *
   * @param strength how clearly the flecks stand out (0 to 1)
   * @param rareness how few they are (0 to 1)
   */
  private record Flecks(ColorRGBA colour, float strength, float rareness) {
  }

  /**
   * How the cover changes from place to place.
   *
   * @param sunny factors for the colour of dry corners
   * @param lush the same for damp ones
   * @param blades how clearly single blades of grass can be told apart (0 to 1)
   * @param blossoms how many small flowers there are (0 to 1)
   * @param evenness how calm the cover looks (0 to 1)
   */
  private record Growth(ColorRGBA sunny, ColorRGBA lush, float blades, float blossoms, float evenness) {
  }

  /**
   * Flat land that nobody can build on, such as the place of a burnt settlement: it has burst into slabs.
   *
   * @param otherSoil what the colour of some slabs tends to
   */
  private record Damage(ColorRGBA soil, ColorRGBA otherSoil, ColorRGBA cracks) {
  }

  /**
   * The paths of the settlements.
   *
   * @param earth trodden ground, also in the joints between the slabs
   * @param slabs what leads to temples and castles
   * @param road the slabs of the roads that deities build
   */
  private record Paving(ColorRGBA earth, ColorRGBA slabs, ColorRGBA road) {
  }

  /**
   * The light.
   *
   * @param clouds how dark the shadows of the clouds are (0 to 1)
   */
  private record Light(ColorRGBA sun, ColorRGBA sky, float clouds) {
  }

  /**
   * The sea.
   *
   * @param shallow what shallow water adds to the original's colour of the sea
   * @param deep the same for deep water; the pools on land have this colour
   * @param murk how fast the ground vanishes with the depth
   * @param foam how strong foam and surf are
   */
  private record Sea(ColorRGBA shallow, ColorRGBA deep, float murk, float foam) {
  }

  /**
   * The swamps that deities make.
   *
   * @param scum what floats on the water
   * @param frozen whether that is ice, not weed
   */
  private record Mire(ColorRGBA water, ColorRGBA scum, ColorRGBA mud, boolean frozen) {
  }

  /**
   * The baptismal fonts.
   *
   * @param water its colour where it is deep
   * @param icy whether ice lies at its edge, not water lilies
   */
  private record Spring(ColorRGBA water, boolean icy) {
  }

  /**
   * The rocks.
   *
   * @param otherColour of other places or layers
   * @param moss what grows on them
   * @param mossiness how much of it (0 to 1)
   * @param layers how clearly they consist of layers (0 to 1)
   * @param dampness how wet they are (0 to 1)
   */
  private record Stone(
      ColorRGBA colour, ColorRGBA otherColour, ColorRGBA moss, float mossiness, float layers, float dampness) {}

  /**
   * The wind.
   *
   * @param veil the colour of the gusts
   * @param density how clearly they can be seen (0 to 1)
   * @param drift what blows close over the ground
   * @param drifting how much of it (0 to 1)
   * @param leaf what whirls through the air: leaves, snow, sand
   * @param otherLeaf the others are of this colour
   * @param leafSize half their length (cells)
   * @param round flakes and grains instead of leaves
   */
  private record Gale(
      ColorRGBA veil,
      float density,
      ColorRGBA drift,
      float drifting,
      ColorRGBA leaf,
      ColorRGBA otherLeaf,
      float leafSize,
      boolean round) {}
}
