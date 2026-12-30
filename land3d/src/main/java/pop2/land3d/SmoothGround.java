package pop2.land3d;

import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.util.BufferUtils;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;

/**
 * A piece of the land in the natural look: a grid of points with a normal of its own each.
 */
final class SmoothGround implements GroundMesh {

  private static final int STEPS = PieceShape.STEPS;

  /**
   * Points of a piece along one side. One row more than its steps need: at the edge of the map it hangs down as the
   * side of the board, elsewhere it lies on the row before.
   */
  private static final int SIDE = STEPS + 2;

  private final PieceShape shape;
  private final Mesh mesh = new Mesh();
  private final FloatBuffer positions = BufferUtils.createFloatBuffer(3 * SIDE * SIDE);
  private final FloatBuffer normals = BufferUtils.createFloatBuffer(3 * SIDE * SIDE);

  /**
   * For each point: fresh sand (0 to 1), height of the ground, light from the sky (0 to 1).
   */
  private final FloatBuffer ground = BufferUtils.createFloatBuffer(3 * SIDE * SIDE);

  private boolean reshaped;

  SmoothGround(PieceShape shape, VertexBuffer triangles) {
    this.shape = shape;
    mesh.setBuffer(Type.Position, 3, positions);
    mesh.setBuffer(Type.Normal, 3, normals);
    mesh.setBuffer(Type.TexCoord, 3, ground);
    mesh.getBuffer(Type.Position).setUsage(VertexBuffer.Usage.Dynamic);
    mesh.getBuffer(Type.Normal).setUsage(VertexBuffer.Usage.Dynamic);
    mesh.getBuffer(Type.TexCoord).setUsage(VertexBuffer.Usage.Dynamic);
    mesh.setBuffer(triangles);
  }

  /**
   * The points joined to triangles, all of them or, with 2 steps per side, every second one; the same for all pieces.
   */
  static VertexBuffer createTriangles(int stepsPerSide) {
    final int count = STEPS / stepsPerSide + 1;
    final IntBuffer triangles = BufferUtils.createIntBuffer(6 * count * count);
    for (int row = 0; row < count; row++) {
      final int above = SIDE * row * stepsPerSide;
      final int below = SIDE * Math.min((row + 1) * stepsPerSide, SIDE - 1);
      for (int column = 0; column < count; column++) {
        final int left = column * stepsPerSide;
        final int right = Math.min(left + stepsPerSide, SIDE - 1);
        triangles.put(above + left).put(below + left).put(above + right);
        triangles.put(above + right).put(below + left).put(below + right);
      }
    }
    triangles.flip();
    final VertexBuffer buffer = new VertexBuffer(Type.Index);
    buffer.setupData(VertexBuffer.Usage.Static, 3, VertexBuffer.Format.UnsignedInt, triangles);
    return buffer;
  }

  void setTriangles(VertexBuffer triangles) {
    mesh.clearBuffer(Type.Index);
    mesh.setBuffer(triangles);
  }

  @Override
  public Mesh getMesh() {
    return mesh;
  }

  @Override
  public void calculateSand() {
    for (int row = 0; row < SIDE; row++) {
      for (int column = 0; column < SIDE; column++) {
        ground.put(3 * (row * SIDE + column), shape.getSand(Math.min(column, STEPS), Math.min(row, STEPS)));
      }
    }
  }

  @Override
  public void calculate() {
    positions.clear();
    normals.clear();
    ground.clear();
    final Vector3f normal = new Vector3f();
    for (int row = 0; row < SIDE; row++) {
      for (int column = 0; column < SIDE; column++) {
        putPoint(row, column, normal);
      }
    }
    positions.flip();
    normals.flip();
    ground.flip();
    reshaped = true;
  }

  @Override
  public void upload() {
    if (reshaped) {
      mesh.getBuffer(Type.Position).updateData(positions);
      mesh.getBuffer(Type.Normal).updateData(normals);
      reshaped = false;
    }
    mesh.getBuffer(Type.TexCoord).updateData(ground);
  }

  private void putPoint(int row, int column, Vector3f normal) {
    final int stepX = Math.min(column, STEPS);
    final int stepZ = Math.min(row, STEPS);
    final float height = shape.getHeight(stepX, stepZ);
    final boolean sideX = column > STEPS && shape.isAtRightEdge();
    final boolean sideZ = row > STEPS && shape.isAtLowerEdge();
    if (sideX || sideZ) {
      positions.put(shape.toX(stepX)).put(LandMesh.BOARD_BOTTOM).put(shape.toZ(stepZ));
      normal.set(sideX ? 1 : 0, 0, sideZ ? 1 : 0);
    } else {
      positions.put(shape.toX(stepX)).put(height).put(shape.toZ(stepZ));
      normal.set(
          shape.getHeight(stepX - 1, stepZ) - shape.getHeight(stepX + 1, stepZ),
          2f / PieceShape.STEPS_PER_CELL,
          shape.getHeight(stepX, stepZ - 1) - shape.getHeight(stepX, stepZ + 1));
    }
    normal.normalizeLocal();
    normals.put(normal.x).put(normal.y).put(normal.z);
    ground.put(shape.getSand(stepX, stepZ)).put(height).put(shape.getSkyLight(stepX, stepZ));
  }
}
