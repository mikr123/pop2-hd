package pop2.logic;

/**
 * The names of the animations the code itself starts, so that it does not contain bare numbers.
 *
 * <p>Animation sequences of DATA/HSEQ.ANI that the code sets by number (a record's animation, word +0x0A, is the offset
 * of its sequence). Sequences chosen through tables (by hero type, state, graphics class) are not here; see CodeTable.
 */
public final class Sequence {

  // -- walkers
  static final int AT_MAGNET = 0x168;
  static final int BURNING_PERSON = 0x178;
  static final int FIGHT = 0x1C8;
  static final int LAVA_DEATH = 0x564;

  /**
   * Struck by lightning: charred.
   */
  static final int CHARRED = 0x750;

  static final int STRUCK_PERSON = 0x738;
  static final int STRUCK_SETTLEMENT = 0x744;

  /**
   * Breaking an enemy city wall: a walker of deity 1, of the other deity.
   */
  static final int WALL_BREACH_1 = 0x7CC;

  static final int WALL_BREACH_2 = 0x7D4;

  /**
   * Dying on a hazard or of the plague (the plague uses the second one for deity 2).
   */
  static final int DYING_1 = 0x7DC;

  static final int DYING_2 = 0x7E8;

  /**
   * Dying of hunger (no people left).
   */
  static final int STARVING = 0x7F4;

  public static final int HERO_DEATH = 0x9D4;

  /**
   * Converted at a baptismal font: a walker of deity 1, of the other deity.
   */
  static final int CONVERSION_1 = 0xBD8;

  static final int CONVERSION_2 = 0xC0C;
  static final int WAIT = 0xCCC;
  public static final int FIGHT_WON_1 = 0x1B60;
  public static final int FIGHT_WON_2 = 0x1D04;
  public static final int CORPSE = 0x1EA8;
  static final int WHIRLPOOL_DEATH = 0x19A0;

  /**
   * Carried by a whirlwind, dropped by it.
   */
  static final int WHIRLED = 0x4D4;

  static final int DROPPED = 0x68C;

  /**
   * The papal magnet of deity 1, of deity 2.
   */
  public static final int PAPAL_MAGNET_1 = 0x1D4;

  public static final int PAPAL_MAGNET_2 = 0x1E8;

  /**
   * The end of the papal magnet sequence of deity 2.
   */
  public static final int PAPAL_MAGNET_2_END = 0x204;

  /**
   * The plague over a figure.
   */
  static final int PLAGUE = 0xDDC;

  // -- scenery and walls
  /**
   * The step of a tree's animation that shows it full-grown.
   */
  public static final int TREE_GROWN = 0x26C;

  public static final int BURNING_TREE = 0xF44;
  public static final int TREE_EMBERS = 0xAD8;
  public static final int TREE_ASH = 0xAE0;

  /**
   * City wall pieces: a tower, the straight pieces along the map's axes, a gate on a road (two directions).
   */
  static final int WALL_TOWER = 0x5BC;

  public static final int WALL_ALONG_Y = 0x5CC;
  public static final int WALL_ALONG_X = 0x5DC;
  public static final int WALL_GATE = 0xB44;
  public static final int WALL_GATE_CROSSWISE = 0xB54;

  /**
   * A list of sequences of wall rubble, by the piece's subtype.
   */
  static final int WALL_RUBBLE_LIST = 0xB96;

  // -- effects
  static final int FIRE = 0x1A0;
  static final int BOMB_IMPACT = 0x49C;
  static final int FIRE_MOVE = 0x4B8;
  static final int WHIRLWIND = 0x4C8;

  /**
   * Lava or a bomb meeting water; the start of basalt.
   */
  static final int WATER_SPLASH = 0x5EC;

  static final int FIRE_END = 0x660;
  public static final int WHIRLWIND_END = 0x6CC;
  static final int CLOUD = 0x6E0;

  /**
   * Where the cloud's animation starts again.
   */
  static final int CLOUD_LOOP = 0x6F8;

  static final int CLOUD_FADE = 0x720;
  public static final int VOLCANO_BOMB = 0x81C;

  /**
   * The four storm clouds (+ 0, 4, 8, 12).
   */
  static final int STORM = 0xCE4;

  /**
   * The two columns of lightning or rain (+ 0, 4).
   */
  public static final int BOLT = 0xD30;

  public static final int BOLT_2 = 0xD34;

  // -- user interface
  /**
   * The weapon symbols in the colosseum (+ the weapon of the figure).
   */
  public static final int WEAPONS = 0x140;

  /**
   * The paint tools at the mouse: blue man, red man, tree, rock.
   */
  static final int PAINT_BLUE_MAN = 0x3C;

  static final int PAINT_RED_MAN = 0xDC;
  static final int PAINT_TREE = 0x25C;
  static final int PAINT_ROCK = 0xAE8;

  private Sequence() {
  }
}
