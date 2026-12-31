package pop2.land3d;

import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer.Type;
import java.util.List;
import pop2.land3d.LandSurface.Phase;

/**
 * A piece of the land in the layered looks. The triangles of the smooth shape are cut where the height passes from one
 * layer to the next; each part lies flat, and an upright strip joins it to the part above. No fresh sand is shown.
 *
 * <p>Where the land moves, the parts have the outlines of the higher end of the movement, and what is not part of the
 * land at its lower end comes up out of the ground or sinks into it.
 */
final class LayeredGround implements GroundMesh {

  private static final int STEPS = PieceShape.STEPS;
  private static final int STEPS_PER_CELL = PieceShape.STEPS_PER_CELL;
  private static final int SIDE = STEPS + 1;

  private static final float EDGE = -1;

  /**
   * The normal of the board's sides has no part upwards; that of an edge has a tiny one, so the shader can tell them
   * apart.
   */
  private static final float EDGE_UPWARDS = 0.001f;

  private static final float FLAT_RISE = 0.05f;
  private static final float FLAT_HEIGHT = 0.02f;
  private static final float FULL_LIGHT = 0.97f;

  /**
   * The hollows of the smooth shape darken broad layers only by this share: spots would show on them.
   */
  private static final float HOLLOWS = 0.35f;

  /**
   * With several layers to a level, land that rises by more of them per cell than this begins to look like a slope;
   * from the second value on it is one.
   */
  private static final float SLOPE_BEGINS = 0.7f;

  private static final float SLOPE_IS_FULL = 1.9f;

  private static final int CELLS_AROUND = 3;

  private static final int CELLS_SEEN = PieceShape.CELLS + 2;

  private final PieceShape shape;
  private Layers layers;
  private final Mesh mesh = new Mesh();
  private final LayerPoint[] points = new LayerPoint[SIDE * SIDE];

  /**
   * How steep the cells of the piece and those around it are.
   */
  private final float[][] slopes = new float[CELLS_SEEN][CELLS_SEEN];

  private final CornerValues places = new CornerValues(Type.Position, 3);
  private final CornerValues normals = new CornerValues(Type.Normal, 3);

  /**
   * Fresh sand, height and light from the sky.
   */
  private final CornerValues ground = new CornerValues(Type.TexCoord, 3);

  /**
   * On top of a layer: how far the shape is above the middle of the layer (-0.5 to 0.5), how many layers it rises per
   * cell, how much it belongs to a slope (0 to 1), how much this is turned away from the viewer (0 to 1). On an edge: 0
   * at its foot, 1 at its top, then EDGE, 1 and 0.
   */
  private final CornerValues inLayers = new CornerValues(Type.TexCoord2, 4);

  private final List<CornerValues> allValues = List.of(places, normals, ground, inLayers);

  /**
   * What is being cut now: a triangle, its part in one layer, and the piece of this that comes from one layer.
   */
  private final LayerPart triangle = new LayerPart();

  private final LayerPart part = new LayerPart();
  private final LayerPart piece = new LayerPart();

  LayeredGround(PieceShape shape) {
    this.shape = shape;
  }

  @Override
  public Mesh getMesh() {
    return mesh;
  }

  @Override
  public void calculateSand() {
  }

  @Override
  public void calculate() {
    allValues.forEach(CornerValues::clear);
    layers = shape.getLayers();
    shape.calculateMovement();
    for (int row = 0; row < CELLS_SEEN; row++) {
      for (int column = 0; column < CELLS_SEEN; column++) {
        slopes[row][column] = shape.getSlope(column - 1, row - 1);
      }
    }
    for (int row = 0; row < SIDE; row++) {
      for (int column = 0; column < SIDE; column++) {
        points[row * SIDE + column] = createPoint(column, row);
      }
    }
    for (int row = 0; row < STEPS; row += STEPS_PER_CELL) {
      for (int column = 0; column < STEPS; column += STEPS_PER_CELL) {
        if (isFlat(row, column)) {
          addFlatCell(row, column);
        } else {
          addCell(row, column);
        }
      }
    }
    for (int step = 0; step < STEPS; step++) {
      if (shape.isAtRightEdge()) {
        addBoardSide(points[step * SIDE + STEPS], points[(step + 1) * SIDE + STEPS], 1, 0);
      }
      if (shape.isAtLowerEdge()) {
        addBoardSide(points[STEPS * SIDE + step + 1], points[STEPS * SIDE + step], 0, 1);
      }
    }
    allValues.forEach(CornerValues::finish);
  }

