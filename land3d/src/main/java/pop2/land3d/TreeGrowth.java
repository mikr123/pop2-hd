package pop2.land3d;

import static pop2.land3d.MeshBuilder.at;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import pop2.land3d.MeshBuilder.Surface;

/**
 * Builds the model of one tree of a TreeSpecies. Heights are chosen so that a person beside it stays in sight.
 */
final class TreeGrowth {

  private static final int OLIVE_BARK = 0xB8987A;
  private static final int BROWN_BARK = 0x94704F;
  private static final int PALM_BARK = 0xB48E62;
  private static final int MARSH_BARK = 0xB09C74;
  private static final int DEAD_BARK = 0xA48C74;
  private static final int HOLLOW = 0x120E0A;
  private static final int SOIL = 0x5A4029;
  private static final int DATES = 0xE8903A;
  private static final int DEAD_PALM_LEAF = 0xA88A58;
  private static final int PALM_LEAF = 0x566440;
  private static final int YOUNG_PALM_LEAF = 0x7E8C56;
  private static final int HANGING_MOSS = 0x7E8A4A;

  /**
   * Leaves in the light and those inside the crown.
   */
  private enum Leaf {

    OLIVE(0xC2CA9E, 0x5E6A4A),
    CYPRESS(0x8FAE6C, 0x40593A),
    FIG(0xA4BE58, 0x4C6630),
    FIR(0x86A684, 0x4E6A56),
    ACACIA(0xBDB87C, 0x918A56),
    WILLOW(0xC9C268, 0x77743A);

    private final int light;
    private final int inside;

    Leaf(int light, int inside) {
      this.light = light;
      this.inside = inside;
    }

    private int getLight() {
      return light;
    }

    private int getInside() {
      return inside;
    }
  }

  private final MeshBuilder mesh = new MeshBuilder();
  private final Chance chance;

  /**
   * Of its own, so that the wood of a burnt tree is that of the living one.
   */
  private final Chance leafChance;

  private final boolean leafless;

  TreeGrowth(long seed, boolean leafless) {
    chance = new Chance(seed);
    leafChance = new Chance(seed + 1);
    this.leafless = leafless;
  }

  Mesh grow(TreeSpecies species, int variant) {
    switch (species) {
      case OLIVE -> addOlive();
      case CYPRESS -> addCypress();
      case FIG -> addFig();
      case FIR -> addFir(1.02f + 0.08f * variant, 0);
      case DATE_PALM -> {
        addPalm(0, 0, 0.90f + 0.05f * variant);
        if (variant == 1) {
          addPalm(-0.17f, 0.15f, 0.55f);
        }
      }
      case ACACIA -> addAcacia();
      case WILLOW -> addWillow();
      case HOLLOW_STUMP -> addHollowStump();
      case BARE_TREE -> addBareTree();
      case THORN_BUSH -> addThornBush();
    }
    return mesh.build();
  }

  Mesh growUprooted(TreeSpecies species) {
    final Vector3f low = at(0, -0.20f, 0);
    final Vector3f high = at(0.02f, 0.10f, 0);
    addWood(BROWN_BARK, 8, low, 0.045f, at(0.02f, -0.05f, 0), 0.036f, high, 0.030f);
    for (int root = 0; root < 9; root++) {
      final float angle = root * FastMath.TWO_PI / 9 + chance.between(-0.3f, 0.3f);
      final float length = chance.between(0.10f, 0.20f);
      addWood(
          BROWN_BARK,
          5,
          low,
          0.022f,
          low.add(turn(angle, 0.5f * length, -0.04f)),
          0.014f,
          low.add(turn(angle, length, chance.between(-0.17f, -0.03f))),
          0.003f);
    }
    mesh.with(SOIL, Surface.ROCK).ball(low.add(0, -0.02f, 0), 0.075f, 0.055f, 0.075f, 7);
    switch (species) {
      case FIR -> addFir(0.62f, -0.16f);
      case DATE_PALM -> addPalmCrown(high, 0.30f, 14);
      case WILLOW -> addSmallCrown(Leaf.WILLOW);
      default -> addSmallCrown(Leaf.OLIVE);
    }
    return mesh.build();
  }

