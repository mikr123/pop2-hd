package pop2.logic;

/**
 * What an object is doing at the moment: deciding where to go, walking, fighting, being a settlement, dying and so on
 * (byte +0x16 of its record). In every tick ObjectSimulation passes the object to the method for its state; that method
 * may choose the next state. The names follow the handlers and animation tables of the original.
 */
public enum ObjectState {

  /**
   * A code that is no known state.
   */
  UNKNOWN(-1),
  NONE(0),
  DECIDE(2),
  WALK(4),
  SETTLEMENT(6),
  BURNING(8),
  WAIT(10),
  MEET(12),
  ATTACK(14),
  DEFEND(16),
  GO_TO_MAGNET(18),
  WHIRLED(20),
  DROWNING(22),
  FIGHT_LOST(24),
  /**
   * Dropped by a whirlwind.
   */
  DROPPED(26),
  STRUCK(28),
  STRUCK_SETTLEMENT(30),
  CHARRED(32),
  RECOVER(34),
  HERO_SEEK(36),
  HERO_CHASE(38),
  BURNING_SETTLEMENT(40),
  /**
   * Bounced off an enemy city wall.
   */
  BOUNCED(42),
  STARVED(44),
  WHIRLPOOL_DEATH(46),
  RUIN(48),
  CRACK_DEATH(50),
  CHARMED(52),
  CONVERTED(54),
  SWAMP_DEATH(56),
  AT_MAGNET(58),
  LAVA(60),
  PLAGUE_DEATH(62),
  HERO_DEATH(64),
  FIGHT_WON(66),
  NEUTRAL(68),
  NEUTRAL_RUIN(70),
  /**
   * A state without picture and without handler.
   */
  INVISIBLE(72);

  private static final ObjectState[] BY_CODE = new ObjectState[0x100];

  static {
    for (final ObjectState state : values()) {
      if (state.code >= 0) {
        BY_CODE[state.code] = state;
      }
    }
  }

  /**
   * The byte +0x16.
   */
  private final int code;

  ObjectState(int code) {
    this.code = code;
  }

  /**
   * The state with this code, UNKNOWN for any other.
   */
  public static ObjectState of(int code) {
    final ObjectState state = code >= 0 && code < BY_CODE.length ? BY_CODE[code] : null;
    return state != null ? state : UNKNOWN;
  }

  /**
   * Whether somebody in this state is a Ruin: it burns or has fallen and disappears after a while.
   */
  boolean isRuin() {
    return this == BURNING_SETTLEMENT || this == RUIN || this == NEUTRAL_RUIN;
  }

  int getCode() {
    return code;
  }
}