  private LayerPoint createPoint(int column, int row) {
    final float perCell = STEPS_PER_CELL / 2f;
    final float riseX = (getLayers(column + 1, row) - getLayers(column - 1, row)) * perCell;
    final float riseZ = (getLayers(column, row + 1) - getLayers(column, row - 1)) * perCell;
    final float rise = (float) Math.sqrt(riseX * riseX + riseZ * riseZ);
    final boolean isBroad = layers.isOnePerLevel();
    return new LayerPoint(
        shape.toX(column),
        shape.toZ(row),
        getLayers(column, row),
        riseX,
        riseZ,
        Blend.mix(1, shape.getSkyLight(column, row), isBroad ? HOLLOWS : 1),
        isBroad ? getSteepShare(column, row) : Blend.smoothStep(SLOPE_BEGINS, SLOPE_IS_FULL, rise),
        layers.toLayers(shape.getLower(column, row)),
        LandSurface.getShareRisen(
            shape.getLower(column, row), shape.getHeight(column, row), shape.getUpper(column, row)));
  }

  private float getLayers(int column, int row) {
    return layers.toLayers(shape.getUpper(column, row));
  }

  /**
   * The share of land around a point that is not level.
   */
  private float getSteepShare(int column, int row) {
    final int cellX = column / STEPS_PER_CELL;
    final int cellZ = row / STEPS_PER_CELL;
    final float partX = (float) (column % STEPS_PER_CELL) / STEPS_PER_CELL;
    final float partZ = (float) (row % STEPS_PER_CELL) / STEPS_PER_CELL;
    float steep = 0;
    for (int besideZ = 0; besideZ < CELLS_AROUND; besideZ++) {
      for (int besideX = 0; besideX < CELLS_AROUND; besideX++) {
        final float weight = getWeight(besideX, partX) * getWeight(besideZ, partZ);
        if (weight > 0) {
          steep += weight * slopes[cellZ + besideZ][cellX + besideX];
        }
      }
    }
    return steep;
  }

  /**
   * How much the cell before (0), the point's own one (1) and the one after it (2) count for a point in this part of
   * its cell: a quadratic B-spline, so that the borders become smooth curves instead of following the cells.
   */
  private static float getWeight(int beside, float part) {
    return switch (beside) {
      case 0 -> (1 - part) * (1 - part) / 2;
      case 1 -> 0.5f + part * (1 - part);
      default -> part * part / 2;
    };
  }

  /**
   * Whether a cell is flat and fully lit.
   */
  private boolean isFlat(int firstRow, int firstColumn) {
    final int layer = Math.round(points[firstRow * SIDE + firstColumn].layers());
    for (int row = firstRow; row <= firstRow + STEPS_PER_CELL; row++) {
      for (int column = firstColumn; column <= firstColumn + STEPS_PER_CELL; column++) {
        final LayerPoint point = points[row * SIDE + column];
        if (Math.abs(point.layers() - layer) > FLAT_HEIGHT
            || Math.abs(point.riseX()) + Math.abs(point.riseZ()) > FLAT_RISE
            || point.light() < FULL_LIGHT
            || point.slant() != points[firstRow * SIDE + firstColumn].slant()
            || point.lower() != point.layers()) {
          return false;
        }
      }
    }
    return true;
  }

  private void addCell(int firstRow, int firstColumn) {
    for (int row = firstRow; row < firstRow + STEPS_PER_CELL; row++) {
      for (int column = firstColumn; column < firstColumn + STEPS_PER_CELL; column++) {
        final int above = row * SIDE + column;
        final int below = above + SIDE;
        addTriangle(points[above], points[below], points[above + 1]);
        addTriangle(points[above + 1], points[below], points[below + 1]);
      }
    }
  }

  /**
   * Fewer triangles do for a flat cell. They run from its middle to every point of its border, as the cells around it
   * have all of them: else fine gaps would show there.
   */
  private void addFlatCell(int row, int column) {
    final int first = row * SIDE + column;
    final int last = first + STEPS_PER_CELL * SIDE + STEPS_PER_CELL;
    final LayerPoint middle = points[(first + last) / 2];
    for (int step = 0; step < STEPS_PER_CELL; step++) {
      addTriangle(middle, points[first + step + 1], points[first + step]);
      addTriangle(middle, points[last - step - 1], points[last - step]);
      addTriangle(middle, points[first + step * SIDE], points[first + (step + 1) * SIDE]);
      addTriangle(middle, points[last - step * SIDE], points[last - (step + 1) * SIDE]);
    }
  }

  private void addTriangle(LayerPoint first, LayerPoint second, LayerPoint third) {
    triangle.set(first, second, third);
    final int lowest = triangle.getLowestLayer(Phase.UPPER);
    final int highest = triangle.getHighestLayer(Phase.UPPER);
    for (int layer = lowest; layer <= highest; layer++) {
      part.set(triangle);
      if (layer > lowest) {
        part.cut(layer, true, Phase.UPPER);
        addEdge(layer);
      }
      if (layer < highest) {
        part.cut(layer + 1, false, Phase.UPPER);
      }
      addTops(layer);
    }
  }