  private void addSmallCrown(Leaf leaf) {
    addClump(leaf, at(0.03f, 0.24f, 0), 0.15f, 0.12f, 50, 0.055f);
    addClump(leaf, at(-0.10f, 0.15f, 0.05f), 0.10f, 0.08f, 28, 0.050f);
    addClump(leaf, at(0.14f, 0.17f, -0.04f), 0.10f, 0.08f, 28, 0.050f);
  }

  // -- grassland -----------------------------------------------------------------------------------------------------

  /**
   * A short trunk of strands that wind around each other, each of them ending in a bough.
   */
  private void addOlive() {
    final int strands = 4;
    final float start = chance.between(0, FastMath.TWO_PI);
    final float twist = chance.between(1.5f, 2.2f);
    addRoots(OLIVE_BARK, 8, 0.21f, 0.055f, 0.06f);
    for (int strand = 0; strand < strands; strand++) {
      final float angle = start + strand * FastMath.TWO_PI / strands;
      final Vector3f fork = turn(angle + twist, 0.070f, 0.30f + chance.between(-0.04f, 0.04f));
      addWood(
          OLIVE_BARK,
          8,
          turn(angle, 0.080f, -0.05f),
          0.078f,
          turn(angle + 0.35f * twist, 0.044f, 0.09f),
          0.058f,
          turn(angle + 0.7f * twist, 0.038f, 0.19f),
          0.050f,
          fork,
          0.042f);
      final float way = angle + twist + chance.between(-0.25f, 0.25f);
      final Vector3f end = turn(way, chance.between(0.27f, 0.33f), chance.between(0.58f, 0.68f));
      final Vector3f bend = turn(way, 0.17f, 0.42f);
      addWood(OLIVE_BARK, 6, fork, 0.042f, bend, 0.030f, end, 0.012f);
      addClump(Leaf.OLIVE, end, 0.175f, 0.120f, 105, 0.043f);
      addClump(Leaf.OLIVE, turn(way + 0.3f, 0.17f, chance.between(0.67f, 0.73f)), 0.150f, 0.105f, 75, 0.043f);
      final Vector3f twig = turn(way + 0.78f, chance.between(0.31f, 0.37f), chance.between(0.50f, 0.60f));
      addWood(OLIVE_BARK, 5, bend, 0.022f, turn(way + 0.4f, 0.25f, 0.50f), 0.015f, twig, 0.006f);
      addClump(Leaf.OLIVE, twig, 0.150f, 0.100f, 80, 0.043f);
    }
    addClump(
        Leaf.OLIVE, at(chance.between(-0.05f, 0.05f), 0.78f, chance.between(-0.05f, 0.05f)), 0.18f, 0.105f, 90, 0.043f);
  }

