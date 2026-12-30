package pop2.land3d;

import com.jme3.material.Material;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Spatial.CullHint;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.scene.VertexBuffer.Usage;
import com.jme3.util.BufferUtils;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import pop2.gfx.LandScene;
import pop2.logic.Position;

/**
 * The earth that can be seen where the cells shown end in front, from the water up to the land. At the edge of the map
 * the land has such a side of its own.
 */
final class CutWalls {

  private static final int STEPS_PER_CELL = 8;
  private static final int COLUMNS = Position.MAP_CELLS * STEPS_PER_CELL + 1;

  /**
   * Two walls with an upper and a lower row.
   */
  private static final int POINTS = 2 * 2 * COLUMNS;

  private final LandSurface surface;
  private final Mesh mesh = new Mesh();
  private final Geometry geometry = new Geometry("walls", mesh);
  private final FloatBuffer places = BufferUtils.createFloatBuffer(3 * POINTS);
  private final FloatBuffer normals = BufferUtils.createFloatBuffer(3 * POINTS);

  /**
   * As in LandMesh: fresh sand, height of the ground, light from the sky.
   */
  private final FloatBuffer ground = BufferUtils.createFloatBuffer(3 * POINTS);

  CutWalls(LandSurface surface, Material landMaterial) {
    this.surface = surface;
    mesh.setBuffer(Type.Position, 3, places);
    mesh.setBuffer(Type.Normal, 3, normals);
    mesh.setBuffer(Type.TexCoord, 3, ground);
    mesh.setBuffer(Type.Index, 3, createTriangles());
    mesh.getBuffer(Type.Position).setUsage(Usage.Stream);
    mesh.getBuffer(Type.Normal).setUsage(Usage.Stream);
    mesh.getBuffer(Type.TexCoord).setUsage(Usage.Stream);
    geometry.setMaterial(landMaterial);
    geometry.setShadowMode(ShadowMode.Receive);
    geometry.setCullHint(CullHint.Never);
  }

  Geometry getGeometry() {
    return geometry;
  }

  private static IntBuffer createTriangles() {
    final IntBuffer triangles = BufferUtils.createIntBuffer(2 * 6 * (COLUMNS - 1));
    for (int wall = 0; wall < 2; wall++) {
      for (int column = 0; column < COLUMNS - 1; column++) {
        final int upper = 2 * (wall * COLUMNS + column);
        // (the walls run to different sides, and only the front of a triangle is drawn)
        final int next = wall == 0 ? upper + 2 : upper + 1;
        final int lower = wall == 0 ? upper + 1 : upper + 2;
        triangles.put(upper).put(next).put(lower);
        triangles.put(next).put(upper + 3).put(lower);
      }
    }
    triangles.flip();
    return triangles;
  }

  void update(LandScene.Area area) {
    places.clear();
    normals.clear();
    ground.clear();
    for (int column = 0; column < COLUMNS; column++) {
      final float z = Math.min(area.bottom(), area.top() + (float) column / STEPS_PER_CELL);
      putColumn(area.right(), z, area.right() < Position.MAP_CELLS, 1, 0);
    }
    for (int column = 0; column < COLUMNS; column++) {
      final float x = Math.min(area.right(), area.left() + (float) column / STEPS_PER_CELL);
      putColumn(x, area.bottom(), area.bottom() < Position.MAP_CELLS, 0, 1);
    }
    places.flip();
    normals.flip();
    ground.flip();
    mesh.getBuffer(Type.Position).updateData(places);
    mesh.getBuffer(Type.Normal).updateData(normals);
    mesh.getBuffer(Type.TexCoord).updateData(ground);
  }

  private void putColumn(float x, float z, boolean wall, float normalX, float normalZ) {
    final float height = wall ? Math.max(0, surface.getHeight(x, z)) : 0;
    places.put(x).put(height).put(z).put(x).put(0).put(z);
    normals.put(normalX).put(0).put(normalZ).put(normalX).put(0).put(normalZ);
    ground.put(0).put(height).put(1).put(0).put(0).put(1);
  }
}
