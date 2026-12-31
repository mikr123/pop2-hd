package pop2.land3d;

import static pop2.land3d.MeshBuilder.at;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import pop2.land3d.MeshBuilder.Surface;

/**
 * The deadly fungus: tall toadstools and lanterns, and around them groups of young ones or of shining bubbles. They
 * glow violet and turquoise, as no landscape does: the player must see where not to go.
 */
final class MushroomModels {

  static final int VARIANTS = 4;

  private static final int STALK_FOOT = 0x6A5B62;
  private static final int GILLS = 0x7A9493;
  private static final int ROOT = 0x5E3F4A;
  private static final int ROOT_TIP = 0xA98C86;
  private static final int CYAN = 0x7C9395;
  private static final int LILAC = 0x7F738A;
  private static final int DRIP = 0xABBDAF;
  private static final int LANTERN_FOOT = 0x939C9D;
  private static final int LANTERN_NECK = 0x9FA8A5;

  private static final int ROWS_OF_CAP = 9;

  /**
   * From the middle of a cap to its edge: how far out and how high, as parts of its radius.
   */
  private static final float[][] WIDE = {
    {0, 0.62f}, {0.30f, 0.55f}, {0.58f, 0.36f}, {0.82f, 0.14f}, {1, 0}, {0.97f, -0.05f}
  };

  private static final float[][] HANGING = {
    {0, 0.70f}, {0.22f, 0.62f}, {0.42f, 0.36f}, {0.70f, 0.16f}, {0.94f, -0.06f}, {1, -0.26f}
  };
  private static final float[][] ROUND = {
    {0, 0.80f}, {0.40f, 0.72f}, {0.74f, 0.46f}, {0.95f, 0.14f}, {1, -0.06f}, {0.94f, -0.14f}
  };

  /**
   * How a kind looks: the colours of its cap from the middle to the edge, its stalk, its shape.
   */
  private record Look(int top, int middle, int edge, int stalk, float[][] form, Surface surface) {
  }

  private static final Look VIOLET = new Look(0x715B7D, 0x68637D, 0x849C9B, 0xABA1A3, WIDE, Surface.GLOWING_CAP);
  private static final Look LACE = new Look(0x785874, 0x6F6C7D, 0x9AACA3, 0xB4A48E, HANGING, Surface.LACE_CAP);
  private static final Look TURQUOISE = new Look(0x547276, 0x6A8988, 0xA9BCAF, 0xA8AAA8, WIDE, Surface.GLOWING_CAP);
  private static final Look YOUNG = new Look(0x735471, 0x6E627D, 0x869B9A, 0xAA9EA1, ROUND, Surface.GLOWING_CAP);

  private final MeshBuilder mesh = new MeshBuilder();
  private final Chance chance;

  private MushroomModels(long seed) {
    chance = new Chance(seed);
  }

  static Mesh createTall(int variant) {
    final MushroomModels fungus = new MushroomModels(800 + variant);
    switch (variant) {
      case 0 -> fungus.addFamily(VIOLET, 0.46f, 0.23f);
      case 1 -> {
        fungus.addFamily(LACE, 0.42f, 0.24f);
        fungus.addDrips(0.42f, 0.24f);
      }
      case 2 -> fungus.addLanterns();
      default -> fungus.addFamily(TURQUOISE, 0.40f, 0.20f);
    }
    fungus.addRoots(6, 0.05f, 0.24f, 0.016f);
    return fungus.mesh.build();
  }

  /**
   * Some small ones, or bubbles.
   */
  static Mesh createGroup(int variant) {
    final MushroomModels fungus = new MushroomModels(820 + variant);
    switch (variant) {
      case 0 -> fungus.addYoung(YOUNG);
      case 1 -> fungus.addBubbles(CYAN);
      case 2 -> fungus.addYoung(VIOLET);
      default -> fungus.addBubbles(LILAC);
    }
    return fungus.mesh.build();
  }