  private void addCypress() {
    final float height = chance.between(1.16f, 1.34f);
    addWood(BROWN_BARK, 7, at(0, -0.05f, 0), 0.040f, at(0, 0.5f, 0), 0.026f, at(0, 0.92f * height, 0), 0.004f);
    for (int twig = 0; twig < 26; twig++) {
      final float part = (twig + 1) / 28f;
      final float y = 0.12f + part * (height - 0.2f);
      final float angle = 2.4f * twig;
      final float away = 0.8f * getCypressRadius(part);
      addWood(
          BROWN_BARK,
          4,
          at(0, y, 0),
          0.009f,
          turn(angle, 0.6f * away, y + 0.05f),
          0.006f,
          turn(angle, away, y + 0.12f),
          0.002f);
    }
    if (leafless) {
      return;
    }
    final int rings = 12;
    final Vector3f[] line = new Vector3f[rings + 1];
    final float[] radii = new float[rings + 1];
    for (int ring = 0; ring <= rings; ring++) {
      final float part = (float) ring / rings;
      line[ring] = at(0, 0.09f + part * (height - 0.12f), 0);
      radii[ring] = 0.84f * getCypressRadius(part) + 0.002f;
    }
    mesh.with(Leaf.CYPRESS.getInside(), Surface.PLAIN).tube(line, radii, 9);
    for (int tuft = 0; tuft < 420; tuft++) {
      final float part = 1 - FastMath.sqrt(leafChance.between(0, 1));
      final float angle = leafChance.between(0, FastMath.TWO_PI);
      // (ragged like a flame)
      final float lumps = 1 + 0.16f * FastMath.sin(3 * angle + 9 * part) * FastMath.sin(23 * part + 2 * angle);
      final float radius = getCypressRadius(part) * lumps;
      final Vector3f out = turn(angle, 1, 0.30f).normalizeLocal();
      final float light = leafChance.between(0.72f, 1.14f) * (0.80f + 0.35f * part) * (0.35f + 0.65f * lumps);
      mesh.with(TreeModels.shade(Leaf.CYPRESS.getLight(), light), Surface.FOLIAGE);
      final Vector3f along = turn(angle, 0.012f, 0.062f);
      mesh.tuft(
          turn(angle, radius, 0.10f + part * (height - 0.13f)), out, along, turn(angle + FastMath.HALF_PI, 0.034f, 0));
    }
  }

  private static float getCypressRadius(float part) {
    return 0.150f * FastMath.pow(FastMath.clamp(9 * part, 0.25f, 1), 0.5f) * FastMath.pow(1 - part, 0.62f);
  }

  private void addFig() {
    for (int stem = 0; stem < 5; stem++) {
      final float angle = stem * FastMath.TWO_PI / 5 + chance.between(-0.4f, 0.4f);
      final Vector3f end = turn(angle, chance.between(0.17f, 0.23f), chance.between(0.34f, 0.50f));
      addWood(BROWN_BARK, 6, at(0, -0.05f, 0), 0.030f, turn(angle, 0.045f, 0.15f), 0.024f, end, 0.008f);
      addClump(Leaf.FIG, end, 0.115f, 0.095f, 46, 0.052f);
    }
    addClump(Leaf.FIG, at(0, 0.60f, 0), 0.145f, 0.11f, 60, 0.052f);
  }

  // -- winter --------------------------------------------------------------------------------------------------------

  /**
   * Tiers of boughs that hang under the snow and turn up at their ends; foot: how high its lowest wood is.
   */
  private void addFir(float height, float foot) {
    addWood(
        BROWN_BARK,
        7,
        at(0, foot - 0.05f, 0),
        0.050f,
        at(0, foot + 0.4f * height, 0),
        0.032f,
        at(0, foot + 0.97f * height, 0),
        0.004f);
    final int tiers = 8;
    final float lowest = 0.15f * height;
    if (!leafless) {
      mesh.with(Leaf.FIR.getInside(), Surface.PLAIN);
      mesh.column(0, foot + lowest, 0, 0.93f * height - lowest, 0.19f * height, 0.006f, 9);
    }
    for (int tier = 0; tier < tiers; tier++) {
      final float part = tier / (tiers - 0.4f);
      final float y = foot + lowest + part * (0.96f * height - lowest);
      final float reach = height * (0.045f + 0.315f * FastMath.pow(1 - part, 0.9f));
      final int boughs = 9 - tier / 3;
      for (int bough = 0; bough < boughs; bough++) {
        final float angle = (bough + 0.5f * (tier % 2)) * FastMath.TWO_PI / boughs + chance.between(-0.16f, 0.16f);
        final float length = reach * chance.between(0.86f, 1.12f);
        if (leafless) {
          final Vector3f end = turn(angle, 0.7f * length, y - 0.10f * length);
          addWood(BROWN_BARK, 4, at(0, y, 0), 0.010f, turn(angle, 0.4f * length, y), 0.007f, end, 0.002f);
          continue;
        }
        final Vector3f[] rib = new Vector3f[5];
        for (int piece = 0; piece < rib.length; piece++) {
          final float way = (float) piece / (rib.length - 1);
          rib[piece] = turn(angle, way * length, y + length * (0.12f - 0.98f * way + 0.50f * way * way));
        }
        final int colour =
            TreeModels.shade(Leaf.FIR.getLight(), leafChance.between(0.75f, 1.10f) * (0.80f + 0.35f * part));
        addFrond(rib, 0.34f * length + 0.034f, 6, 0.75f, colour, 0.85f, 1);
      }
    }
  }

