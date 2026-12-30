package pop2.land3d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import pop2.logic.Position;

/**
 * The ground of every cell.
 */
final class GroundMap {

  private static final int CELLS = Position.MAP_CELLS;

  private final Ground[] grounds = new Ground[CELLS * CELLS];

  GroundMap() {
    Arrays.fill(grounds, Ground.ORDINARY);
  }

  int getSize() {
    return grounds.length;
  }

  Ground get(int cell) {
    return grounds[cell];
  }

  void set(int cell, Ground ground) {
    grounds[cell] = ground;
  }

  /**
   * 1 if the ground there is of the kind, else 0; every rock counts as rock. Beyond the edge of the map it is as there.
   */
  int count(int column, int row, Ground kind) {
    final Ground ground = grounds[MapCells.clamp(row) * CELLS + MapCells.clamp(column)];
    final boolean counts = kind == Ground.ROCK ? ground.compareTo(Ground.ROCK) >= 0 : ground == kind;
    return counts ? 1 : 0;
  }

  /**
   * The cells with this ground, those side by side together.
   */
  List<List<Integer>> findConnected(Ground ground) {
    final List<List<Integer>> found = new ArrayList<>();
    final boolean[] seen = new boolean[grounds.length];
    for (int start = 0; start < grounds.length; start++) {
      if (grounds[start] == ground && !seen[start]) {
        final List<Integer> cells = new ArrayList<>(List.of(start));
        seen[start] = true;
        for (int index = 0; index < cells.size(); index++) {
          final int x = cells.get(index) % CELLS;
          final int y = cells.get(index) / CELLS;
          for (int turns = 0; turns < 4; turns++) {
            final int nextX = x + (1 - turns) % 2;
            final int nextY = y + (2 - turns) % 2;
            final int next = nextY * CELLS + nextX;
            if (MapCells.isInMap(nextX, nextY) && grounds[next] == ground && !seen[next]) {
              seen[next] = true;
              cells.add(next);
            }
          }
        }
        found.add(cells);
      }
    }
    return found;
  }
}
