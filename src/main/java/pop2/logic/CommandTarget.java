package pop2.logic;

/**
 * The x of a command whose effect also has a direction: earthquake, basalt and wind. The original has only one byte for
 * both and puts them together as column + 64 * direction.
 */
final class CommandTarget {

  private static final int DIRECTIONS = 4;

  private CommandTarget() {
  }

  static int withDirection(int column, int direction) {
    return column % Position.MAP_CELLS + Position.MAP_CELLS * (direction % DIRECTIONS);
  }

  /**
   * The column of the map, 0 to 63.
   */
  static int getColumn(int commandX) {
    return commandX % Position.MAP_CELLS;
  }

  /**
   * The direction, 0 to 3: an index into the directions of the effect.
   */
  static int getDirection(int commandX) {
    return commandX / Position.MAP_CELLS % DIRECTIONS;
  }
}
