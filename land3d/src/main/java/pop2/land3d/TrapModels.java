package pop2.land3d;

import static pop2.land3d.MeshBuilder.at;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import pop2.land3d.MeshBuilder.Surface;

/**
 * What the fungus swallows people with: a toadstool that is a mouth full of teeth, and a pit with teeth around it. Both
 * look towards z.
 */
final class TrapModels {

  /**
   * The joint of the upper jaw (Pose.glsllib knows where it turns).
   */
  private static final int UPPER_JAW = 7;

  private static final float LIP = 0.17f;
  private static final int SIDES = 28;

  private static final int CAP_TOP = 0x63526E;
  private static final int CAP_EDGE = 0x8C6A79;
  private static final int LIPS = 0x8C525A;
  private static final int THROAT = 0x5A1622;
  private static final int DARK = 0x120408;
  private static final int TOOTH = 0xFFF4D6;
  private static final int ROOT = 0x80594F;
  private static final int ROOT_TIP = 0xD2B49C;
  private static final int TONGUE = 0x7A5160;
  private static final int FOLD = 0x14060A;
  private static final int RIM_ROOT = 0x9C6A62;
  private static final int PALE_RIM_ROOT = 0xC4A48E;
  private static final int[] CAP_ROWS = {0x594A67, CAP_TOP, 0x685875, 0x6F607B, 0x786277, CAP_EDGE, LIPS};
  private static final int[] LOWER_LIP_ROWS = {DARK, THROAT, THROAT, LIPS, LIPS, 0x6F5960, 0x664E5A, 0x554148};
  private static final int[] FUNNEL_ROWS = {
    0x0C0406, 0x1A080B, 0x3C161B, 0x64292F, 0x864044, 0x985450, 0x9E6259, 0x84544B, 0x64443B, 0x4A342C
  };

  private final MeshBuilder mesh = new MeshBuilder();
  private final Chance chance = new Chance(940);

  private TrapModels() {
  }

  static Mesh createMaw() {
    final TrapModels maw = new TrapModels();
    maw.mesh.at(UPPER_JAW);
    maw.addRing(
        new float[][] {
          {0, 0.54f}, {0.10f, 0.52f}, {0.20f, 0.45f}, {0.27f, 0.35f}, {0.33f, 0.255f}, {0.40f, 0.20f}, {0.43f, LIP}
        },
        CAP_ROWS,
        Surface.GLOWING_CAP,
        1.08f);
    maw.addRing(
        new float[][] {
          {0.43f, LIP}, {0.38f, LIP - 0.025f}, {0.30f, LIP + 0.01f}, {0.24f, 0.29f}, {0.12f, 0.38f}, {0, 0.40f}
        },
        new int[] {LIPS, LIPS, LIPS, THROAT, THROAT, DARK},
        Surface.FLESH,
        1.08f);
    maw.addTeeth(0.305f, LIP + 0.01f, -1, 1.08f);
    maw.mesh.at(0);
    maw.addRing(
        new float[][] {
          {0.14f, 0.05f},
          {0.22f, 0.09f},
          {0.28f, LIP - 0.02f},
          {0.32f, LIP},
          {0.335f, LIP - 0.03f},
          {0.29f, 0.07f},
          {0.22f, 0.02f},
          {0.24f, -0.10f}
        },
        LOWER_LIP_ROWS,
        Surface.FLESH,
        1.08f);
    maw.addRing(new float[][] {{0, 0.055f}, {0.15f, 0.055f}}, new int[] {DARK, DARK}, Surface.FLESH, 1);
    maw.addTeeth(0.285f, LIP - 0.02f, 1, 1.08f);
    maw.addThroat();
    maw.addRoots(12, 0.24f, 0.74f, 0.034f);
    return maw.mesh.build();
  }

  static Mesh createPit() {
    final TrapModels pit = new TrapModels();
    pit.addFunnel();
    pit.addPitTeeth(11, 0.345f, -0.01f, 0.15f);
    pit.addPitTeeth(7, 0.285f, -0.15f, 0.11f);
    pit.addRim();
    return pit.mesh.build();
  }

