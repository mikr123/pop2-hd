package pop2.land3d;

import static pop2.land3d.MeshBuilder.at;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import pop2.land3d.MeshBuilder.Surface;

/**
 * Small groups of the flowers that a deity lets grow: each world type of the original has its own. They are larger than
 * real ones, or nobody could tell them apart on the picture.
 */
final class FlowerModels {

  private static final float GROUP = 0.13f;
  private static final int FLOWERS_PER_GROUP = 6;

  private static final int STALK = 0x5F7A2E;
  private static final int TULIP_LEAF = 0x6F8C3C;
  private static final int CACTUS = 0x93AD52;
  private static final int CACTUS_GROOVE = 0x5F7A34;
  private static final int CACTUS_RIBS = 9;

  /**
   * How a blossom is made up.
   *
   * @param radius how far the petals reach
   * @param rise how steeply they stand up: 0 for flat, near 1 for a closed cup
   * @param width how broad a petal is, as a part of its share of the circle
   */
  private record Blossom(int petals, float radius, float rise, float width, int colour, int middle, float stalk) {
  }

  private static final Blossom POPPY = new Blossom(5, 0.050f, 0.38f, 1.25f, 0xE8401C, 0x2A1712, 0.17f);
  private static final Blossom CORNFLOWER = new Blossom(9, 0.043f, 0.30f, 0.80f, 0x3A6CF0, 0x2B2A80, 0.16f);
  private static final Blossom DAISY = new Blossom(11, 0.036f, 0.08f, 0.70f, 0xF4F1E6, 0xEDB72A, 0.12f);
  private static final Blossom TULIP = new Blossom(6, 0.048f, 0.80f, 1.35f, 0xD8202E, 0x6A1018, 0.19f);
  private static final Blossom CACTUS_BLOSSOM = new Blossom(8, 0.034f, 0.45f, 0.85f, 0xE84C8A, 0xF6D45A, 0);

  private final MeshBuilder mesh = new MeshBuilder();
  private final PlantModels plants;
  private final Chance chance;

  private FlowerModels(long seed) {
    chance = new Chance(seed);
    plants = new PlantModels(mesh, seed + 1);
  }

  static Mesh createPoppies(int variant) {
    return createGroup(700 + variant, POPPY);
  }

  static Mesh createCornflowers(int variant) {
    return createGroup(720 + variant, CORNFLOWER);
  }

  static Mesh createDaisies(int variant) {
    return createGroup(740 + variant, DAISY);
  }

  private static Mesh createGroup(long seed, Blossom blossom) {
    final FlowerModels group = new FlowerModels(seed);
    for (int flower = 0; flower < FLOWERS_PER_GROUP; flower++) {
      final Vector3f foot = group.choosePlace(flower, FLOWERS_PER_GROUP);
      group.addFlower(foot, blossom, group.chance.between(0.75f, 1.2f));
    }
    for (int blade = 0; blade < 14; blade++) {
      group.plants.addBlade(GROUP, group.chance.between(0.05f, 0.11f), 0.011f, STALK);
    }
    return group.mesh.build();
  }

  static Mesh createTulips(int variant) {
    final int count = 4;
    final FlowerModels group = new FlowerModels(760 + variant);
    for (int flower = 0; flower < count; flower++) {
      final Vector3f foot = group.choosePlace(flower, count);
      group.addFlower(foot, TULIP, group.chance.between(0.85f, 1.15f));
      final float turned = group.chance.between(0, FastMath.TWO_PI);
      for (int leaf = 0; leaf < 3; leaf++) {
        group.addTulipLeaf(foot, turned + leaf * FastMath.TWO_PI / 3, group.chance.between(0.10f, 0.15f));
      }
    }
    return group.mesh.build();
  }

  static Mesh createCacti(int variant) {
    final int count = 3;
    final FlowerModels group = new FlowerModels(780 + variant);
    for (int cactus = 0; cactus < count; cactus++) {
      final float size = cactus == 0 ? group.chance.between(0.95f, 1.15f) : group.chance.between(0.55f, 0.8f);
      group.addCactus(group.choosePlace(cactus, count), size);
    }
    return group.mesh.build();
  }

  /**
   * Spread evenly over the group, from its middle outwards.
   */
  private Vector3f choosePlace(int number, int count) {
    final float angle = 2.4f * number + chance.between(-0.4f, 0.4f);
    final float away = GROUP * FastMath.sqrt((number + chance.between(0.1f, 0.9f)) / count);
    return at(away * FastMath.cos(angle), 0, away * FastMath.sin(angle));
  }

  private void addFlower(Vector3f foot, Blossom blossom, float size) {
    final float height = blossom.stalk() * size;
    final Vector3f head =
        foot.add(foot.mult(0.25f)).addLocal(chance.between(-0.02f, 0.02f), height, chance.between(-0.02f, 0.02f));
    mesh.with(TreeModels.shade(STALK, chance.between(0.75f, 1.05f)), Surface.PETAL);
    addStalk(foot, head);
    final Vector3f axis =
        at(chance.between(-0.35f, 0.35f), 1, chance.between(-0.35f, 0.35f)).addLocal(foot.mult(2)).normalizeLocal();
    addBlossom(head, axis, blossom, size);
  }

