package pop2.logic;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The land of the map and the rules for changing it: how high every corner point is, what happens to its neighbours
 * when it is raised or lowered, and how many points that would change (the price a deity pays).
 *
 * <p>The land: corner heights, raising and lowering a corner point like the original (raise 01BA:2FB4, lower 01BA:33E7,
 * height of a point 01BA:3F85) and the dry run before a deity changes land (01BA:3A91 / 3AA4).
 */
public final class World {

  private static final int MAX_HEIGHT = 8;
  private static final CellOffset[] EIGHT_NEIGHBOURS = {
    new CellOffset(0, -1),
    new CellOffset(1, -1),
    new CellOffset(1, 0),
    new CellOffset(1, 1),
    new CellOffset(0, 1),
    new CellOffset(-1, 1),
    new CellOffset(-1, 0),
    new CellOffset(-1, -1)
  };

  /**
   * The four cells that meet at a point, each with the corner it has there.
   */
  private static final CellCorner[] CELL_CORNERS = {
    new CellCorner(-1, -1, TileShape.OPPOSITE_CORNER),
    new CellCorner(0, -1, TileShape.LOWER_CORNER),
    new CellCorner(-1, 0, TileShape.RIGHT_CORNER),
    new CellCorner(0, 0, TileShape.OWN_CORNER)
  };

  private final GameState gameState;

  /**
   * The shape of every tile: which corners are raised (TileShape).
   */
  private final int[] shape;

  /**
   * Corner heights (MAP_CELLS + 1) x (MAP_CELLS + 1), refreshed from the cells after changes.
   */
  private final int[][] heights = new int[Position.MAP_CELLS + 1][Position.MAP_CELLS + 1];

  /**
   * Rectangles of changed land since the overview map was last drawn.
   */
  private final List<LandRect> changedRects = new ArrayList<>();

  /**
   * The cells noted for the progress picture since they were last taken (x, y, tile).
   */
  private final List<LandNote> landLog = new ArrayList<>();

  public World(GameState gameState, int[] shapeTable) {
    this.gameState = gameState;
    shape = shapeTable;
    updateHeightsFromCells(0, 0, Position.MAP_CELLS, Position.MAP_CELLS);
  }

  /**
   * The block-shape table of POP2.EXE: 00 to 0F, fifteen 00 and one 0F, 256 bytes.
   */
  public static int[] findShapeTable(byte[] exe) {
    outer:
    for (int position = 0; position + 256 <= exe.length; position++) {
      for (int index = 0; index < 32; index++) {
        final int expected = index < 16 ? index : index < 31 ? 0 : TileShape.ALL_CORNERS;
        if (Bits.unsignedByte(exe[position + index]) != expected) {
          continue outer;
        }
      }
      final int[] shapes = new int[256];
      for (int index = 0; index < 256; index++) {
        shapes[index] = Bits.unsignedByte(exe[position + index]);
      }
      return shapes;
    }
    throw new IllegalStateException("shape table not found in POP2.EXE");
  }

  public int getLevel(int x, int y) {
    return cellAt(y * Position.MAP_CELLS + x).getLevel();
  }

  /**
   * Corner heights of the whole map from the cells.
   */
  void updateAllHeightsFromCells() {
    updateHeightsFromCells(0, 0, Position.MAP_CELLS, Position.MAP_CELLS);
  }

  /**
   * Corner heights from the cells (the cells are the truth); only the given box.
   */
  public void updateHeightsFromCells(int left, int top, int right, int bottom) {
    for (int y = Math.max(0, top); y <= Math.min(Position.MAP_CELLS, bottom); y++) {
      for (int x = Math.max(0, left); x <= Math.min(Position.MAP_CELLS, right); x++) {
        heights[y][x] = getPointHeight(x, y);
      }
    }
  }

  public int getPointHeight(int x, int y) {
    if (x < 0 || y < 0 || x > Position.MAP_CELLS || y > Position.MAP_CELLS) {
      return -1;
    }
    int corner = TileShape.OWN_CORNER; // (the last points right and below belong to the last cells)
    if (x == Position.MAP_CELLS && y == Position.MAP_CELLS) {
      x = Position.MAP_CELLS - 1;
      y = Position.MAP_CELLS - 1;
      corner = TileShape.OPPOSITE_CORNER;
    } else if (x == Position.MAP_CELLS) {
      x = Position.MAP_CELLS - 1;
      corner = TileShape.RIGHT_CORNER;
    } else if (y == Position.MAP_CELLS) {
      y = Position.MAP_CELLS - 1;
      corner = TileShape.LOWER_CORNER;
    }
    final Cell mapCell = cellAt(y * Position.MAP_CELLS + x);
    return mapCell.getLevel() + TileShape.getRaise(shape[mapCell.getTile()], corner);
  }