  private void addFamily(Look look, float height, float radius) {
    addMushroom(look, at(0, 0, 0), height, radius, 20);
    for (int number = 0; number < 2; number++) {
      final float angle = 0.6f + number * 2.3f + chance.between(-0.3f, 0.3f);
      final float size = chance.between(0.36f, 0.52f);
      addMushroom(
          look.surface() == Surface.LACE_CAP ? YOUNG : look,
          at(0.13f * FastMath.cos(angle), 0, 0.13f * FastMath.sin(angle)),
          size * height,
          0.9f * size * radius,
          11);
    }
  }

  private void addYoung(Look look) {
    final float turned = chance.between(0, FastMath.TWO_PI);
    addMushroom(look, at(0, 0, 0), 0.19f, 0.092f, 12);
    final int small = 3;
    for (int number = 0; number < small; number++) {
      final float angle = turned + number * FastMath.TWO_PI / small + chance.between(-0.4f, 0.4f);
      final float away = chance.between(0.085f, 0.125f);
      final float size = chance.between(0.40f, 0.70f);
      addMushroom(look, at(away * FastMath.cos(angle), 0, away * FastMath.sin(angle)), 0.17f * size, 0.076f * size, 9);
    }
  }

  /**
   * height: of the edge of the cap.
   */
  private void addMushroom(Look look, Vector3f foot, float height, float radius, int sides) {
    final Vector3f axis =
        at(chance.between(-0.14f, 0.14f), 1, chance.between(-0.14f, 0.14f)).addLocal(foot).normalizeLocal();
    final Vector3f top = foot.add(axis.mult(height));
    final float thick = 0.17f * radius;
    mesh.with(STALK_FOOT)
        .bar(foot.add(0, -0.03f, 0), foot.add(axis.mult(0.16f * height)), 2.3f * thick, 1.35f * thick, 9);
    mesh.with(look.stalk())
        .bar(foot.add(axis.mult(0.16f * height)), top.add(axis.mult(0.3f * radius)), 1.35f * thick, 0.9f * thick, 9);
    // (the skirt that is left of its skin)
    mesh.bar(foot.add(axis.mult(0.60f * height)), foot.add(axis.mult(0.72f * height)), 2.0f * thick, 0.9f * thick, 9);
    if (look.surface() != Surface.LACE_CAP) {
      mesh.with(GILLS, Surface.BUBBLE).bar(top, top.add(axis.mult(0.18f * radius)), 0.93f * radius, thick, sides);
    }
    addCap(look, top, axis, radius, sides);
  }

  private void addCap(Look look, Vector3f top, Vector3f axis, float radius, int sides) {
    final Vector3f aside = axis.cross(Vector3f.UNIT_X).normalizeLocal();
    final Vector3f across = aside.cross(axis);
    final int start = mesh.nextPoint();
    for (int row = 0; row <= ROWS_OF_CAP; row++) {
      final float part = (float) row / ROWS_OF_CAP;
      final float[] here = getForm(look.form(), part);
      final float[] before = getForm(look.form(), Math.max(0, part - 0.05f));
      final float[] after = getForm(look.form(), Math.min(1, part + 0.05f));
      mesh.with(
          part < 0.5f
              ? TreeModels.mix(look.top(), look.middle(), 2 * part)
              : TreeModels.mix(look.middle(), look.edge(), FastMath.sqr(2 * part - 1)),
          look.surface());
      for (int side = 0; side <= sides; side++) {
        final float angle = FastMath.TWO_PI * side / sides;
        final Vector3f way = aside.mult(FastMath.cos(angle)).addLocal(across.mult(FastMath.sin(angle)));
        final float wave = part * part * FastMath.sin(4 * angle + 9 * top.x + 7 * top.y);
        final Vector3f place =
            top.add(way.mult(radius * here[0] * (1 + 0.05f * wave)))
                .addLocal(axis.mult(radius * (here[1] + 0.06f * wave)));
        final Vector3f normal =
            way.mult(before[1] - after[1]).addLocal(axis.mult(after[0] - before[0])).normalizeLocal();
        mesh.point(place, normal, angle, part);
      }
    }
    mesh.connectRows(start, ROWS_OF_CAP, sides);
  }

  private static float[] getForm(float[][] form, float part) {
    final float at = part * (form.length - 1);
    final int index = Math.min(form.length - 2, (int) at);
    return new float[] {
      FastMath.interpolateLinear(at - index, form[index][0], form[index + 1][0]),
      FastMath.interpolateLinear(at - index, form[index][1], form[index + 1][1])
    };
  }

