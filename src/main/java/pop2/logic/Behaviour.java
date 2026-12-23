package pop2.logic;

/**
 * What a deity tells its people to do: settle, go to the papal magnet, join each other or fight. Every walker follows
 * it when he decides where to go. Kept in the record of the deity (Player), set by the commands 14 / 16 / 18 / 20.
 */
public enum Behaviour {

  /**
   * No deity plays here (the neutral side, or no level yet).
   */
  NONE(0),

  /**
   * Settle: look for flat land and build.
   */
  SETTLE(0x0E),

  /**
   * Go to the papal magnet; the first to arrive becomes the leader.
   */
  GO_TO_MAGNET(0x10),

  /**
   * Join: walkers look for their own kind and merge.
   */
  JOIN(0x12),

  /**
   * Fight: walkers look for the enemy.
   */
  FIGHT(0x14);

  /**
   * The value in the player record.
   */
  private final int code;

  Behaviour(int code) {
    this.code = code;
  }

  /**
   * The behaviour with this code, NONE for any other.
   */
  static Behaviour of(int code) {
    for (final Behaviour behaviour : values()) {
      if (behaviour.code == code) {
        return behaviour;
      }
    }
    return NONE;
  }

  int getCode() {
    return code;
  }
}
