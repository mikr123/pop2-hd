package pop2.land3d;

import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer.Type;

/**
 * One cell of a breaking wave: its outline from the water behind it over the crest to the foot before it, drawn out
 * across its way. There are two outlines, which the shader mixes: a wave that only rises, and one that topples over.
 */
final class BreakerMesh {

  /**
   * Places on the outlines: how far before the crest, how high.
   */
  private static final float[][] RISING = {
    {-3.10f, 0}, {-2.30f, 0.07f}, {-1.55f, 0.25f}, {-0.85f, 0.55f}, {-0.28f, 0.86f}, {0.03f, 0.99f}, {0.16f, 0.96f},
    {0.23f, 0.86f}, {0.26f, 0.74f}, {0.32f, 0.57f}, {0.45f, 0.36f}, {0.76f, 0.16f}, {1.15f, 0.05f}, {1.65f, 0}
  };

  /**
   * (The lip does not hang low, or it would hide the hollow below it from SceneCamera.)
   */
  private static final float[][] TOPPLING = {
    {-3.10f, 0}, {-2.30f, 0.08f}, {-1.55f, 0.27f}, {-0.85f, 0.58f}, {-0.25f, 0.89f}, {0.17f, 1.04f}, {0.48f, 1.05f},
    {0.70f, 0.95f}, {0.58f, 0.88f}, {0.20f, 0.89f}, {-0.04f, 0.55f}, {0.24f, 0.21f}, {0.85f, 0.05f}, {1.65f, 0}
  };

  private static final int STEPS_PER_PLACE = 5;
  private static final int COLUMNS = 20;

  private BreakerMesh() {
  }

  /**
   * Position: across (-0.5 to 0.5), before the crest, height; the same without the first for the second outline, and
   * how far along the outline, in the texture coordinates; the directions of both outlines in the colour.
   */
  static Mesh create() {
    final int rows = (RISING.length - 1) * STEPS_PER_PLACE + 1;
    final int points = rows * (COLUMNS + 1);
    final float[] positions = new float[3 * points];
    final float[] others = new float[3 * points];
    final float[] directions = new float[4 * points];
    final int[] triangles = new int[6 * (rows - 1) * COLUMNS];
    int corner = 0;
    for (int row = 0; row < rows; row++) {
      final float along = (float) row / STEPS_PER_PLACE;
      final float[] rising = getPlace(RISING, along);
      final float[] toppling = getPlace(TOPPLING, along);
      for (int column = 0; column <= COLUMNS; column++) {
        final int point = row * (COLUMNS + 1) + column;
        put(positions, 3 * point, (float) column / COLUMNS - 0.5f, rising[0], rising[1]);
        put(others, 3 * point, toppling[0], toppling[1], along / (RISING.length - 1));
        put(directions, 4 * point, rising[2], rising[3], toppling[2], toppling[3]);
        if (row < rows - 1 && column < COLUMNS) {
          final int next = point + COLUMNS + 1;
          for (final int number : new int[] {point, next, point + 1, point + 1, next, next + 1}) {
            triangles[corner++] = number;
          }
        }
      }
    }
    final Mesh mesh = new Mesh();
    mesh.setBuffer(Type.Position, 3, positions);
    mesh.setBuffer(Type.TexCoord, 3, others);
    mesh.setBuffer(Type.Color, 4, directions);
    mesh.setBuffer(Type.Index, 3, triangles);
    mesh.updateBound();
    return mesh;
  }

  private static void put(float[] values, int start, float... given) {
    System.arraycopy(given, 0, values, start, given.length);
  }

  /**
   * A place on the smooth curve through the given ones (Catmull-Rom), and its direction there.
   */
  private static float[] getPlace(float[][] outline, float along) {
    final int from = Math.min((int) along, outline.length - 2);
    final float part = along - from;
    final float[] place = new float[4];
    for (int axis = 0; axis < 2; axis++) {
      final float start = outline[from][axis];
      final float end = outline[from + 1][axis];
      final float slopeStart = from == 0 ? end - start : (end - outline[from - 1][axis]) / 2;
      final float slopeEnd = from == outline.length - 2 ? end - start : (outline[from + 2][axis] - start) / 2;
      final float square = part * part;
      final float cube = square * part;
      place[axis] =
          start * (2 * cube - 3 * square + 1)
              + end * (3 * square - 2 * cube)
              + slopeStart * (cube - 2 * square + part)
              + slopeEnd * (cube - square);
      place[axis + 2] =
          (start - end) * (6 * square - 6 * part)
              + slopeStart * (3 * square - 4 * part + 1)
              + slopeEnd * (3 * square - 2 * part);
    }
    return place;
  }
}
