package pop2.land3d;

import com.jme3.math.FastMath;
import java.util.Arrays;
import pop2.gfx.LandScene;
import pop2.logic.Position;

/**
 * Bridges and banks of basalt in the sea: their shape, and when each cell of them came into being. In the game a cell
 * of basalt touches the land in the next cell; here the coast is crooked and may lie farther away, so the rock reaches
 * into the cells of the coast beside it.
 */
final class Reefs {

  private static final int CELLS = Position.MAP_CELLS;

  /**
   * How much narrower the rock is at the middle of a cell of the coast.
   */
  private static final float TAPERING = 0.22f;

  private static final float LONG_AGO = -1000;

  private final boolean[] reef = new boolean[CELLS * CELLS];
  private final boolean[] coast = new boolean[CELLS * CELLS];
  private final float[] births = new float[CELLS * CELLS];
  private float time;
  private int changes;

  void advance(float seconds) {
    time += seconds;
  }

  /**
   * The seconds since the start, as in getBirth.
   */
  float getTime() {
    return time;
  }

  /**
   * Another number after each change.
   */
  int getChanges() {
    return changes;
  }

  /**
   * Takes over a cell; returns whether the rock has another shape now.
   */
  boolean set(LandScene scene, int cell, boolean isReef) {
    final int tile = scene.tiles()[cell];
    final boolean isCoast = !isReef && tile != 0 && !Whirlpools.isDrawn(tile);
    final boolean changed = isReef != reef[cell] || isCoast != coast[cell] && isBesideReef(cell);
    if (isReef && !reef[cell]) {
      births[cell] = time;
    }
    reef[cell] = isReef;
    coast[cell] = isCoast;
    changes += changed ? 1 : 0;
    return changed;
  }

  /**
   * The map as a whole is another one: all its rock is old.
   */
  void forgetBirths() {
    Arrays.fill(births, LONG_AGO);
    changes++;
  }

  private boolean isBesideReef(int cell) {
    final int x = cell % CELLS;
    final int y = cell / CELLS;
    return isReef(x - 1, y) || isReef(x + 1, y) || isReef(x, y - 1) || isReef(x, y + 1);
  }

  boolean isReef(int x, int y) {
    return MapCells.isInMap(x, y) && reef[y * CELLS + x];
  }

  private boolean isCoast(int x, int y) {
    return MapCells.isInMap(x, y) && coast[y * CELLS + x];
  }

  private boolean isSolid(int x, int y) {
    return isReef(x, y) || isCoast(x, y);
  }

  boolean isOpenSea(int x, int y) {
    return MapCells.isInMap(x, y) && !isSolid(x, y);
  }

  /**
   * When the cell of basalt nearest to a place came into being.
   */
  float getBirth(float x, float z) {
    float birth = LONG_AGO;
    float nearest = Float.MAX_VALUE;
    for (int cellY = (int) z - 1; cellY <= (int) z + 1; cellY++) {
      for (int cellX = (int) x - 1; cellX <= (int) x + 1; cellX++) {
        final float away = FastMath.sqr(cellX + 0.5f - x) + FastMath.sqr(cellY + 0.5f - z);
        if (isReef(cellX, cellY) && away < nearest) {
          nearest = away;
          birth = births[cellY * CELLS + cellX];
        }
      }
    }
    return birth;
  }

  /**
   * How far a place is from the middle line of the rock, in cells; a large number far from any.
   */
  float getDistance(float x, float z) {
    float distance = Float.MAX_VALUE;
    for (int cellY = (int) z - 1; cellY <= (int) z + 1; cellY++) {
      for (int cellX = (int) x - 1; cellX <= (int) x + 1; cellX++) {
        if (isReef(cellX, cellY)) {
          distance = Math.min(distance, getDistance(cellX, cellY, x - cellX - 0.5f, z - cellY - 0.5f));
        }
      }
    }
    return distance;
  }

  /**
   * How much of the ground around a place is coast, 0 to 1.
   */
  float getCoastShare(float x, float z) {
    final int column = (int) Math.floor(x - 0.5f);
    final int row = (int) Math.floor(z - 0.5f);
    final float partX = x - 0.5f - column;
    final float partZ = z - 0.5f - row;
    return (1 - partZ) * ((isCoast(column, row) ? 1 - partX : 0) + (isCoast(column + 1, row) ? partX : 0))
        + partZ * ((isCoast(column, row + 1) ? 1 - partX : 0) + (isCoast(column + 1, row + 1) ? partX : 0));
  }

  /**
   * The distance from a cell and its ways to its neighbours, given the way from its middle.
   */
  private float getDistance(int cellX, int cellY, float fromX, float fromZ) {
    final int stepX = fromX < 0 ? -1 : 1;
    final int stepY = fromZ < 0 ? -1 : 1;
    final float alongX = Math.abs(fromX);
    final float alongZ = Math.abs(fromZ);
    if (alongX < 1
        && alongZ < 1
        && isReef(cellX + stepX, cellY)
        && isReef(cellX, cellY + stepY)
        && isReef(cellX + stepX, cellY + stepY)) {
      return 0;
    }
    if (alongX < 1 && alongZ < 1 && isSolid(cellX + stepX, cellY) && isSolid(cellX, cellY + stepY)) {
      return TAPERING * Math.max(alongX, alongZ); // (no pools in a corner of the coast)
    }
    return Math.min(
        getDistanceToWay(alongX, alongZ, isReef(cellX + stepX, cellY), isCoast(cellX + stepX, cellY)),
        getDistanceToWay(alongZ, alongX, isReef(cellX, cellY + stepY), isCoast(cellX, cellY + stepY)));
  }

  private static float getDistanceToWay(float along, float aside, boolean toReef, boolean toCoast) {
    final float part = toReef || toCoast ? Math.min(1, along) : 0;
    return FastMath.sqrt(FastMath.sqr(along - part) + aside * aside) + (toCoast ? TAPERING * part : 0);
  }

  /**
   * The cells of basalt in a scene, as VolcanicGround sees them.
   */
  static boolean[] find(LandScene scene) {
    final boolean[] found = new boolean[CELLS * CELLS];
    for (int cell = 0; cell < found.length; cell++) {
      found[cell] = VolcanicGround.isReef(scene, cell);
    }
    return found;
  }
}
