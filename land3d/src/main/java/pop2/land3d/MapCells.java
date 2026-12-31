package pop2.land3d;

import pop2.logic.Position;

/**
 * Which cells there are on the map.
 */
final class MapCells {

  private MapCells() {
  }

  static boolean isInMap(int x, int y) {
    return x >= 0 && y >= 0 && x < Position.MAP_CELLS && y < Position.MAP_CELLS;
  }

  /**
   * The column or row itself, or the nearest one on the map.
   */
  static int clamp(int cell) {
    return Math.max(0, Math.min(Position.MAP_CELLS - 1, cell));
  }
}
