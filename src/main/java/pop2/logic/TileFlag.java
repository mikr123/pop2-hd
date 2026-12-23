package pop2.logic;

/**
 * What the land of a cell is and allows: water, flat, road, farmland and so on. The rules ask for these properties
 * instead of comparing single tile numbers, because many tiles share one property.
 *
 * <p>They are the bits of a tile's class (Table.TILE_CLASS, one word per tile).
 */
public enum TileFlag {

  /**
   * Flat grass a settlement can be built on (tiles 0x0F, 0x1F, the young fungus 0x91, 0x97, 0xF5).
   */
  FLAT(0x01),
  /**
   * Farmland of deity 1 (tile 0x2F).
   */
  FARMLAND_1(0x02),
  /**
   * Farmland of deity 2 (tile 0x3F).
   */
  FARMLAND_2(0x04),
  /**
   * Water (tiles 0x00, 0x10 and the whirlpool 0x98 - 0xA7).
   */
  WATER(0x08),
  /**
   * Fungus (0x91 - 0x96).
   */
  FUNGUS(0x10),
  /**
   * Scorched land (0x5F) and lava craters.
   */
  SCORCHED(0x20),
  /**
   * Road (0xC5 - 0xD8).
   */
  ROAD(0x40),
  /**
   * Earthquake crack (0xAC - 0xC4).
   */
  CRACK(0x80),
  /**
   * Baptismal font (0x8F, 0x90).
   */
  FONT(0x100),
  /**
   * Swamp (0xA8 - 0xAB).
   */
  SWAMP(0x200),
  /**
   * Lava crater (0xDC - 0xDF).
   */
  LAVA_CRATER(0x400),
  /**
   * Whirlpool (0x98 - 0xA7).
   */
  WHIRLPOOL(0x800);

  /**
   * The bit in the class word.
   */
  private final int bit;

  TileFlag(int bit) {
    this.bit = bit;
  }

  /**
   * Whether the class word has this bit.
   */
  public boolean isIn(int tileClass) {
    return (tileClass & bit) != 0;
  }

  /**
   * The bits of these flags together.
   */
  public static int maskOf(TileFlag... flags) {
    int mask = 0;
    for (final TileFlag flag : flags) {
      mask |= flag.bit;
    }
    return mask;
  }

  /**
   * Whether the class word has any of these bits.
   */
  static boolean isAnyIn(int tileClass, TileFlag... flags) {
    return (tileClass & maskOf(flags)) != 0;
  }
}
