package pop2.logic;

/**
 * When a command has to be paid for: always, only when it worked, or never.
 */
public enum Billing {

  /**
   * Paid only when the command changed something.
   */
  SUCCESS,
  /**
   * Paid on every call.
   */
  ALWAYS,
  /**
   * Never paid.
   */
  FREE
}
