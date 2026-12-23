package pop2.logic;

/**
 * What a thing on the map is: walker, settlement, corpse, tree, rock, effect ... (byte +0x00 of its record). The rules
 * use it to find out whom or what they have in front of them on a cell.
 */
public enum ObjectKind {

  /**
   * A code that is no known kind.
   */
  UNKNOWN(-1),
  /**
   * A place that has not been used yet.
   */
  NONE(0),
  WALKER(0x02),
  SETTLEMENT(0x04),
  BURNING_PERSON(0x06),
  /**
   * A person carried by a whirlwind.
   */
  WHIRLED_PERSON(0x08),
  DROWNING_PERSON(0x0A),
  /**
   * A walker falling into an earthquake crack.
   */
  CRACK_VICTIM(0x0C),
  /**
   * A walker converted at a baptismal font.
   */
  CONVERTED(0x0E),
  SWAMP_VICTIM(0x10),
  CORPSE(0x12),
  PAPAL_MAGNET(0x14),
  TREE(0x16),
  ROCK(0x18),
  WALL_PIECE(0x1A),
  WALL_RUBBLE(0x1C),
  /**
   * A burning tree; scenery with byte +0x01 set sinks.
   */
  BURNING_TREE(0x1E),
  WHIRLWIND(0x20),
  FIRE_COLUMN(0x22),
  WHIRLPOOL(0x24),
  FUNGUS(0x26),
  THUNDER_CLOUD(0x28),
  LIGHTNING(0x2A),
  VOLCANO_BOMB(0x2C),
  /**
   * Kinds the original never draws (0x2E, 0x30, 0x34); which records carry them is not known.
   */
  UNDRAWN_2E(0x2E),
  UNDRAWN_30(0x30),
  TIDAL_WAVE(0x32),
  UNDRAWN_34(0x34),
  STORM_CLOUD(0x36),
  LAVA(0x38),
  BASALT(0x3A),
  NEUTRAL(0x3C),
  FIRE_RAY(0x44);

  /**
   * The first and the last kind of a figure (walkers, settlements and the people dying in some way).
   */
  private static final int FIRST_FIGURE = 0x02;

  private static final int LAST_FIGURE = 0x12;

  private static final ObjectKind[] BY_CODE = new ObjectKind[0x100];

  static {
    for (final ObjectKind kind : values()) {
      if (kind.code >= 0) {
        BY_CODE[kind.code] = kind;
      }
    }
  }

  /**
   * The byte +0x00.
   */
  private final int code;

  ObjectKind(int code) {
    this.code = code;
  }

  /**
   * The kind with this code, UNKNOWN for any other.
   */
  public static ObjectKind of(int code) {
    final ObjectKind kind = code >= 0 && code < BY_CODE.length ? BY_CODE[code] : null;
    return kind != null ? kind : UNKNOWN;
  }

  /**
   * Whether it is a figure: a walker, a settlement or somebody who dies in some way.
   */
  boolean isFigure() {
    return FIRST_FIGURE <= code && code <= LAST_FIGURE;
  }

  int getCode() {
    return code;
  }
}
