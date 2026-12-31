package pop2.land3d;

import com.jme3.math.Vector2f;
import java.util.ArrayList;
import java.util.List;
import pop2.gfx.LandScene;
import pop2.logic.Position;

/**
 * Finds the craters of the volcanoes from the ground of the cells: the game does not know them.
 */
final class CraterSearch {

  private static final int CELLS = Position.MAP_CELLS;

  /**
   * So many cells of lava together are a crater; fewer are only pools.
   */
  private static final int SMALLEST_CRATER = 2;

  private static final float SAME_CRATER_DISTANCE = 2.5f;

  private final GroundMap grounds;

  CraterSearch(GroundMap grounds) {
    this.grounds = grounds;
  }

  /**
   * The craters there are now. One that lost its lava or a part of it stays the middle of its mountain.
   */
  List<Crater> findCraters(List<Crater> known) {
    final List<Crater> found = new ArrayList<>();
    final List<Vector2f> open = findLavaMiddles();
    for (final Crater crater : known) {
      if (crater.guessed() && open.stream().anyMatch(middle -> crater.isOnMountain(middle))) {
        continue;
      }
      final boolean isOpen = open.removeIf(middle -> middle.distance(crater.middle()) < SAME_CRATER_DISTANCE);
      if (isOpen || isOnRock(crater.middle())) {
        found.add(crater.withOpen(isOpen));
      }
    }
    open.forEach(middle -> found.add(Crater.atLava(middle)));
    return found;
  }

  /**
   * The tops of the mountains whose craters are not known: the view was off when they erupted, or no crater opened.
   */
  List<Vector2f> findUnseenMountains(List<Crater> known, int[] heights) {
    return grounds.findConnected(Ground.ROCK).stream()
        .map(cells -> findTop(cells, heights))
        .filter(top -> isOnRock(top) && known.stream().noneMatch(crater -> crater.isOnMountain(top)))
        .toList();
  }

  /**
   * The middle of the highest corners of these cells.
   */
  private static Vector2f findTop(List<Integer> cells, int[] heights) {
    final Vector2f sum = new Vector2f();
    int highest = 0;
    int count = 0;
    for (final int cell : cells) {
      for (int corner = 0; corner < 4; corner++) {
        final int x = cell % CELLS + corner % 2;
        final int y = cell / CELLS + corner / 2;
        final int height = heights[y * LandScene.MAP_POINTS + x];
        if (height > highest) {
          highest = height;
          count = 0;
          sum.zero();
        }
        if (height == highest) {
          count++;
          sum.addLocal(x, y);
        }
      }
    }
    return sum.divideLocal(count);
  }

  private boolean isOnRock(Vector2f middle) {
    int rocks = 0;
    for (int y = (int) middle.y - 2; y <= (int) middle.y + 1; y++) {
      for (int x = (int) middle.x - 2; x <= (int) middle.x + 1; x++) {
        rocks += grounds.count(x, y, Ground.ROCK);
      }
    }
    return rocks >= 8;
  }

  private List<Vector2f> findLavaMiddles() {
    final List<Vector2f> found = new ArrayList<>();
    for (final List<Integer> cells : grounds.findConnected(Ground.LAVA)) {
      if (cells.size() >= SMALLEST_CRATER) {
        final Vector2f sum = new Vector2f();
        cells.forEach(cell -> sum.addLocal(cell % CELLS + 0.5f, cell / CELLS + 0.5f));
        found.add(sum.divideLocal(cells.size()));
      }
    }
    return found;
  }
}