  private void countChangeCall() {
    gameState.getProgress().addLandChanges(1);
  }

  private void raiseCorner(int x, int y, List<CellPoint> changed, boolean count) {
    if (count) {
      countChangeCall();
    }
    final int height = getPointHeight(x, y);
    if (height < 0 || height == MAX_HEIGHT) {
      return;
    }
    final int target = height + 1;
    for (final CellOffset neighbour : EIGHT_NEIGHBOURS) {
      final int neighbourHeight = getPointHeight(x + neighbour.dx(), y + neighbour.dy());
      if (neighbourHeight >= 0 && neighbourHeight - target + 1 < 0) {
        raiseCorner(x + neighbour.dx(), y + neighbour.dy(), changed, count);
      }
    }
    for (final CellCorner cellCorner : CELL_CORNERS) {
      final int cellX = x + cellCorner.dx();
      final int cellY = y + cellCorner.dy();
      final int corner = cellCorner.corner();
      if (cellX >= 0 && cellX < Position.MAP_CELLS && cellY >= 0 && cellY < Position.MAP_CELLS) {
        final Cell mapCell = cellAt(cellY * Position.MAP_CELLS + cellX);
        int cellShape = shape[mapCell.getTile()];
        if (!TileShape.isRaised(cellShape, corner)) {
          cellShape += corner;
        } else {
          mapCell.incrementLevel();
          cellShape = TileShape.withOnlyCorner(cellShape, corner);
        }
        mapCell.setTile(cellShape);
        mapCell.clearFootprints();
      }
    }
    changed.add(new CellPoint(x, y));
  }

  private void lowerCorner(int x, int y, List<CellPoint> changed, boolean count) {
    if (count) {
      countChangeCall();
    }
    final int height = getPointHeight(x, y);
    if (height < 0 || height - 1 < 0) {
      return;
    }
    final int target = height - 1;
    for (final CellOffset neighbour : EIGHT_NEIGHBOURS) {
      final int neighbourHeight = getPointHeight(x + neighbour.dx(), y + neighbour.dy());
      if (neighbourHeight >= 0 && neighbourHeight - target - 1 > 0) {
        lowerCorner(x + neighbour.dx(), y + neighbour.dy(), changed, count);
      }
    }
    for (final CellCorner cellCorner : CELL_CORNERS) {
      final int cellX = x + cellCorner.dx();
      final int cellY = y + cellCorner.dy();
      final int corner = cellCorner.corner();
      if (cellX >= 0 && cellX < Position.MAP_CELLS && cellY >= 0 && cellY < Position.MAP_CELLS) {
        final Cell mapCell = cellAt(cellY * Position.MAP_CELLS + cellX);
        int cellShape = shape[mapCell.getTile()];
        if (TileShape.isRaised(cellShape, corner)) {
          cellShape -= corner;
          if (TileShape.isBaseFlat(cellShape) && mapCell.getLevel() != 0) {
            cellShape = TileShape.withAllCorners(cellShape);
            mapCell.decrementLevel();
          }
        } else {
          mapCell.decrementLevel();
        }
        mapCell.setTile(cellShape);
        mapCell.clearFootprints();
      }
    }
    changed.add(new CellPoint(x, y));
  }

  private int applyChangedCorners(List<CellPoint> changed, boolean count) {
    if (!changed.isEmpty()) {
      int minX = Integer.MAX_VALUE;
      int minY = Integer.MAX_VALUE;
      int maxX = Integer.MIN_VALUE;
      int maxY = Integer.MIN_VALUE;
      for (final CellPoint point : changed) {
        minX = Math.min(minX, point.x());
        maxX = Math.max(maxX, point.x());
        minY = Math.min(minY, point.y());
        maxY = Math.max(maxY, point.y());
      }
      updateHeightsFromCells(minX - 1, minY - 1, maxX + 1, maxY + 1);
      if (count) {
        // (01BA:3858-38EC) the rectangle of the changed cells is
        // drawn on the overview map at once
        final int left = Math.max(0, minX - 1);
        final int top = Math.max(0, minY - 1);
        final int right = Math.min(Position.MAP_CELLS - 1, maxX);
        final int bottom = Math.min(Position.MAP_CELLS - 1, maxY);
        if (left <= right && top <= bottom && changedRects.size() < 1000) {
          changedRects.add(new LandRect(left, top, right, bottom));
        }
        // (01BA:39DE) while drawing, each cell is noted for the progress picture (x, y, tile), row by row
        for (int y = top; y <= bottom; y++) {
          for (int x = left; x <= right; x++) {
            if (landLog.size() < 2222) {
              landLog.add(new LandNote(x, y, cellAt(y * Position.MAP_CELLS + x).getTile()));
            }
          }
        }
      }
    }
    if (count) {
      // the game's entry points set the corner counter to 0 and
      // count every corner they change; only the level generator adds up
      gameState.getProgress().setChangedCorners(changed.size());
    }
    return changed.size();
  }

