package pop2.logic;

/**
 * Which of the original's two layouts the game screen has: with the small close-up and the table around it, or FULL
 * SCREEN.
 */
public enum ScreenLayout {

  /**
   * The normal layout: 8 x 8 close-up, overview map, Colosseum, panel.
   */
  NORMAL(8),

  /**
   * FULL SCREEN: the big close-up with the panel at the left (EMSICON1).
   */
  FULL_SCREEN(0x18);

  /**
   * The value in the data segment.
   */
  private final int code;

  ScreenLayout(int code) {
    this.code = code;
  }

  public int getCode() {
    return code;
  }
}