  /**
   * The top of the part, in pieces that come from different layers when it moves.
   */
  private void addTops(int layer) {
    final int lowest = Math.min(layer, part.getLowestLayer(Phase.LOWER));
    final int highest = Math.min(layer, part.getHighestLayer(Phase.LOWER));
    for (int from = lowest; from <= highest; from++) {
      piece.set(part);
      if (from > lowest) {
        piece.cut(from, true, Phase.LOWER);
        final LayerPoint left = part.findLeft(from, Phase.LOWER);
        final LayerPoint right = part.findRight(from, Phase.LOWER);
        if (left != null && right != null) {
          addStrip(
              left,
              right,
              left.getTop(from, layer),
              right.getTop(from, layer),
              left.getTop(from - 1, layer),
              right.getTop(from - 1, layer));
        }
      }
      if (from < highest) {
        piece.cut(from + 1, false, Phase.LOWER);
      }
      for (int corner = 2; corner < piece.getSize(); corner++) {
        putTop(piece.getCorner(0), from, layer);
        putTop(piece.getCorner(corner - 1), from, layer);
        putTop(piece.getCorner(corner), from, layer);
      }
    }
  }

  /**
   * The upright strip where the triangle passes from the layer below to this one, in pieces as the tops beside it.
   */
  private void addEdge(int layer) {
    final LayerPoint left = triangle.findLeft(layer, Phase.UPPER);
    final LayerPoint right = triangle.findRight(layer, Phase.UPPER);
    final boolean isLeftLower = left.lower() < right.lower();
    final LayerPoint low = isLeftLower ? left : right;
    final LayerPoint high = isLeftLower ? right : left;
    final int lowest = Math.round(low.lower());
    final int highest = Math.round(high.lower());
    LayerPoint begin = low;
    for (int from = lowest; from <= highest; from++) {
      final LayerPoint end =
          from == highest ? high : LayerPoint.between(low, high, LayerPart.getLimit(from + 1), Phase.LOWER);
      addEdge(isLeftLower ? begin : end, isLeftLower ? end : begin, from, layer);
      begin = end;
    }
  }

  private void addEdge(LayerPoint left, LayerPoint right, int from, int layer) {
    addStrip(
        left,
        right,
        left.getTop(from, layer),
        right.getTop(from, layer),
        left.getTop(from, layer - 1),
        right.getTop(from, layer - 1));
  }

  private void addStrip(
      LayerPoint left, LayerPoint right, float leftTop, float rightTop, float leftBottom, float rightBottom) {
    putEdge(left, leftTop, 1);
    putEdge(left, leftBottom, 0);
    putEdge(right, rightTop, 1);
    putEdge(right, rightTop, 1);
    putEdge(left, leftBottom, 0);
    putEdge(right, rightBottom, 0);
  }

  private void addBoardSide(LayerPoint right, LayerPoint left, float normalX, float normalZ) {
    final float rightTop = right.getTop(Math.round(right.lower()), Math.round(right.layers()));
    final float leftTop = left.getTop(Math.round(left.lower()), Math.round(left.layers()));
    putBoardSide(left, leftTop, leftTop, normalX, normalZ);
    putBoardSide(left, LandMesh.BOARD_BOTTOM, leftTop, normalX, normalZ);
    putBoardSide(right, rightTop, rightTop, normalX, normalZ);
    putBoardSide(right, rightTop, rightTop, normalX, normalZ);
    putBoardSide(left, LandMesh.BOARD_BOTTOM, leftTop, normalX, normalZ);
    putBoardSide(right, LandMesh.BOARD_BOTTOM, rightTop, normalX, normalZ);
  }

  private void putTop(LayerPoint point, int from, int layer) {
    final float top = point.getTop(from, layer);
    places.put(point.x(), top, point.z());
    normals.put(0, 1, 0);
    // (the shade beside an edge grows with it: an outline of no height would show as a dark line)
    final float inLayer = Blend.mix(point.lower() - from, point.layers() - layer, point.risen());
    putGround(top, point.light(), inLayer, point.getRise(), point.slant(), point.getAverted());
  }

  private void putEdge(LayerPoint point, float height, float upwards) {
    final float rise = Math.max(point.getRise(), EDGE_UPWARDS);
    places.put(point.x(), height, point.z());
    normals.put(-point.riseX() / rise, EDGE_UPWARDS, -point.riseZ() / rise);
    putGround(height, point.light(), upwards, EDGE, 1, 0);
  }

  private void putBoardSide(LayerPoint point, float height, float ground, float normalX, float normalZ) {
    places.put(point.x(), height, point.z());
    normals.put(normalX, 0, normalZ);
    putGround(ground, 1, 0, 0, 0, 0);
  }

  private void putGround(float height, float light, float inLayer, float rise, float slant, float averted) {
    ground.put(0, height, light);
    inLayers.put(inLayer, rise, slant, averted);
  }

  @Override
  public void upload() {
    allValues.forEach(values -> values.sendTo(mesh));
    mesh.updateCounts();
  }
}