  /**
   * Raise corner (x, y); returns the number of corners changed.
   */
  public int raisePoint(int x, int y) {
    return raisePoint(x, y, true);
  }

  public int raisePoint(int x, int y, boolean count) {
    final List<CellPoint> changed = new ArrayList<>();
    raiseCorner(x, y, changed, count);
    return applyChangedCorners(changed, count);
  }

  public int lowerPoint(int x, int y) {
    return lowerPoint(x, y, true);
  }

  public int lowerPoint(int x, int y, boolean count) {
    final List<CellPoint> changed = new ArrayList<>();
    lowerCorner(x, y, changed, count);
    return applyChangedCorners(changed, count);
  }

  /**
   * May the corner (x, y) not be raised or lowered? The change is tried on a copy of the heights, together with every
   * neighbour it takes along; it is blocked when one of these corners touches a city wall or, if the rules say so, a
   * tile of this kind (0: none).
   *
   * <p>The original tries it in a buffer of 17 x 17 heights without checking its edges, so a wide change can be judged
   * by foreign numbers (bug list point 51). This fault is always corrected, also without any of the corrections in
   * Fixes.
   */
  boolean isLandBlocked(int x, int y, boolean up, int tile) {
    if (x < 0 || x > Position.MAP_CELLS || y < 0 || y > Position.MAP_CELLS) {
      return false;
    }
    updateHeightsFromCells(x - 9, y - 9, x + 9, y + 9);
    final Map<Integer, Integer> trialHeights = new HashMap<>();
    final Deque<CellPoint> stack = new ArrayDeque<>();
    stack.push(new CellPoint(x, y));
    trialHeights.put(x * 100 + y, heights[y][x] + (up ? 1 : -1));
    while (!stack.isEmpty()) {
      final CellPoint point = stack.pop();
      final int pointX = point.x();
      final int pointY = point.y();
      for (int cellX = pointX - 1; cellX <= pointX; cellX++) {
        for (int cellY = pointY - 1; cellY <= pointY; cellY++) {
          if (cellX >= 0 && cellX < Position.MAP_CELLS && cellY >= 0 && cellY < Position.MAP_CELLS) {
            final Cell mapCell = cellAt(cellY * Position.MAP_CELLS + cellX);
            if (tile != 0 && mapCell.getTile() == tile) {
              return true;
            }
            GameObject object = mapCell.getFirstObject();
            for (int guard = 0; object.isExisting() && guard < 256; guard++) {
              if (object.isKind(ObjectKind.WALL_PIECE)) {
                return true;
              }
              object = object.getNextInCell();
            }
          }
        }
      }
      final int pointHeight = trialHeights.getOrDefault(pointX * 100 + pointY, heights[pointY][pointX]);
      for (int dy = -1; dy <= 1; dy++) {
        for (int dx = -1; dx <= 1; dx++) {
          final int neighbourX = pointX + dx;
          final int neighbourY = pointY + dy;
          if ((dx != 0 || dy != 0)
              && neighbourX >= 0
              && neighbourX <= Position.MAP_CELLS
              && neighbourY >= 0
              && neighbourY <= Position.MAP_CELLS) {
            final int neighbourHeight =
                trialHeights.getOrDefault(neighbourX * 100 + neighbourY, heights[neighbourY][neighbourX]);
            if ((up ? pointHeight - neighbourHeight : neighbourHeight - pointHeight) > 1) {
              trialHeights.put(neighbourX * 100 + neighbourY, neighbourHeight + (up ? 1 : -1));
              stack.push(new CellPoint(neighbourX, neighbourY));
            }
          }
        }
      }
    }
    return false;
  }

  /**
   * The cell number y * 64 + x (wrapped in the 64 KB segment, as the original addresses it).
   */
  private Cell cellAt(int cell) {
    return gameState.getLandMap().getCell(cell);
  }

  GameState getGameState() {
    return gameState;
  }

  int[][] getHeights() {
    return heights;
  }

  public List<LandRect> getChangedRects() {
    return changedRects;
  }

  public List<LandNote> getLandLog() {
    return landLog;
  }

  /**
   * One of the cells that meet at a point: where it lies from there and which of its corners the point is.
   */
  private record CellCorner(int dx, int dy, int corner) {
  }
}
