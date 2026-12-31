package pop2.land3d;

import pop2.logic.Position;

/**
 * The heights of one piece of the land and a little around it, on a grid of steps.
 */
final class PieceShape {

  static final int CELLS = 8;
  static final int STEPS_PER_CELL = 8;
  static final int STEPS = CELLS * STEPS_PER_CELL;

  /**
   * How far around a point the land may take light from it, in steps.
   */
  private static final int SHADE_STEPS = 4;

  private static final int SIDE = STEPS + 1 + 2 * SHADE_STEPS;

  private static final float SHADE_PER_HEIGHT = 2.2f;

  private final LandSurface surface;
  private final CornerArea area;

  /**
   * Kept, as finding them takes longer than the heights themselves.
   */
  private final CrookedPlace[][] places = new CrookedPlace[SIDE][SIDE];

  private final float[][] heights = createGrid();

  /**
   * The lower and the upper end of the movement that goes on; where the land rests the heights themselves.
   */
  private final float[][] lower = createGrid();

  private final float[][] upper = createGrid();

  PieceShape(LandSurface surface, CornerArea area) {
    this.surface = surface;
    this.area = area;
    for (int row = 0; row < SIDE; row++) {
      for (int column = 0; column < SIDE; column++) {
        places[row][column] = surface.findPlace(toX(column - SHADE_STEPS), toZ(row - SHADE_STEPS));
      }
    }
  }

  private static float[][] createGrid() {
    return new float[SIDE][SIDE];
  }

  CornerArea getArea() {
    return area;
  }

  Layers getLayers() {
    return surface.getLayers();
  }

  void calculate() {
    fill(heights, LandSurface.Phase.NOW);
  }

  /**
   * Also calculates between which heights the land moves; after calculate.
   */
  void calculateMovement() {
    if (surface.isUnderway()) {
      fill(lower, LandSurface.Phase.LOWER);
      fill(upper, LandSurface.Phase.UPPER);
    } else {
      for (int row = 0; row < SIDE; row++) {
        System.arraycopy(heights[row], 0, lower[row], 0, SIDE);
        System.arraycopy(heights[row], 0, upper[row], 0, SIDE);
      }
    }
  }

  private void fill(float[][] grid, LandSurface.Phase phase) {
    for (int row = 0; row < SIDE; row++) {
      for (int column = 0; column < SIDE; column++) {
        grid[row][column] = surface.getShapeHeight(places[row][column], phase);
      }
    }
  }

  /**
   * Whether the sea can be seen on it: some of its ground lies below the water, or it is at the side of the board.
   */
  boolean isWet() {
    if (isAtRightEdge() || isAtLowerEdge()) {
      return true;
    }
    for (final float[] row : heights) {
      for (final float height : row) {
        if (height < 0) {
          return true;
        }
      }
    }
    return false;
  }

  boolean isAtRightEdge() {
    return area.right() == Position.MAP_CELLS;
  }

  boolean isAtLowerEdge() {
    return area.bottom() == Position.MAP_CELLS;
  }

  float getHeight(int stepX, int stepZ) {
    return heights[stepZ + SHADE_STEPS][stepX + SHADE_STEPS];
  }

  float getLower(int stepX, int stepZ) {
    return lower[stepZ + SHADE_STEPS][stepX + SHADE_STEPS];
  }

  float getUpper(int stepX, int stepZ) {
    return upper[stepZ + SHADE_STEPS][stepX + SHADE_STEPS];
  }

  /**
   * How steep a cell is (0 to 1); counted from the piece's first one.
   */
  float getSlope(int column, int row) {
    return surface.getSlope(area.left() + column, area.top() + row);
  }

  float getSand(int stepX, int stepZ) {
    return surface.getSand(toX(stepX), toZ(stepZ));
  }

  /**
   * Less than 1 where the land around lies higher.
   */
  float getSkyLight(int stepX, int stepZ) {
    final float around =
        (getHeight(stepX - SHADE_STEPS, stepZ)
                + getHeight(stepX + SHADE_STEPS, stepZ)
                + getHeight(stepX, stepZ - SHADE_STEPS)
                + getHeight(stepX, stepZ + SHADE_STEPS))
            / 4;
    return Math.max(0, 1 - SHADE_PER_HEIGHT * Math.max(0, around - getHeight(stepX, stepZ)));
  }

  float toX(int step) {
    return area.left() + (float) step / STEPS_PER_CELL;
  }

  float toZ(int step) {
    return area.top() + (float) step / STEPS_PER_CELL;
  }
}
