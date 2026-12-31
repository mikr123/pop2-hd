package pop2.land3d;

import static pop2.land3d.MeshBuilder.at;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import pop2.land3d.MeshBuilder.Surface;

/**
 * The small things that stand on free land and beside houses.
 */
final class PlantModels {

  private static final int BLADE = 0x889748;
  private static final int DRY_BLADE = 0xB9A65E;
  private static final int REED = 0x7F8C46;
  private static final int BUSH = 0x5C6E38;
  private static final int BUSH_INSIDE = 0x34401F;
  private static final int SHRUB = 0x93A552;
  private static final int SHRUB_INSIDE = 0x6B7D3A;
  private static final int MEADOW_BLADE = 0x93A350;
  private static final int WHITE = 0xF6F2E4;
  private static final int YELLOW = 0xE9C23C;
  private static final int LIMESTONE = 0xD6C9A6;
  private static final int AGAVE = 0x7E9A68;
  private static final int FERN = 0x4F7A30;
  private static final int CLAY = 0xB0633A;
  private static final int DARK_CLAY = 0x5E3320;
  private static final int BARREL = 0x80572F;
  private static final int HOOP = 0x3C332C;
  private static final int REED_HEAD = 0x5A3A22;

  private final MeshBuilder mesh;
  private final TreeModels trees;
  private final Chance chance;

  private PlantModels(long seed) {
    this(new MeshBuilder(), seed);
  }

  /**
   * To add pieces of plants to another model.
   */
  PlantModels(MeshBuilder mesh, long seed) {
    this.mesh = mesh;
    chance = new Chance(seed);
    trees = new TreeModels(mesh, seed + 1);
  }

  static Mesh createBush(int variant) {
    final PlantModels plant = new PlantModels(500 + variant);
    plant.addBush(1, BUSH, BUSH_INSIDE);
    return plant.mesh.build();
  }

  /**
   * A bush of the meadows; some bloom.
   */
  static Mesh createShrub(int variant) {
    final PlantModels plant = new PlantModels(520 + variant);
    plant.addBush(0.95f, SHRUB, SHRUB_INSIDE);
    if (variant == 1) {
      plant.addBlossoms(22, 0.15f, 0.13f, YELLOW);
    }
    return plant.mesh.build();
  }

  static Mesh createDaisies(int variant) {
    final PlantModels plant = new PlantModels(540 + variant);
    for (int blade = 0; blade < 20; blade++) {
      plant.addBlade(0.12f, plant.chance.between(0.04f, 0.09f), 0.010f, MEADOW_BLADE);
    }
    plant.addBlossoms(13, 0.13f, 0.055f, variant == 0 ? WHITE : YELLOW);
    return plant.mesh.build();
  }

  private void addBlossoms(int count, float around, float height, int colour) {
    for (int blossom = 0; blossom < count; blossom++) {
      final float angle = chance.between(0, FastMath.TWO_PI);
      final float away = around * FastMath.sqrt(chance.between(0, 1));
      final float up = height * (1 - 0.45f * FastMath.sqr(away / around)) + chance.between(0, 0.02f);
      final Vector3f middle = at(away * FastMath.cos(angle), up, away * FastMath.sin(angle));
      mesh.with(colour).ball(middle, 0.021f, 0.009f, 0.021f, 6);
      if (colour == WHITE) {
        mesh.with(YELLOW).ball(middle.add(0, 0.007f, 0), 0.008f, 5);
      }
    }
  }

  /**
   * Pale rock with moss on it.
   */
  static Mesh createBoulders(int variant) {
    final PlantModels plant = new PlantModels(700 + variant);
    for (int stone = 0; stone < 5; stone++) {
      final float size = stone == 0 ? plant.chance.between(0.16f, 0.20f) : plant.chance.between(0.04f, 0.09f);
      final float away = stone == 0 ? 0 : plant.chance.between(0.17f, 0.24f);
      final float angle = plant.chance.between(0, FastMath.TWO_PI);
      final Vector3f middle = at(away * FastMath.cos(angle), 0, away * FastMath.sin(angle));
      plant.trees.addRock(middle, size, 0.85f * size, LIMESTONE);
    }
    return plant.mesh.build();
  }

  static Mesh createTuft(int variant, boolean dry) {
    final PlantModels plant = new PlantModels(560 + variant);
    for (int blade = 0; blade < 26; blade++) {
      plant.addBlade(0.11f, plant.chance.between(0.05f, 0.12f), 0.010f, dry ? DRY_BLADE : BLADE);
    }
    return plant.mesh.build();
  }

  static Mesh createReeds(int variant) {
    final PlantModels plant = new PlantModels(580 + variant);
    for (int blade = 0; blade < 24; blade++) {
      plant.addBlade(0.10f, plant.chance.between(0.14f, 0.30f), 0.011f, REED);
    }
    for (int cob = 0; cob < 4; cob++) {
      final float x = plant.chance.between(-0.07f, 0.07f);
      final float z = plant.chance.between(-0.07f, 0.07f);
      final float top = plant.chance.between(0.22f, 0.32f);
      plant.mesh.with(REED).column(x, 0, z, top, 0.005f, 0.004f, 4);
      plant.mesh.with(REED_HEAD).column(x, top, z, 0.05f, 0.012f, 0.010f, 6);
    }
    return plant.mesh.build();
  }

