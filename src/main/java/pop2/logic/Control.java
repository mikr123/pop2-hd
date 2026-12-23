package pop2.logic;

/**
 * Who plays a deity: the human, the computer, or the human with help of the computer. Decides whether ComputerDeity
 * acts for it. Kept in the record of the deity (Player).
 */
public enum Control {

  /**
   * Nobody plays it (the neutral side, or no level yet).
   */
  NONE(0),

  /**
   * The human plays it.
   */
  HUMAN(2),

  /**
   * The computer plays it.
   */
  COMPUTER(4),

  /**
   * The human with the computer's help (COMPUTER ASSIST).
   */
  COMPUTER_ASSIST(0x12);

  /**
   * The value in the player record.
   */
  private final int code;

  Control(int code) {
    this.code = code;
  }

  /**
   * The control with this code, NONE for any other.
   */
  static Control of(int code) {
    for (final Control control : values()) {
      if (control.code == code) {
        return control;
      }
    }
    return NONE;
  }

  public int getCode() {
    return code;
  }
}
