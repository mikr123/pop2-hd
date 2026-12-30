package pop2.logic;

/**
 * The names of the tile numbers the code itself sets or tests, so that it says Tile.WATER instead of 0x00. A tile
 * number is byte 1 of a cell and chooses its picture; the many tiles that only come from tables have no name here. What
 * a tile means for the game (water, road, farmland ...) is in its class: TileFlag.
 */
public final class Tile {

  /**
   * Open water at sea level.
   */
  public static final int WATER = 0x00;

  public static final int GRASS = 0x0F;

  /**
   * Slopes and grass of higher land (0x10 - 0x1F), in the order of those of the coast.
   */
  public static final int HILLS = 0x10;

  public static final int HILLS_LAST = 0x1F;

  /**
   * The farmland around the settlements of deity 1, of deity 2.
   */
  public static final int FARMLAND_1 = 0x2F;

  public static final int FARMLAND_2 = 0x3F;

  /**
   * Scorched land (a burnt settlement, fire).
   */
  public static final int SCORCHED = 0x5F;

  public static final int FONT = 0x8F;
  public static final int YOUNG_FUNGUS = 0x91;

  /**
   * Fungus spreading (0x92 - 0x94), ripe (0x95), the last fungus tile (0x96).
   */
  static final int FUNGUS_SPREADING_LAST = 0x94;

  public static final int FUNGUS_LAST = 0x96;

  /**
   * The tile before the first whirlpool tile; the first phase is 0x98 - 0x9B, the next ones follow in steps of 4.
   */
  static final int WHIRLPOOL_BEFORE = 0x97;

  public static final int WHIRLPOOL = 0x98;

  public static final int WHIRLPOOL_LAST = 0xA7;

  /**
   * The first of the four swamp tiles.
   */
  public static final int SWAMP = 0xA8;

  /**
   * The first earthquake crack tile (+ direction / 2): eight ways through a cell for each width.
   */
  public static final int CRACK = 0xAC;

  /**
   * The first road tile (0xC5 - 0xD8): four slopes, then flat land by the sides that a road leads to. The number of
   * these has one binary digit for each side: back, right, front, left.
   */
  public static final int ROAD_FIRST = 0xC5;

  public static final int LAVA_CRATER = 0xDC;

  /**
   * Volcanic rock: flat, + the slope bits of the tile it replaces (0xE1 - 0xEE).
   */
  public static final int LAVA_ROCK = 0xE0;

  /**
   * The edges of a crater follow the slopes of volcanic rock.
   */
  public static final int CRATER_EDGE_LAST = 0xF3;

  public static final int FLOWERS = 0xF5;

  /**
   * The 16 lava tiles begin with LAVA_ROCK (0xE0 - 0xEF).
   */
  private static final int LAVA_TILES = 16;

  private Tile() {
  }

  /**
   * (01BA:56AF) Does the tile lie at its corner level on the maps (water, lava rock, the whirlpool and the first swamp
   * tile)? Every other tile is drawn one level higher.
   */
  public static boolean isFlatOnMap(int tile) {
    return tile == WATER || tile == LAVA_ROCK || (WHIRLPOOL <= tile && tile <= SWAMP);
  }

  /**
   * Is it a lava tile (its map colours come from the lava table)?
   */
  public static boolean isLava(int tile) {
    return tile / LAVA_TILES == LAVA_ROCK / LAVA_TILES;
  }

  /**
   * The farmland tile of a deity (deity 1: FARMLAND_1, every other owner FARMLAND_2).
   */
  static int farmlandOf(int owner) {
    return owner == 1 ? FARMLAND_1 : FARMLAND_2;
  }
}