  private void addBareTree() {
    addRoots(DEAD_BARK, 6, 0.18f, 0.038f, 0.05f);
    final Vector3f middle = at(chance.between(-0.03f, 0.03f), 0.18f, chance.between(-0.03f, 0.03f));
    final Vector3f fork = at(chance.between(-0.04f, 0.04f), 0.34f, chance.between(-0.04f, 0.04f));
    addWood(DEAD_BARK, 9, at(0, -0.05f, 0), 0.086f, middle, 0.060f, fork, 0.052f);
    final int boughs = 5;
    for (int bough = 0; bough < boughs; bough++) {
      final float angle = bough * FastMath.TWO_PI / boughs + chance.between(-0.3f, 0.3f);
      addBough(
          fork,
          turn(angle, 0.9f, chance.between(0.45f, 0.95f)).normalizeLocal(),
          chance.between(0.25f, 0.31f),
          0.034f,
          4);
    }
    addBough(fork, at(0.1f, 1, -0.1f).normalizeLocal(), 0.28f, 0.036f, 4);
  }

  /**
   * Thin dry twigs from one root.
   */
  private void addThornBush() {
    for (int stem = 0; stem < 11; stem++) {
      final Vector3f direction = turn(2.4f * stem, chance.between(0.5f, 1.3f), 1).normalizeLocal();
      addBough(at(0, -0.03f, 0), direction, chance.between(0.20f, 0.28f), 0.016f, 2);
    }
  }

  /**
   * A bough that bends upwards and parts again and again.
   */
  private void addBough(Vector3f from, Vector3f direction, float length, float radius, int depth) {
    final Vector3f bent =
        direction.add(chance.between(-0.25f, 0.25f), 0.16f, chance.between(-0.25f, 0.25f)).normalizeLocal();
    final Vector3f middle = from.add(direction.mult(0.5f * length));
    final Vector3f end = middle.add(bent.mult(0.5f * length));
    addWood(
        DEAD_BARK, depth > 1 ? 6 : 4, from, radius, middle, 0.80f * radius, end, depth == 0 ? 0.001f : 0.58f * radius);
    if (depth == 0) {
      return;
    }
    for (int side = -1; side <= 1; side += 2) {
      final Vector3f aside =
          bent.cross(at(chance.between(-1, 1), chance.between(-0.4f, 0.4f), chance.between(-1, 1))).normalizeLocal();
      final Vector3f away = bent.add(aside.multLocal(side * chance.between(0.45f, 0.85f))).normalizeLocal();
      addBough(side > 0 ? end : middle, away, length * chance.between(0.60f, 0.78f), 0.60f * radius, depth - 1);
    }
  }

  // -- desert --------------------------------------------------------------------------------------------------------