  /**
   * Slime that hangs from the edge of the cap.
   */
  private void addDrips(float height, float radius) {
    mesh.with(DRIP, Surface.BUBBLE);
    for (int drip = 0; drip < 9; drip++) {
      final float angle = FastMath.TWO_PI * (drip + chance.between(0, 0.6f)) / 9;
      final float away = radius * chance.between(0.90f, 0.98f);
      final Vector3f from = at(away * FastMath.cos(angle), height - 0.18f * radius, away * FastMath.sin(angle));
      mesh.bar(from, from.add(0, -chance.between(0.06f, 0.15f), 0), 0.006f, 0.0025f, 5);
    }
  }

  /**
   * Shining balls on thin stalks.
   */
  private void addLanterns() {
    final float[][] lanterns = {
      {0, 0, 0.37f, 0.095f},
      {0.13f, 0.05f, 0.21f, 0.052f},
      {-0.09f, 0.11f, 0.15f, 0.042f},
      {-0.05f, -0.13f, 0.24f, 0.046f}
    };
    for (final float[] lantern : lanterns) {
      final Vector3f foot = at(lantern[0], -0.02f, lantern[1]);
      final Vector3f top = at(1.25f * lantern[0] + 0.02f, lantern[2], 1.25f * lantern[1]);
      final float radius = lantern[3];
      mesh.with(LANTERN_FOOT).bar(foot, foot.add(top).multLocal(0.5f), 0.42f * radius, 0.22f * radius, 8);
      mesh.with(LANTERN_NECK).bar(foot.add(top).multLocal(0.5f), top, 0.22f * radius, 0.50f * radius, 8);
      mesh.with(CYAN, Surface.BUBBLE).ball(top.add(0, 0.75f * radius, 0), radius, 1.08f * radius, radius, 14);
    }
  }

  private void addBubbles(int colour) {
    addRoots(9, 0.06f, 0.20f, 0.011f);
    mesh.with(colour, Surface.BUBBLE).ball(at(0, 0.060f, 0), 0.080f, 12);
    final int around = 6;
    for (int number = 0; number < around; number++) {
      final float angle = FastMath.TWO_PI * (number + chance.between(0, 0.5f)) / around;
      final float radius = chance.between(0.030f, 0.058f);
      final float away = 0.055f + radius;
      mesh.ball(at(away * FastMath.cos(angle), 0.65f * radius, away * FastMath.sin(angle)), radius, 10);
    }
  }

  /**
   * They creep over the ground, from near to far from the middle.
   */
  private void addRoots(int count, float near, float far, float thick) {
    for (int number = 0; number < count; number++) {
      final float angle = FastMath.TWO_PI * (number + chance.between(0, 0.6f)) / count;
      addRoot(mesh, chance, angle, near, far * chance.between(0.7f, 1.1f), thick, ROOT, ROOT_TIP);
    }
  }

  static void addRoot(
      MeshBuilder mesh, Chance chance, float angle, float near, float far, float thick, int colour, int tip) {
    final int pieces = 9;
    final float bend = 0.55f * (float) (chance.nextShare() - 0.5);
    final float phase = FastMath.TWO_PI * (float) chance.nextShare();
    final Vector3f[] line = new Vector3f[pieces + 1];
    final float[] radii = new float[pieces + 1];
    for (int piece = 0; piece <= pieces; piece++) {
      final float part = (float) piece / pieces;
      final float turned = angle + bend * part + 0.16f * part * FastMath.sin(7 * part + phase);
      final float away = FastMath.interpolateLinear(part, near, far);
      final float height = 0.6f * thick * (1 - part) + 0.9f * thick * FastMath.sin(9 * part + phase) * (1 - part);
      line[piece] = at(away * FastMath.cos(turned), height, away * FastMath.sin(turned));
      radii[piece] = thick * (1 - 0.85f * part);
    }
    mesh.with(TreeModels.mix(colour, tip, 0.5f), Surface.FLESH).tube(line, radii, 6);
  }
}
