package pop2.land3d;

import com.jme3.scene.Mesh;

/**
 * The trees that grow in the four world types.
 */
enum TreeSpecies {

  OLIVE,
  CYPRESS,
  FIG,
  FIR,
  DATE_PALM,
  ACACIA,
  WILLOW,
  HOLLOW_STUMP,
  BARE_TREE,
  THORN_BUSH;

  static final int VARIANTS = 3;

  /**
   * The four forms that the game knows.
   */
  enum Stage {

    SMALL,
    MIDDLE,
    BIG,
    BARE
  }

  private static final TreeSpecies[][] BIG = {
    {OLIVE, OLIVE, CYPRESS}, {FIR, FIR, FIR}, {DATE_PALM, DATE_PALM, ACACIA}, {WILLOW, WILLOW, WILLOW}
  };
  private static final TreeSpecies[][] MIDDLE = {
    {CYPRESS, FIG, OLIVE}, {FIR, FIR, FIR}, {ACACIA, DATE_PALM, ACACIA}, {WILLOW, WILLOW, WILLOW}
  };
  private static final TreeSpecies[] SMALL = {FIG, FIR, DATE_PALM, WILLOW};
  private static final TreeSpecies[] BARE = {OLIVE, BARE_TREE, THORN_BUSH, HOLLOW_STUMP};

  /**
   * share: 0 to 1, tells trees of the same form apart.
   */
  static TreeSpecies choose(int worldType, Stage stage, float share) {
    final int choice = (int) (3 * VARIANTS * share) % 3;
    return switch (stage) {
      case BIG -> BIG[worldType][choice];
      case MIDDLE -> MIDDLE[worldType][choice];
      case SMALL -> SMALL[worldType];
      case BARE -> BARE[worldType];
    };
  }

  /**
   * leafless: what a fire leaves of it.
   */
  Mesh createMesh(int variant, boolean leafless) {
    return new TreeGrowth(100 * ordinal() + variant, leafless).grow(this, variant);
  }

  /**
   * Torn out of the ground, with the middle of its trunk at 0; its roots hold some soil.
   */
  Mesh createUprooted() {
    return new TreeGrowth(100 * ordinal() + 50, false).growUprooted(this);
  }
}