  private void addPalm(float x, float z, float height) {
    final int rings = 26;
    final Vector3f[] line = new Vector3f[rings + 1];
    final float[] radii = new float[rings + 1];
    final float way = chance.between(0, FastMath.TWO_PI);
    final float lean = chance.between(0.06f, 0.13f);
    final float thick = 0.6f + 0.36f * height;
    for (int ring = 0; ring <= rings; ring++) {
      final float part = (float) ring / rings;
      line[ring] = turn(way, lean * part * part, -0.05f + part * (height + 0.05f)).addLocal(x, 0, z);
      // (the stubs of old leaves)
      radii[ring] =
          thick * (0.050f - 0.016f * part + 0.022f * FastMath.pow(1 - part, 6)) * (ring % 2 == 0 ? 1.14f : 0.84f);
    }
    mesh.with(PALM_BARK, Surface.BARK).tube(line, radii, 8);
    addPalmCrown(line[rings], 0.24f + 0.24f * height, height > 0.6f ? 22 : 16);
    if (!leafless) {
      for (int cluster = 0; cluster < 4; cluster++) {
        final float angle = cluster * FastMath.HALF_PI + chance.between(-0.3f, 0.3f);
        final Vector3f middle = line[rings].add(turn(angle + 0.8f, 0.105f, -0.190f));
        addWood(
            DATES, 4, line[rings], 0.008f, line[rings].add(turn(angle + 0.8f, 0.085f, -0.05f)), 0.007f, middle, 0.006f);
        for (int date = 0; date < 14; date++) {
          mesh.with(TreeModels.shade(DATES, leafChance.between(0.85f, 1.2f)));
          mesh.ball(
              middle.add(
                  leafChance.between(-0.032f, 0.032f),
                  leafChance.between(-0.065f, 0.040f),
                  leafChance.between(-0.032f, 0.032f)),
              0.021f,
              5);
        }
      }
    }
  }

  private void addPalmCrown(Vector3f top, float length, int fronds) {
    for (int frond = 0; frond < fronds; frond++) {
      // (from the oldest, which hang, to the youngest in the middle)
      final float young = (float) frond / fronds;
      final float angle = 2.4f * frond + chance.between(-0.2f, 0.2f);
      final float rise = -0.12f + 1.20f * young;
      final float droop = 1.60f + 0.10f * young;
      final float reach = length * chance.between(0.88f, 1.08f) * (1 - 0.25f * young * young);
      final Vector3f[] rib = new Vector3f[8];
      rib[0] = top;
      for (int piece = 1; piece < rib.length; piece++) {
        final float slope = rise - droop * FastMath.pow(piece / (rib.length - 1f), 1.4f);
        final float step = reach / (rib.length - 1);
        rib[piece] = rib[piece - 1].add(turn(angle, step * FastMath.cos(slope), step * FastMath.sin(slope)));
      }
      if (leafless) {
        if (frond % 3 == 0) {
          addWood(PALM_BARK, 4, top, 0.008f, rib[3], 0.006f, rib[6], 0.002f);
        }
        continue;
      }
      final int colour =
          young < 0.14f
              ? TreeModels.shade(DEAD_PALM_LEAF, leafChance.between(0.8f, 1.1f))
              : TreeModels.shade(TreeModels.mix(PALM_LEAF, YOUNG_PALM_LEAF, young), leafChance.between(0.72f, 1.18f));
      addFrond(rib, 0.072f, 10, 0.70f, colour, 1, 1.25f);
    }
  }

  /**
   * A thin trunk under a wide, flat crown.
   */
  private void addAcacia() {
    addRoots(DEAD_BARK, 5, 0.13f, 0.028f, 0.03f);
    final float lean = chance.between(0, FastMath.TWO_PI);
    final Vector3f fork = turn(lean, 0.085f, 0.28f);
    addWood(DEAD_BARK, 8, at(0, -0.05f, 0), 0.058f, turn(lean + 0.7f, 0.035f, 0.13f), 0.044f, fork, 0.036f);
    final int boughs = 7;
    for (int bough = 0; bough < boughs; bough++) {
      final float angle = bough * FastMath.TWO_PI / boughs + chance.between(-0.2f, 0.2f);
      final float away = chance.between(0.34f, 0.43f);
      final Vector3f end = turn(angle, away, chance.between(0.61f, 0.65f));
      final Vector3f bend = fork.mult(0.6f).addLocal(turn(angle, 0.45f * away, 0.29f));
      addWood(DEAD_BARK, 5, fork, 0.024f, bend, 0.017f, end, 0.005f);
      addClump(Leaf.ACACIA, end, 0.150f, 0.034f, 60, 0.036f);
      final Vector3f twig = turn(angle + 0.4f, 0.52f * away, chance.between(0.68f, 0.71f));
      addWood(DEAD_BARK, 4, bend, 0.012f, bend.add(twig).multLocal(0.5f), 0.008f, twig, 0.003f);
      addClump(Leaf.ACACIA, twig, 0.150f, 0.036f, 56, 0.036f);
    }
    addClump(Leaf.ACACIA, at(0, 0.735f, 0), 0.16f, 0.034f, 60, 0.036f);
  }

