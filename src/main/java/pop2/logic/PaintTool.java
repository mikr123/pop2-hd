package pop2.logic;

/**
 * The tools on the palette of the paint mode: which command a left click sends and which picture hangs at the mouse.
 * The number of the chosen tool is at 0xB340 (0: none); the original's tables are 01BA:2D20 and 01BA:2D0A.
 */
public enum PaintTool {

  BLUE_WALKER(2, Command.PAINT_BLUE_WALKER, Sequence.PAINT_BLUE_MAN),
  RED_WALKER(4, Command.PAINT_RED_WALKER, Sequence.PAINT_RED_MAN),
  TREE(6, Command.PLANT_TREE, Sequence.PAINT_TREE),
  ROCK(8, Command.PAINT_ROCK, Sequence.PAINT_ROCK);

  /**
   * The value of 0xB340.
   */
  private final int code;

  private final Command command;
  private final int sequence;

  PaintTool(int code, Command command, int sequence) {
    this.code = code;
    this.command = command;
    this.sequence = sequence;
  }

  /**
   * The tool with this value of 0xB340, or null (none, or a value no tool has).
   */
  public static PaintTool of(int code) {
    for (final PaintTool tool : values()) {
      if (tool.code == code) {
        return tool;
      }
    }
    return null;
  }

  /**
   * The command the left click sends.
   */
  public Command getCommand() {
    return command;
  }

  /**
   * The sequence shown at the mouse.
   */
  public int getSequence() {
    return sequence;
  }

  int getCode() {
    return code;
  }
}
