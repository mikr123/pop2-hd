package pop2.gfx;

/**
 * How the land of a close-up is shown.
 */
public enum LandLook {

  /**
   * The original's blocks.
   */
  CLASSIC("OFF", 1),

  /**
   * In 3D, with slopes, grass and sand as in nature.
   */
  NATURAL("ON", 1),

  /**
   * In 3D, made of level layers with upright edges, several to a level.
   */
  LAYERED("LAYERS", 1),

  /**
   * The same with a single layer to a level, so that the land is flatter.
   */
  FLAT_LAYERS("FLAT_LAYERS", 1 / 3.0);

  private final String code;
  private final double levelShare;

  LandLook(String code, double levelShare) {
    this.code = code;
    this.levelShare = levelShare;
  }

  /**
   * The value of LAND3D in PROTO.CFG.
   */
  public String getCode() {
    return code;
  }

  /**
   * How high a level of the land appears, as a share of its height in the original.
   */
  public double getLevelShare() {
    return levelShare;
  }

  public boolean isLayered() {
    return this == LAYERED || this == FLAT_LAYERS;
  }

  public static LandLook ofCode(String code) {
    for (final LandLook look : values()) {
      if (look.code.equals(code)) {
        return look;
      }
    }
    return NATURAL;
  }

  /**
   * The one after this, after the last one the first again.
   */
  public LandLook next() {
    return values()[(ordinal() + 1) % values().length];
  }
}