  // -- swamp ---------------------------------------------------------------------------------------------------------

  private void addWillow() {
    addRoots(MARSH_BARK, 10, 0.27f, 0.036f, 0.09f);
    final Vector3f middle = turn(chance.between(0, 6), 0.05f, 0.20f);
    final Vector3f fork = turn(chance.between(0, 6), 0.03f, 0.40f);
    addWood(
        MARSH_BARK,
        9,
        at(0, -0.05f, 0),
        0.110f,
        turn(chance.between(0, 6), 0.02f, 0.08f),
        0.074f,
        middle,
        0.062f,
        fork,
        0.056f);
    final int boughs = 6;
    for (int bough = 0; bough < boughs; bough++) {
      final float angle = bough * FastMath.TWO_PI / boughs + chance.between(-0.3f, 0.3f);
      final float away = chance.between(0.19f, 0.27f);
      final float high = chance.between(0.66f, 0.76f);
      final Vector3f end = turn(angle, away, high);
      addWood(MARSH_BARK, 6, fork, 0.034f, turn(angle, 0.45f * away, high - 0.10f), 0.024f, end, 0.008f);
      addClump(Leaf.WILLOW, end, 0.135f, 0.085f, 34, 0.046f);
      addStrands(end, angle, 13);
    }
    addClump(Leaf.WILLOW, fork.add(0, 0.42f, 0), 0.17f, 0.10f, 48, 0.046f);
    addStrands(fork.add(0, 0.40f, 0), 0, 8);
  }

  /**
   * Twigs that hang from a bough almost down to the ground.
   */
  private void addStrands(Vector3f bough, float outwards, int count) {
    if (leafless) {
      return;
    }
    for (int strand = 0; strand < count; strand++) {
      final float angle =
          outwards + (strand - 0.5f * count) * (count > 8 ? 0.36f : 0.80f) + leafChance.between(-0.15f, 0.15f);
      final float away = leafChance.between(0.09f, 0.15f);
      final float fall = leafChance.between(0.28f, 0.48f);
      final Vector3f[] rib = new Vector3f[6];
      for (int piece = 0; piece < rib.length; piece++) {
        final float way = (float) piece / (rib.length - 1);
        final float out = away * FastMath.sqrt(Math.min(1, 2.2f * way)) + 0.02f * way;
        rib[piece] = bough.add(turn(angle, out, 0.05f - fall * way * way * (1.3f - 0.3f * way)));
      }
      final int colour = TreeModels.shade(Leaf.WILLOW.getLight(), leafChance.between(0.62f, 1.08f));
      addFrond(rib, 0.036f, 8, 0.30f, colour, 0.72f, 1);
    }
  }

