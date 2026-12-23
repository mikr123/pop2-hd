package pop2.logic;

/**
 * Which kind of game is being played. Menus, rules and the end of a level depend on it.
 */
public enum GameKind {

  /**
   * No game has begun yet.
   */
  NONE(0),

  /**
   * A conquest level from CONQUEST.DAT.
   */
  CONQUEST(2),

  /**
   * A custom game (also after Alt + C).
   */
  CUSTOM(4),

  /**
   * A game of two players.
   */
  TWO_PLAYER(6);

  /**
   * The value in the data segment.
   */
  private final int code;

  GameKind(int code) {
    this.code = code;
  }

  /**
   * The kind with this code, NONE for any other.
   */
  static GameKind of(int code) {
    for (final GameKind kind : values()) {
      if (kind.code == code) {
        return kind;
      }
    }
    return NONE;
  }

  public int getCode() {
    return code;
  }
}