  /**
   * A body that is turned around the upright axis, from {away, height} to {away, height}; the outer side is on the left
   * of this way. long: how much longer than wide it is.
   */
  private void addRing(float[][] form, int[] colours, Surface surface, float longer) {
    final int start = mesh.nextPoint();
    for (int row = 0; row < form.length; row++) {
      final float[] before = form[Math.max(0, row - 1)];
      final float[] after = form[Math.min(form.length - 1, row + 1)];
      mesh.with(colours[row], surface);
      for (int side = 0; side <= SIDES; side++) {
        final float angle = FastMath.TWO_PI * side / SIDES;
        final Vector3f way = at(FastMath.cos(angle), 0, FastMath.sin(angle));
        final Vector3f normal = way.mult(before[1] - after[1]).addLocal(0, after[0] - before[0], 0).normalizeLocal();
        mesh.point(
            at(form[row][0] * way.x, form[row][1], longer * form[row][0] * way.z),
            normal,
            angle,
            (float) row / (form.length - 1));
      }
    }
    mesh.connectRows(start, form.length - 1, SIDES);
  }

  /**
   * In the front half of the mouth. up: 1 for the lower jaw, -1 for the upper one.
   */
  private void addTeeth(float away, float height, int up, float longer) {
    mesh.with(TOOTH);
    final int teeth = 13;
    for (int tooth = 0; tooth < teeth; tooth++) {
      final float angle = FastMath.HALF_PI + 2.1f * ((tooth + 0.5f * (up + 1) * 0.5f) / (teeth - 1) * 2 - 1);
      final float length = chance.between(0.065f, 0.095f) * (tooth % 3 == 1 ? 1.35f : 1);
      final Vector3f foot = at(away * FastMath.cos(angle), height, longer * away * FastMath.sin(angle));
      final Vector3f inward = at(-FastMath.cos(angle), 0, -FastMath.sin(angle));
      final Vector3f middle = foot.add(inward.mult(0.10f * length)).addLocal(0, 0.55f * up * length, 0);
      final Vector3f top = foot.add(inward.mult(0.42f * length)).addLocal(0, up * length, 0);
      mesh.bar(foot.add(0, -0.02f * up, 0), middle, 0.021f, 0.015f, 6);
      mesh.bar(middle, top, 0.015f, 0.001f, 6);
    }
  }

  /**
   * The flesh behind the open jaws, and a tongue.
   */
  private void addThroat() {
    final int sides = 14;
    final int rows = 5;
    final int start = mesh.nextPoint();
    for (int row = 0; row <= rows; row++) {
      final float part = (float) row / rows;
      mesh.with(TreeModels.mix(THROAT, DARK, 1 - part), Surface.FLESH);
      for (int side = 0; side <= sides; side++) {
        final float angle = FastMath.PI * (1 + (float) side / sides);
        final Vector3f way = at(FastMath.cos(angle), 0, FastMath.sin(angle));
        final float away = 0.29f - 0.13f * part * part;
        mesh.point(at(away * way.x, LIP - 0.02f + 0.20f * part, away * way.z), way.negate(), angle, part);
      }
    }
    mesh.connectRows(start, rows, sides);
    final Vector3f[] tongue = {at(0, 0.07f, -0.14f), at(0, 0.13f, 0), at(0.02f, 0.15f, 0.13f), at(0.04f, 0.13f, 0.23f)};
    mesh.with(TONGUE, Surface.FLESH).tube(tongue, new float[] {0.07f, 0.065f, 0.05f, 0.018f}, 9);
  }

  /**
   * From the deep up to the lip and over it; its flesh has folds from top to bottom.
   */
  private void addFunnel() {
    final float[][] form = {
      {0, -0.37f},
      {0.12f, -0.35f},
      {0.21f, -0.28f},
      {0.28f, -0.18f},
      {0.325f, -0.08f},
      {0.35f, 0},
      {0.375f, 0.040f},
      {0.41f, 0.050f},
      {0.455f, 0.025f},
      {0.49f, -0.04f}
    };
    final int sides = 96;
    final int folds = 17;
    final int start = mesh.nextPoint();
    for (int row = 0; row < form.length; row++) {
      final float[] before = form[Math.max(0, row - 1)];
      final float[] after = form[Math.min(form.length - 1, row + 1)];
      final float deep = 0.05f * FastMath.sin(FastMath.PI * Math.min(0.75f, row / 7f));
      for (int side = 0; side <= sides; side++) {
        final float angle = FastMath.TWO_PI * side / sides;
        final Vector3f way = at(FastMath.cos(angle), 0, FastMath.sin(angle));
        final Vector3f along = at(-way.z, 0, way.x);
        final float fold = FastMath.cos(folds * angle);
        final float away = form[row][0] * (1 + deep * fold);
        final Vector3f normal =
            way.add(along.mult(deep * folds * FastMath.sin(folds * angle)))
                .multLocal(before[1] - after[1])
                .addLocal(0, after[0] - before[0], 0)
                .normalizeLocal();
        mesh.with(TreeModels.mix(FUNNEL_ROWS[row], FOLD, 4 * deep * (1 + fold)), Surface.FLESH);
        mesh.point(way.mult(away).addLocal(0, form[row][1], 0), normal, angle, (float) row / form.length);
      }
    }
    mesh.connectRows(start, form.length - 1, sides);
  }