  private void addStalk(Vector3f foot, Vector3f head) {
    for (final Vector3f side : new Vector3f[] {at(0.005f, 0, 0), at(0, 0, 0.005f)}) {
      final int start = mesh.point(foot.subtract(side), Vector3f.UNIT_Y, 0, 0);
      mesh.point(foot.add(side), Vector3f.UNIT_Y, 1, 0);
      mesh.point(head.add(side), Vector3f.UNIT_Y, 1, 1);
      mesh.point(head.subtract(side), Vector3f.UNIT_Y, 0, 1);
      mesh.triangle(start, start + 1, start + 2);
      mesh.triangle(start, start + 2, start + 3);
    }
  }

  private void addBlossom(Vector3f head, Vector3f axis, Blossom blossom, float size) {
    final Vector3f aside = axis.cross(Vector3f.UNIT_X).normalizeLocal();
    final Vector3f across = axis.cross(aside);
    final float radius = blossom.radius() * size;
    final float turned = chance.between(0, FastMath.TWO_PI);
    // (a closed cup is as high as an open blossom is wide)
    final float up = 2 * radius * blossom.rise();
    final float out = radius * (1 - 0.35f * blossom.rise());
    final float half = blossom.width() * FastMath.PI / blossom.petals();
    for (int petal = 0; petal < blossom.petals(); petal++) {
      final float angle = turned + petal * FastMath.TWO_PI / blossom.petals();
      final Vector3f way = around(aside, across, angle);
      final Vector3f light = axis.add(way.mult(0.55f)).normalizeLocal();
      final int colour = TreeModels.shade(blossom.colour(), chance.between(0.80f, 1.12f));
      mesh.with(TreeModels.shade(colour, 0.62f), Surface.PETAL);
      final int start = mesh.point(head, light, 0, 0);
      mesh.with(colour, Surface.PETAL);
      for (final int side : new int[] {-1, 1}) {
        final Vector3f edge = around(aside, across, angle + side * half);
        mesh.point(head.add(edge.mult(0.78f * out)).addLocal(axis.mult(0.62f * up)), light, side, 0.5f);
      }
      mesh.point(head.add(way.mult(out)).addLocal(axis.mult(up)), light, 0, 1);
      mesh.triangle(start, start + 1, start + 3);
      mesh.triangle(start, start + 3, start + 2);
    }
    mesh.with(blossom.middle(), Surface.PETAL);
    final Vector3f middle = head.add(axis.mult(0.30f * radius));
    final int top = mesh.point(middle.add(axis.mult(0.12f * radius)), axis, 0, 0);
    final int sides = 6;
    for (int side = 0; side <= sides; side++) {
      mesh.point(middle.add(around(aside, across, side * FastMath.TWO_PI / sides).mult(0.32f * radius)), axis, 0, 1);
    }
    for (int side = 1; side <= sides; side++) {
      mesh.triangle(top, top + side, top + side + 1);
    }
  }

  private static Vector3f around(Vector3f aside, Vector3f across, float angle) {
    return aside.mult(FastMath.cos(angle)).addLocal(across.mult(FastMath.sin(angle)));
  }

  /**
   * A broad leaf that stands up from the ground and bends outwards.
   */
  private void addTulipLeaf(Vector3f foot, float angle, float length) {
    final Vector3f way = at(FastMath.cos(angle), 0, FastMath.sin(angle));
    final Vector3f side = at(-way.z, 0, way.x).multLocal(0.020f);
    final Vector3f middle = foot.add(way.mult(0.30f * length)).addLocal(0, 0.62f * length, 0);
    final Vector3f tip = foot.add(way.mult(0.80f * length)).addLocal(0, length, 0);
    final Vector3f light = way.mult(0.6f).addLocal(0, 1, 0).normalizeLocal();
    mesh.with(TreeModels.shade(TULIP_LEAF, 0.7f), Surface.PETAL);
    final int start = mesh.point(foot, light, 0, 0);
    mesh.with(TreeModels.shade(TULIP_LEAF, chance.between(0.85f, 1.15f)), Surface.PETAL);
    mesh.point(middle.subtract(side), light, 0, 0.5f);
    mesh.point(middle.add(side), light, 1, 0.5f);
    mesh.point(tip, light, 0.5f, 1);
    mesh.triangle(start, start + 1, start + 2);
    mesh.triangle(start + 1, start + 3, start + 2);
  }

  /**
   * A round one with ribs, and a blossom on top.
   */
  private void addCactus(Vector3f foot, float size) {
    final float radius = 0.062f * size;
    final float height = 0.15f * size;
    final int rows = 7;
    final int sides = 2 * CACTUS_RIBS;
    final int start = mesh.nextPoint();
    for (int row = 0; row <= rows; row++) {
      final float fall = FastMath.PI * (0.06f + 0.80f * row / rows);
      for (int side = 0; side <= sides; side++) {
        final boolean groove = side % 2 == 1;
        final float wide = radius * FastMath.sin(fall) * (groove ? 0.78f : 1.06f);
        final float angle = FastMath.TWO_PI * side / sides;
        final Vector3f way = at(FastMath.cos(angle), 0, FastMath.sin(angle));
        final Vector3f place = foot.add(way.mult(wide)).addLocal(0, height * (0.5f + 0.5f * FastMath.cos(fall)), 0);
        final Vector3f normal = way.mult(FastMath.sin(fall)).addLocal(0, 0.8f * FastMath.cos(fall), 0).normalizeLocal();
        mesh.with(groove ? CACTUS_GROOVE : CACTUS);
        mesh.point(place, normal, 0, 0);
      }
    }
    mesh.connectRows(start, rows, sides);
    addBlossom(foot.add(0, 0.97f * height, 0), Vector3f.UNIT_Y, CACTUS_BLOSSOM, 1.1f * size);
  }
}