  /**
   * What is left of an old trunk: broken off, with holes, hung with moss.
   */
  private void addHollowStump() {
    addRoots(MARSH_BARK, 9, 0.25f, 0.038f, 0.09f);
    final Vector3f neck = turn(chance.between(0, 6), 0.05f, 0.36f);
    addWood(
        MARSH_BARK, 10, at(0, -0.05f, 0), 0.125f, at(0, 0.10f, 0), 0.088f, neck, 0.076f, neck.add(0, 0.05f, 0), 0.070f);
    mesh.with(HOLLOW).ball(neck.add(0, 0.045f, 0), 0.060f, 0.014f, 0.060f, 8);
    for (int splinter = 0; splinter < 5; splinter++) {
      final float angle = splinter * FastMath.TWO_PI / 5;
      final float high = splinter < 2 ? 0.22f - 0.09f * splinter : chance.between(0.04f, 0.08f);
      addWood(
          MARSH_BARK,
          5,
          neck.add(turn(angle, 0.046f, -0.04f)),
          0.044f,
          neck.add(turn(angle, 0.048f, 0.5f * high)),
          0.034f,
          neck.add(turn(angle, 0.044f, high)),
          0.002f);
    }
    for (int hole = 0; hole < 3; hole++) {
      final float angle = hole * 2.1f + 0.4f;
      mesh.with(HOLLOW).ball(turn(angle, 0.066f, 0.15f + 0.07f * hole), 0.026f, 0.042f, 0.026f, 8);
    }
    for (int bough = 0; bough < 3; bough++) {
      final float angle = bough * 2.1f + chance.between(0.9f, 1.5f);
      final float high = chance.between(0.26f, 0.36f);
      final Vector3f end = turn(angle, chance.between(0.22f, 0.28f), high + chance.between(0.10f, 0.20f));
      addWood(MARSH_BARK, 6, turn(angle, 0.05f, high), 0.032f, turn(angle, 0.15f, high + 0.04f), 0.020f, end, 0.003f);
      for (int moss = 0; moss < 3 && !leafless; moss++) {
        final Vector3f top = turn(angle, 0.12f + 0.045f * moss, high + 0.03f + 0.03f * moss);
        final float fall = leafChance.between(0.08f, 0.17f);
        final Vector3f[] rib = {top, top.add(0, -0.5f * fall, 0), top.add(0, -fall, 0)};
        addFrond(rib, 0.026f, 4, 0.2f, TreeModels.shade(HANGING_MOSS, leafChance.between(0.7f, 1.05f)), 0.8f, 1);
      }
    }
  }

  // -- pieces --------------------------------------------------------------------------------------------------------

  private void addRoots(int colour, int count, float length, float thick, float arch) {
    for (int root = 0; root < count; root++) {
      final float angle = root * FastMath.TWO_PI / count + chance.between(-0.25f, 0.25f);
      final float reach = length * chance.between(0.75f, 1.2f);
      addWood(
          colour,
          6,
          turn(angle, 0.02f, arch + 0.05f),
          thick,
          turn(angle + 0.05f, 0.40f * reach, 0.55f * arch),
          0.72f * thick,
          turn(angle + chance.between(-0.2f, 0.3f), 0.72f * reach, 0.012f),
          0.45f * thick,
          turn(angle + chance.between(-0.4f, 0.4f), reach, -0.035f),
          0.2f * thick);
    }
  }

  /**
   * A bent piece of wood: places, each followed by the radius there.
   */
  private void addWood(int colour, int sides, Object... placesAndRadii) {
    final int count = placesAndRadii.length / 2;
    final int parts = 3;
    final Vector3f[] line = new Vector3f[(count - 1) * parts + 1];
    final float[] radii = new float[line.length];
    for (int index = 0; index < line.length; index++) {
      final int piece = Math.min(count - 2, index / parts);
      final float part = (float) (index - piece * parts) / parts;
      line[index] =
          FastMath.interpolateCatmullRom(
              part,
              0.5f,
              getPlace(placesAndRadii, Math.max(0, piece - 1)),
              getPlace(placesAndRadii, piece),
              getPlace(placesAndRadii, piece + 1),
              getPlace(placesAndRadii, Math.min(count - 1, piece + 2)));
      radii[index] =
          FastMath.interpolateLinear(
              part, (Float) placesAndRadii[2 * piece + 1], (Float) placesAndRadii[2 * piece + 3]);
    }
    mesh.with(TreeModels.shade(colour, chance.between(0.88f, 1.10f)), Surface.BARK).tube(line, radii, sides);
  }