  /**
   * Thick roots that creep out of the lip on all sides and fork.
   */
  private void addRim() {
    final int roots = 15;
    final float[][] way = {
      {0.345f, 0.015f},
      {0.385f, 0.052f},
      {0.43f, 0.048f},
      {0.49f, 0.030f},
      {0.56f, 0.022f},
      {0.64f, 0.016f},
      {0.73f, 0.010f},
      {0.83f, 0.004f}
    };
    for (int root = 0; root < roots; root++) {
      final float angle = FastMath.TWO_PI * (root + chance.between(0, 0.6f)) / roots;
      final float bend = chance.between(-0.30f, 0.30f);
      final float thick = chance.between(0.026f, 0.042f);
      mesh.with(TreeModels.mix(RIM_ROOT, PALE_RIM_ROOT, chance.between(0, 0.8f)), Surface.FLESH);
      addForked(way, 0, angle, bend, thick);
      if (root % 3 != 0) {
        addForked(way, 3, angle + 0.14f * bend, bend > 0 ? -0.34f : 0.34f, 0.55f * thick);
      }
    }
  }

  private void addForked(float[][] way, int first, float angle, float bend, float thick) {
    final int pieces = way.length - first;
    final float phase = chance.between(0, FastMath.TWO_PI);
    final Vector3f[] line = new Vector3f[pieces];
    final float[] radii = new float[pieces];
    for (int piece = 0; piece < pieces; piece++) {
      final float part = (float) piece / (pieces - 1);
      final float turned = angle + bend * part * part + 0.08f * part * FastMath.sin(6 * part + phase);
      final float[] here = way[first + piece];
      line[piece] = at(here[0] * FastMath.cos(turned), here[1], here[0] * FastMath.sin(turned));
      radii[piece] = thick * (1 - 0.88f * part);
    }
    mesh.tube(line, radii, 7);
  }

  private void addPitTeeth(int teeth, float away, float height, float longest) {
    mesh.with(TOOTH);
    for (int tooth = 0; tooth < teeth; tooth++) {
      final float angle = FastMath.TWO_PI * (tooth + chance.between(0, 0.45f)) / teeth;
      final Vector3f way = at(FastMath.cos(angle), 0, FastMath.sin(angle));
      final float length = longest * chance.between(0.65f, 1);
      final Vector3f foot = way.mult(away).addLocal(0, height, 0);
      final Vector3f middle = foot.add(way.mult(-0.45f * length)).addLocal(0, 0.42f * length, 0);
      final Vector3f top = foot.add(way.mult(-0.75f * length)).addLocal(0, 0.95f * length, 0);
      mesh.bar(foot, middle, 0.026f, 0.017f, 7);
      mesh.bar(middle, top, 0.017f, 0.001f, 7);
    }
  }

  private void addRoots(int count, float near, float far, float thick) {
    for (int number = 0; number < count; number++) {
      final float angle = FastMath.TWO_PI * (number + chance.between(0, 0.6f)) / count;
      final float length = far * chance.between(0.75f, 1.1f);
      MushroomModels.addRoot(mesh, chance, angle, near, length, thick, ROOT, ROOT_TIP);
      MushroomModels.addRoot(
          mesh,
          chance,
          angle + chance.between(-0.25f, 0.25f),
          0.7f * length,
          1.2f * length,
          0.42f * thick,
          ROOT_TIP,
          ROOT_TIP);
    }
  }
}