  static Mesh createAgave(int variant) {
    final PlantModels plant = new PlantModels(600 + variant);
    for (int leaf = 0; leaf < 15; leaf++) {
      final float inner = leaf / 15f;
      final int colour = TreeModels.shade(AGAVE, plant.chance.between(0.8f, 1.2f));
      plant.trees.addPalmLeaf(at(0, 0.01f, 0), leaf * 2.4f, 0.45f + 0.95f * inner, 0.35f, 0.19f, colour);
    }
    return plant.mesh.build();
  }

  static Mesh createFern(int variant) {
    final PlantModels plant = new PlantModels(620 + variant);
    for (int leaf = 0; leaf < 13; leaf++) {
      final int colour = TreeModels.shade(FERN, plant.chance.between(0.75f, 1.25f));
      final float rise = 0.7f + 0.5f * leaf / 13;
      plant.trees.addPalmLeaf(at(0, 0.01f, 0), leaf * 2.4f, rise, 1.9f, plant.chance.between(0.16f, 0.24f), colour);
    }
    return plant.mesh.build();
  }

  static Mesh createStones(int variant) {
    final PlantModels plant = new PlantModels(640 + variant);
    for (int stone = 0; stone < 4; stone++) {
      final float size = stone == 0 ? plant.chance.between(0.06f, 0.09f) : plant.chance.between(0.022f, 0.045f);
      final float away = stone == 0 ? 0 : plant.chance.between(0.09f, 0.15f);
      final float angle = plant.chance.between(0, FastMath.TWO_PI);
      plant.trees.addRock(at(away * FastMath.cos(angle), 0, away * FastMath.sin(angle)), size, 0.75f * size);
    }
    return plant.mesh.build();
  }

  /**
   * Three jars, or a barrel and a jar.
   */
  static Mesh createHousehold(int variant) {
    final PlantModels things = new PlantModels(660 + variant);
    if (variant == 0) {
      things.addJar(0, 0, 0.16f);
      things.addJar(0.085f, 0.045f, 0.125f);
      things.addJar(-0.02f, 0.10f, 0.10f);
    } else {
      things.addBarrel(0, 0);
      things.addJar(0.09f, 0.05f, 0.13f);
    }
    return things.mesh.build();
  }

  private void addBush(float size, int colour, int inside) {
    final int crowns = 4;
    trees.addCrown(at(0, 0.075f * size, 0), 0.105f * size, 0.095f * size, 44, colour, inside);
    for (int crown = 0; crown < crowns; crown++) {
      final float angle = crown * FastMath.TWO_PI / crowns + chance.between(-0.5f, 0.5f);
      final float away = size * chance.between(0.08f, 0.13f);
      final Vector3f middle =
          at(away * FastMath.cos(angle), size * chance.between(0.035f, 0.055f), away * FastMath.sin(angle));
      trees.addCrown(middle, size * chance.between(0.06f, 0.09f), 0.06f * size, 24, colour, inside);
    }
  }

  /**
   * A blade of grass that leans outwards. Its light is that of the ground, or the tufts would look like dark spikes.
   */
  void addBlade(float around, float length, float width, int colour) {
    final float angle = chance.between(0, FastMath.TWO_PI);
    final float away = around * FastMath.sqrt(chance.between(0, 1));
    final float x = away * FastMath.cos(angle);
    final float z = away * FastMath.sin(angle);
    final float lean = length * (0.25f + 0.5f * away / around);
    final float turned = chance.between(0, FastMath.PI);
    final Vector3f side = at(width * FastMath.cos(turned), 0, width * FastMath.sin(turned));
    final Vector3f foot = at(x, -0.01f, z);
    final Vector3f tip = at(x + lean * FastMath.cos(angle), length, z + lean * FastMath.sin(angle));
    final Vector3f light = at(0.25f * FastMath.cos(angle), 1, 0.25f * FastMath.sin(angle)).normalizeLocal();
    mesh.with(TreeModels.shade(colour, chance.between(0.75f, 1.2f)));
    final int start = mesh.point(foot.subtract(side), light, 0, 0);
    mesh.point(foot.add(side), light, width, 0);
    mesh.point(tip, light, 0, length);
    mesh.triangle(start, start + 1, start + 2);
  }

  private void addJar(float x, float z, float height) {
    final float[] radii = {0.16f, 0.30f, 0.34f, 0.27f, 0.13f, 0.19f};
    final float[] heights = {0, 0.28f, 0.52f, 0.74f, 0.90f, 1};
    mesh.with(TreeModels.shade(CLAY, chance.between(0.85f, 1.15f)));
    for (int ring = 1; ring < radii.length; ring++) {
      mesh.bar(
          at(x, height * heights[ring - 1], z),
          at(x, height * heights[ring], z),
          height * radii[ring - 1],
          height * radii[ring],
          10);
    }
    mesh.with(DARK_CLAY).ball(at(x, height, z), height * 0.17f, height * 0.02f, height * 0.17f, 8);
  }

  private void addBarrel(float x, float z) {
    mesh.with(BARREL, Surface.WOOD).column(x, 0, z, 0.075f, 0.050f, 0.060f, 12);
    mesh.column(x, 0.075f, z, 0.075f, 0.060f, 0.050f, 12);
    mesh.ball(at(x, 0.148f, z), 0.049f, 0.004f, 0.049f, 12);
    mesh.with(HOOP).column(x, 0.030f, z, 0.012f, 0.057f, 0.059f, 12);
    mesh.column(x, 0.108f, z, 0.012f, 0.059f, 0.057f, 12);
  }
}
