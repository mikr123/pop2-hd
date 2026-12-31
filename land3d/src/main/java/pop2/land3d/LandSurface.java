package pop2.land3d;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiPredicate;
import java.util.function.IntBinaryOperator;
import pop2.gfx.LandLook;
import pop2.logic.Position;

/**
 * The land as it is shown: the height of every corner point on its way to the height the game logic gives it, and how
 * much fresh sand lies there. The sea has a floor that sinks away from the land and, faster, from basalt in the sea.
 *
 * <p>Between the corner points the surface is a monotone cubic interpolation: flat land stays exactly flat, an even
 * slope stays even, and only the edges between them become round. Roughness then makes it look natural.
 */
final class LandSurface {

  /**
   * One level in lengths of a cell. Seen from SceneCamera's angle this gives the original's proportions: a cell is
   * drawn 64 x 32 points big and a level 16 points high.
   */
  static final float LEVEL_HEIGHT = (float) (Math.sqrt(2) / 4 / Math.cos(SceneCamera.ELEVATION));

  /**
   * The sea floor next to land; the water is at height 0.
   */
  private static final float SHALLOW_FLOOR = -0.15f;

  private static final float FLOOR_DROP_PER_CELL = 0.17f;
  private static final float FLOOR_DROP_PER_CELL_FROM_REEF = 0.26f;

  /**
   * So many cells from the land the floor stops sinking.
   */
  private static final int DEEP_SEA_DISTANCE = 6;

  private static final int POINTS = Position.MAP_CELLS + 1;

  private static final float MOVE_SECONDS = 0.45f;

  /**
   * Where a piece of land changes, its middle moves first; the rest follows later by this much for each cell of
   * distance.
   */
  private static final float DELAY_PER_CELL = 0.05f;

  private static final float LONGEST_DELAY = 0.3f;

  /**
   * When more corners than this change at once, nothing moves.
   */
  private static final int MOST_MOVING = 1500;

  /**
   * How far to both sides of a place its slope is measured, in cells.
   */
  private static final float GRADIENT_STEP = 0.1f;

  /**
   * How far it is from an edge to the middle between two of them, in layers.
   */
  private static final float MIDDLE_OF_LAYER = 0.5f;

  /**
   * The ends of a movement are not farther apart than this where the ground rests.
   */
  private static final float RESTING = 1e-4f;

  private static final float SAND_LIES_SECONDS = 0.5f;
  private static final float SAND_FADES_SECONDS = 5;

  /**
   * A time in the movement of the ground: the present one, or that end where it is lower or higher.
   */
  enum Phase {

    NOW,
    LOWER,
    UPPER
  }

  private final Corner[][] corners = new Corner[POINTS][POINTS];
  private final Roughness roughness = new Roughness();
  private final VolcanicGround volcanic;
  private LandLook look = LandLook.NATURAL;
  private Layers layers = new Layers(look);
  private boolean underway;

  /**
   * reefs: for each cell whether it is basalt in the sea.
   */
  LandSurface(IntBinaryOperator levels, boolean[] reefs, VolcanicGround volcanic) {
    this.volcanic = volcanic;
    final float[][] floor = findFloor(levels, reefs);
    for (int y = 0; y < POINTS; y++) {
      for (int x = 0; x < POINTS; x++) {
        final int level = levels.applyAsInt(x, y);
        corners[y][x] = new Corner(level, level > 0 ? toHeight(level) : floor[y][x]);
      }
    }
  }

  /**
   * The height of a level of land (above 0).
   */
  static float toHeight(int level) {
    return level * LEVEL_HEIGHT;
  }

  /**
   * The height of the sea floor at every corner point (of no use on land).
   */
  private static float[][] findFloor(IntBinaryOperator levels, boolean[] reefs) {
    final int[][] fromLand = measureDistances((x, y) -> levels.applyAsInt(x, y) > 0);
    final int[][] fromReef = measureDistances((x, y) -> isAtReef(reefs, x, y));
    final float[][] floor = new float[POINTS][POINTS];
    for (int y = 0; y < POINTS; y++) {
      for (int x = 0; x < POINTS; x++) {
        final float besideLand = SHALLOW_FLOOR - (fromLand[y][x] - 1) * FLOOR_DROP_PER_CELL;
        final float besideReef = SHALLOW_FLOOR - fromReef[y][x] * FLOOR_DROP_PER_CELL_FROM_REEF;
        floor[y][x] = Math.max(besideLand, besideReef);
      }
    }
    return floor;
  }