  private static Vector3f getPlace(Object[] placesAndRadii, int index) {
    return (Vector3f) placesAndRadii[2 * index];
  }

  /**
   * A ball of leaves around a dark inside, lighter towards its top.
   */
  private void addClump(Leaf leaf, Vector3f middle, float radius, float height, int tufts, float size) {
    if (leafless) {
      return;
    }
    // (seen through the gaps of fine leaves it must lie deeper)
    final float inside = leaf == Leaf.WILLOW ? 0.80f : 0.68f;
    mesh.with(leaf.getInside(), Surface.PLAIN).ball(middle, inside * radius, inside * height, inside * radius, 8);
    for (int tuft = 0; tuft < tufts; tuft++) {
      final Vector3f out = chooseDirection();
      final float depth = leafChance.between(0.80f, 1.08f);
      final Vector3f place = middle.add(depth * radius * out.x, depth * height * out.y, depth * radius * out.z);
      final float light = leafChance.between(0.85f, 1.15f) * (0.72f + 0.38f * out.y) * (0.45f + 0.55f * depth);
      mesh.with(TreeModels.shade(leaf.getLight(), light), Surface.FOLIAGE);
      final Vector3f normal = at(out.x / radius, out.y / height, out.z / radius).normalizeLocal();
      final Vector3f tilted = normal.add(chooseDirection().multLocal(0.55f)).normalizeLocal();
      final Vector3f along = tilted.cross(chooseDirection()).normalizeLocal();
      final Vector3f across = tilted.cross(along).normalizeLocal();
      mesh.tuft(place, normal, along.multLocal(size), across.multLocal(size));
    }
  }

  /**
   * A feathered leaf along its rib. width: at its widest, to each side; fold: how far its sides hang, in widths; low:
   * how bright it is at its end; cut: how far its leaflets part from each other (Model.frag), 1 for a dense leaf.
   */
  private void addFrond(Vector3f[] rib, float width, int leaflets, float fold, int colour, float low, float cut) {
    final int last = rib.length - 1;
    for (int half = -1; half <= 1; half += 2) {
      final int start = mesh.nextPoint();
      for (int piece = 0; piece <= last; piece++) {
        final float part = (float) piece / last;
        final Vector3f along = rib[Math.min(last, piece + 1)].subtract(rib[Math.max(0, piece - 1)]).normalizeLocal();
        Vector3f side = along.cross(Vector3f.UNIT_Y);
        if (side.length() < 0.2f) {
          // (it hangs straight down: seen from outside)
          side = at(-rib[piece].z, 0, rib[piece].x);
        }
        side.normalizeLocal();
        final Vector3f up = side.cross(along).normalizeLocal();
        final float wide = width * FastMath.pow(FastMath.sin(FastMath.PI * (0.10f + 0.84f * part)), 0.6f);
        final Vector3f edge = rib[piece].add(side.mult(half * wide)).addLocal(up.mult(-fold * wide));
        final Vector3f normal = up.add(side.mult(0.45f * half * fold)).normalizeLocal();
        mesh.with(TreeModels.shade(colour, FastMath.interpolateLinear(part, 1, low)), Surface.FROND);
        mesh.point(rib[piece], normal, leaflets * part, 0);
        mesh.point(edge, normal, leaflets * part, cut);
      }
      for (int piece = 0; piece < last; piece++) {
        final int first = start + 2 * piece;
        mesh.triangle(first, first + 2, first + 3);
        mesh.triangle(first, first + 3, first + 1);
      }
    }
  }

  private static Vector3f turn(float angle, float away, float y) {
    return at(away * FastMath.cos(angle), y, away * FastMath.sin(angle));
  }

  private Vector3f chooseDirection() {
    final float up = leafChance.between(-1, 1);
    final float angle = leafChance.between(0, FastMath.TWO_PI);
    return turn(angle, FastMath.sqrt(1 - up * up), up);
  }
}
