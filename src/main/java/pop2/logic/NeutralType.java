package pop2.logic;

/**
 * Which of the six neutral creatures a creature is, named after what it does on its way straight across the map. Stored
 * in word +0x28 of a record of the kind NEUTRAL.
 */
public enum NeutralType {

  /**
   * A code that is no neutral creature.
   */
  UNKNOWN(-1),
  /**
   * Cracks flat land; on water it swims (only the second part of its picture is drawn).
   */
  CRACKS_LAND(2),
  LOWERS_LAND(4),
  /**
   * Now and then a whirlwind.
   */
  RAISES_WHIRLWINDS(6),
  PLANTS_TREES(8),
  /**
   * Now and then a fire column.
   */
  RAISES_FIRE(10),
  /**
   * Death around it.
   */
  SPREADS_DEATH(12);

  /**
   * The word +0x28.
   */
  private final int code;

  NeutralType(int code) {
    this.code = code;
  }

  /**
   * The type with this code, UNKNOWN for any other.
   */
  public static NeutralType of(int code) {
    for (final NeutralType type : values()) {
      if (type.code == code) {
        return type;
      }
    }
    return UNKNOWN;
  }

  int getCode() {
    return code;
  }
}