  private static boolean isAtReef(boolean[] reefs, int x, int y) {
    for (int cellY = Math.max(0, y - 1); cellY <= Math.min(Position.MAP_CELLS - 1, y); cellY++) {
      for (int cellX = Math.max(0, x - 1); cellX <= Math.min(Position.MAP_CELLS - 1, x); cellX++) {
        if (reefs[cellY * Position.MAP_CELLS + cellX]) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * How many cells every corner point is away from the nearest one that is a start, at most DEEP_SEA_DISTANCE.
   */
  private static int[][] measureDistances(BiPredicate<Integer, Integer> isStart) {
    final int[][] distances = new int[POINTS][POINTS];
    for (int y = 0; y < POINTS; y++) {
      for (int x = 0; x < POINTS; x++) {
        distances[y][x] = isStart.test(x, y) ? 0 : DEEP_SEA_DISTANCE;
      }
    }
    for (int distance = 1; distance < DEEP_SEA_DISTANCE; distance++) {
      for (int y = 0; y < POINTS; y++) {
        for (int x = 0; x < POINTS; x++) {
          if (distances[y][x] > distance && isNextTo(distances, x, y, distance - 1)) {
            distances[y][x] = distance;
          }
        }
      }
    }
    return distances;
  }

  private static boolean isNextTo(int[][] distances, int x, int y, int distance) {
    return distances[clampToPoints(y - 1)][x] == distance
        || distances[clampToPoints(y + 1)][x] == distance
        || distances[y][clampToPoints(x - 1)] == distance
        || distances[y][clampToPoints(x + 1)] == distance;
  }

  /**
   * Lets every corner whose level changed move to its new height, and the sea floor around them. Returns false when the
   * land is there at once: another map, or too much of it changed.
   */
  boolean moveTo(IntBinaryOperator levels, boolean[] reefs, boolean isOtherMap) {
    final float[][] delays = new float[POINTS][POINTS];
    final boolean moving = !isOtherMap && findDelays(levels, delays) <= MOST_MOVING;
    final float[][] floor = findFloor(levels, reefs);
    for (int y = 0; y < POINTS; y++) {
      for (int x = 0; x < POINTS; x++) {
        final int level = levels.applyAsInt(x, y);
        final float height = level > 0 ? toHeight(level) : floor[y][x];
        if (moving) {
          corners[y][x].startMove(level, height, delays[y][x]);
        } else {
          corners[y][x] = new Corner(level, height);
        }
      }
    }
    return moving;
  }

  /**
   * For every corner whose level changes, how long it waits: by its distance from the middle of the changed piece it
   * belongs to. Returns how many corners change.
   */
  private int findDelays(IntBinaryOperator levels, float[][] delays) {
    final boolean[][] found = new boolean[POINTS][POINTS];
    int count = 0;
    for (int y = 0; y < POINTS; y++) {
      for (int x = 0; x < POINTS; x++) {
        if (!found[y][x] && levels.applyAsInt(x, y) != corners[y][x].getLevel()) {
          final List<int[]> piece = collectPiece(levels, found, x, y);
          count += piece.size();
          setDelays(piece, delays);
        }
      }
    }
    return count;
  }

  /**
   * The changed corners (x, y) that are neighbours of each other, beginning with one of them.
   */
  private List<int[]> collectPiece(IntBinaryOperator levels, boolean[][] found, int startX, int startY) {
    final List<int[]> piece = new ArrayList<>();
    found[startY][startX] = true;
    piece.add(new int[] {startX, startY});
    for (int index = 0; index < piece.size(); index++) {
      final int[] corner = piece.get(index);
      for (int y = clampToPoints(corner[1] - 1); y <= clampToPoints(corner[1] + 1); y++) {
        for (int x = clampToPoints(corner[0] - 1); x <= clampToPoints(corner[0] + 1); x++) {
          if (!found[y][x] && levels.applyAsInt(x, y) != corners[y][x].getLevel()) {
            found[y][x] = true;
            piece.add(new int[] {x, y});
          }
        }
      }
    }
    return piece;
  }

  private static void setDelays(List<int[]> piece, float[][] delays) {
    CornerArea area = new CornerArea(piece.get(0)[0], piece.get(0)[1], piece.get(0)[0], piece.get(0)[1]);
    for (final int[] corner : piece) {
      area = area.including(corner[0], corner[1]);
    }
    final float middleX = (area.left() + area.right()) / 2f;
    final float middleY = (area.top() + area.bottom()) / 2f;
    for (final int[] corner : piece) {
      final float distance = Math.max(Math.abs(corner[0] - middleX), Math.abs(corner[1] - middleY));
      delays[corner[1]][corner[0]] = Math.min(LONGEST_DELAY, distance * DELAY_PER_CELL);
    }
  }

  /**
   * Moves the land on; returns the area whose look changed, or null.
   */
  CornerArea update(float seconds) {
    CornerArea changed = null;
    underway = false;
    for (int y = 0; y < POINTS; y++) {
      for (int x = 0; x < POINTS; x++) {
        if (corners[y][x].update(seconds)) {
          changed = changed == null ? new CornerArea(x, y, x, y) : changed.including(x, y);
        }
        underway |= corners[y][x].isUnderway();
      }
    }
    return changed;
  }

  /**
   * Whether the last update gave this corner point another height.
   */
  boolean isMoved(int x, int y) {
    return corners[y][x].isMoved();
  }

  /**
   * Whether the last update changed how much fresh sand lies at this corner point.
   */
  boolean isSandChanged(int x, int y) {
    return corners[y][x].isSandChanged();
  }

  /**
   * Whether sand runs at this corner point now.
   */
  boolean isPouring(int x, int y) {
    return corners[y][x].isPouring();
  }

  LandLook getLook() {
    return look;
  }

  void setLook(LandLook look) {
    this.look = look;
    layers = new Layers(look);
  }

  /**
   * Whether the land consists of level layers.
   */
  boolean isLayered() {
    return look.isLayered();
  }

  Layers getLayers() {
    return layers;
  }

  /**
   * How high the ground is that something stands on; beyond the edge of the map that of the edge.
   */
  float getHeight(float x, float z) {
    final float height = getShapeHeight(x, z);
    return isLayered() ? getLayeredHeight(x, z, height) : height;
  }

  private float getLayeredHeight(float x, float z, float height) {
    if (!underway) {
      return layers.toGround(height);
    }
    final float lower = getShapeHeight(x, z, Phase.LOWER);
    final float upper = getShapeHeight(x, z, Phase.UPPER);
    return Blend.mix(layers.toGround(lower), layers.toGround(upper), getShareRisen(lower, height, upper));
  }

  /**
   * How far the ground has come from the lower to the upper end of its movement, 0 to 1; 1 where it rests.
   */
  static float getShareRisen(float lower, float height, float upper) {
    // (between the corner points the height may leave the two ends a little)
    return upper - lower < RESTING ? 1 : FastMath.clamp((height - lower) / (upper - lower), 0, 1);
  }

  /**
   * Whether any corner point is on its way to another height.
   */
  boolean isUnderway() {
    return underway;
  }

  /**
   * The place on the ground next to this one that has so much room (in cells) to the nearest edge of a layer: up or
   * down the slope, whichever is closer. Where the edges are closer together it is the middle between them.
   */
  Vector3f keepOffEdge(float x, float z, float room) {
    final float height = getHeight(x, z);
    if (isLayered() && height > 0) {
      final float riseX = getLayersOfRise(x, z, GRADIENT_STEP, 0);
      final float riseZ = getLayersOfRise(x, z, 0, GRADIENT_STEP);
      final float rise = (float) Math.sqrt(riseX * riseX + riseZ * riseZ);
      final float above = layers.getHeightAboveEdge(getShapeHeight(x, z));
      final float missing = Math.min(MIDDLE_OF_LAYER, room * rise) - Math.abs(above);
      if (missing > 0) {
        final float way = Math.copySign(missing, above) / (rise * rise);
        final float newX = x + way * riseX;
        final float newZ = z + way * riseZ;
        return new Vector3f(newX, getHeight(newX, newZ), newZ);
      }
    }
    return new Vector3f(x, height, z);
  }

  /**
   * How many layers the shape rises per cell in the direction of a step.
   */
  private float getLayersOfRise(float x, float z, float stepX, float stepZ) {
    return (layers.toLayers(getShapeHeight(x + stepX, z + stepZ))
            - layers.toLayers(getShapeHeight(x - stepX, z - stepZ)))
        / (2 * (stepX + stepZ));
  }

  /**
   * How much higher the ground is ahead of a place than behind it, by the same way each. Layers are level.
   */
  float getRise(float x, float z, float wayX, float wayZ) {
    return isLayered() ? 0 : getHeight(x + wayX, z + wayZ) - getHeight(x - wayX, z - wayZ);
  }

  /**
   * The height of the land before it is cut into layers, if it is.
   */
  float getShapeHeight(float x, float z) {
    return getShapeHeight(x, z, Phase.NOW);
  }

  /**
   * The same at the present time, or at one end of the movement that goes on there.
   */
  private float getShapeHeight(float x, float z, Phase phase) {
    return getShapeHeight(findPlace(x, z), phase);
  }

  CrookedPlace findPlace(float x, float z) {
    final float mapX = clampToMap(x);
    final float mapZ = clampToMap(z);
    return new CrookedPlace(
        mapX,
        mapZ,
        clampToMap(mapX + roughness.getShiftX(mapX, mapZ)),
        clampToMap(mapZ + roughness.getShiftZ(mapX, mapZ)),
        roughness.getBump(mapX, mapZ));
  }

  float getShapeHeight(CrookedPlace place, Phase phase) {
    final int cellX = Math.min((int) place.fromX(), Position.MAP_CELLS - 1);
    final int cellZ = Math.min((int) place.fromZ(), Position.MAP_CELLS - 1);
    final float partX = place.fromX() - cellX;
    final float even =
        interpolate(
                getRowHeight(cellX, cellZ - 1, partX, phase),
                getRowHeight(cellX, cellZ, partX, phase),
                getRowHeight(cellX, cellZ + 1, partX, phase),
                getRowHeight(cellX, cellZ + 2, partX, phase),
                place.fromZ() - cellZ)
            + place.bump();
    final float height = volcanic.getHeight(place.x(), place.z(), even);
    return isLayered() ? Layers.toShape(height, volcanic.getRock(place.x(), place.z())) : height;
  }

  /**
   * How steep a cell is: 0 when it is level, 1 when its corners differ by a level or more or lie in the sea.
   */
  float getSlope(int cellX, int cellZ) {
    float lowest = Float.MAX_VALUE;
    float highest = 0;
    for (int z = clampToPoints(cellZ); z <= clampToPoints(cellZ + 1); z++) {
      for (int x = clampToPoints(cellX); x <= clampToPoints(cellX + 1); x++) {
        lowest = Math.min(lowest, corners[z][x].getHeight());
        highest = Math.max(highest, corners[z][x].getHeight());
      }
    }
    return lowest < 0 ? 1 : Math.min(1, (highest - lowest) / LEVEL_HEIGHT);
  }

  /**
   * How much fresh sand lies at a place, 0 to 1.
   */
  float getSand(float x, float z) {
    final int cellX = Math.min((int) x, Position.MAP_CELLS - 1);
    final int cellZ = Math.min((int) z, Position.MAP_CELLS - 1);
    final float partX = x - cellX;
    final float partZ = z - cellZ;
    final float back = Blend.mix(corners[cellZ][cellX].getSand(), corners[cellZ][cellX + 1].getSand(), partX);
    final float front = Blend.mix(corners[cellZ + 1][cellX].getSand(), corners[cellZ + 1][cellX + 1].getSand(), partX);
    return Blend.mix(back, front, partZ);
  }

  private float getRowHeight(int cellX, int row, float part, Phase phase) {
    final Corner[] line = corners[clampToPoints(row)];
    return interpolate(
        line[clampToPoints(cellX - 1)].getHeight(phase),
        line[cellX].getHeight(phase),
        line[cellX + 1].getHeight(phase),
        line[clampToPoints(cellX + 2)].getHeight(phase),
        part);
  }

  /**
   * Between `from` and `to` (cubic Hermite); the slopes are chosen so that the curve never leaves the two heights.
   */
  private static float interpolate(float before, float from, float to, float after, float part) {
    final float rise = to - from;
    final float slopeFrom = getMonotoneSlope(from - before, rise);
    final float slopeTo = getMonotoneSlope(rise, after - to);
    final float square = part * part;
    final float cube = square * part;
    return from + rise * (3 * square - 2 * cube) + slopeFrom * (cube - 2 * square + part) + slopeTo * (cube - square);
  }

  private static float getMonotoneSlope(float riseBefore, float riseAfter) {
    final float product = riseBefore * riseAfter;
    return product <= 0 ? 0 : 2 * product / (riseBefore + riseAfter);
  }

  private static float clampToMap(float place) {
    return Math.max(0, Math.min(Position.MAP_CELLS, place));
  }

  private static int clampToPoints(int point) {
    return Math.max(0, Math.min(POINTS - 1, point));
  }

  /**
   * One corner point of the land.
   */
  private static final class Corner {

    private int level;
    private float height;
    private float start;
    private float target;

    /**
     * Seconds since the movement began; negative while the corner still waits.
     */
    private float time = MOVE_SECONDS;

    /**
     * Whether the movement changes the level: then sand runs. The sea floor follows without any.
     */
    private boolean levelChanging;

    private float sand;

    /**
     * Seconds since the sand came to rest.
     */
    private float sandRest;

    /**
     * What the last update changed.
     */
    private boolean moved;

    private boolean sandChanged;

    Corner(int level, float height) {
      this.level = level;
      this.height = height;
      start = height;
      target = height;
    }

    void startMove(int newLevel, float newTarget, float delay) {
      if (newTarget == target) {
        return;
      }
      start = height;
      target = newTarget;
      time = -delay;
      levelChanging = newLevel != level;
      level = newLevel;
    }

    private boolean isPouring() {
      return levelChanging && time > 0 && time < MOVE_SECONDS;
    }

    /**
     * Returns whether the corner looks different now.
     */
    boolean update(float seconds) {
      moved = false;
      sandChanged = false;
      if (time >= MOVE_SECONDS && sand == 0) {
        return false;
      }
      final boolean arrived = time >= MOVE_SECONDS;
      final float sandBefore = sand;
      time += seconds;
      if (time > 0 && !arrived) {
        moved = true;
        final float left = 1 - Math.min(1, time / MOVE_SECONDS);
        height = left == 0 ? target : Blend.mix(target, start, left * left * (3 - 2 * left));
      }
      if (isPouring()) {
        sand = Math.max(sand, Math.min(1, 4 * time / MOVE_SECONDS));
        sandRest = 0;
      } else {
        sandRest += seconds;
        if (sandRest > SAND_LIES_SECONDS) {
          sand = Math.max(0, sand - seconds / SAND_FADES_SECONDS);
        }
      }
      sandChanged = sand != sandBefore;
      return moved || sandChanged;
    }

    private int getLevel() {
      return level;
    }

    private float getHeight() {
      return height;
    }

    private float getHeight(Phase phase) {
      if (!isUnderway()) {
        return height;
      }
      return switch (phase) {
        case NOW -> height;
        case LOWER -> Math.min(start, target);
        case UPPER -> Math.max(start, target);
      };
    }

    private boolean isUnderway() {
      return time < MOVE_SECONDS;
    }

    private float getSand() {
      return sand;
    }

    private boolean isMoved() {
      return moved;
    }

    private boolean isSandChanged() {
      return sandChanged;
    }
  }
}
