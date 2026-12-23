package pop2.logic;

/**
 * What became of a command: whether it worked and how much mana was paid for it.
 *
 * @param isDone whether the command changed something
 * @param paid the mana paid
 */
public record CommandResult(boolean isDone, long paid) {

  /**
   * A command that did nothing and cost nothing.
   */
  static final CommandResult NOTHING = new CommandResult(false, 0);
}
