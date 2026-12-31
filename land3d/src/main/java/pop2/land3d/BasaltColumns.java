package pop2.land3d;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Spatial.CullHint;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.texture.Texture2D;
import com.jme3.util.BufferUtils;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;
import pop2.gfx.LandScene;
import pop2.logic.Position;

/**
 * The basalt in the sea as columns with six sides. Its middle is an even way for the people. On the side away from the
 * eye taller columns stand in groups, where they hide nobody; towards the eye they step down into the water, and stumps
 * stand alone in the surf. Each rises out of the water when its cell comes into being (Basalt.vert). They stand on a
 * net of hexagons over the whole map with crooked corners, so they fit each other everywhere and never change their
 * places.
 */
final class BasaltColumns {

  private static final int SIDES = 6;

  /**
   * From the middle of a column to its corners (cells).
   */
  private static final float RADIUS = 0.125f;

  private static final float ROW_DISTANCE = 1.5f * RADIUS;
  private static final float COLUMN_DISTANCE = 1.7320508f * RADIUS;
  private static final float CROOKEDNESS = 0.42f * RADIUS;

  /**
   * How much of its hexagon a column fills, and its top without the worn edge.
   */
  private static final float FILLING = 0.95f;

  private static final float TOP = 0.80f;
  private static final float WORN = 0.022f;

  /**
   * How far from the middle line of the rock there are columns, and from where on they are lower.
   */
  private static final float HALF_WIDTH = 0.52f;

  private static final float HALF_WIDTH_OF_TOP = 0.34f;

  /**
   * How far away the last stumps stand.
   */
  private static final float FARTHEST_STUMP = 0.86f;

  /**
   * How much higher than the way the tallest columns are, and where they begin.
   */
  private static final float TALLEST = 0.68f;

  private static final float FIRST_TALL = 0.10f;

  /**
   * The lowest top in the middle, just above the ground (VolcanicGround.REEF_HEIGHT), where people walk; and how much
   * higher the others are.
   */
  private static final float HEIGHT = VolcanicGround.REEF_HEIGHT + 0.012f;

  private static final float UNEVENNESS = 0.045f;
  private static final float FOOT = -0.35f;

  /**
   * The columns of a cell do not come all at once (seconds).
   */
  private static final float LONGEST_WAIT = 0.55f;

  private static final int CORNERS_PER_COLUMN = SIDES + 2 * 4 * SIDES;
  private static final int TRIANGLES_PER_COLUMN = SIDES - 2 + 2 * 2 * SIDES;

  /**
   * chance: a random number, always the same for a column.
   */
  private record Column(Vector2f middle, Vector2f[] corners, float top, float birth, float chance) {
  }

  /**
   * Now and then a wave throws up spray beside each cell.
   */
  private static final float WAVE_SECONDS = 4.5f;

  private static final float SPRAY_SECONDS = 0.9f;

  private final Reefs reefs;
  private final Fires fires;
  private final Material material;
  private final Geometry geometry;
  private int shownChanges = -1;

  BasaltColumns(Reefs reefs, Fires fires, AssetManager assets, Texture2D noise, Texture2D volcanic, Vector3f toSun) {
    this.reefs = reefs;
    this.fires = fires;
    material = new Material(assets, "pop2/land3d/Basalt.j3md");
    material.setTexture("Noise", noise);
    material.setTexture("Volcanic", volcanic);
    material.setVector3("ToSun", toSun);
    geometry = new Geometry("basalt", new Mesh());
    geometry.setMaterial(material);
    geometry.setShadowMode(ShadowMode.CastAndReceive);
    geometry.setCullHint(CullHint.Always);
  }

  Geometry getGeometry() {
    return geometry;
  }

  Material getMaterial() {
    return material;
  }

  void update(LandScene.Area area) {
    material.setFloat("Now", reefs.getTime());
    for (int y = Math.max(0, area.top()); y < Math.min(Position.MAP_CELLS, area.bottom()); y++) {
      for (int x = Math.max(0, area.left()); x < Math.min(Position.MAP_CELLS, area.right()); x++) {
        if (reefs.isReef(x, y)) {
          addSpray(x, y);
        }
      }
    }
    if (shownChanges == reefs.getChanges()) {
      return;
    }
    shownChanges = reefs.getChanges();
    final List<Column> columns = findColumns();
    geometry.setCullHint(columns.isEmpty() ? CullHint.Always : CullHint.Inherit);
    if (!columns.isEmpty()) {
      geometry.setMesh(createMesh(columns));
      geometry.updateModelBound();
    }
  }

  private void addSpray(int cellX, int cellY) {
    final float waves = reefs.getTime() / WAVE_SECONDS + Scatter.get(cellX, cellY, 5);
    final int wave = (int) waves;
    final float age = (waves - wave) * WAVE_SECONDS / SPRAY_SECONDS;
    final float angle = FastMath.TWO_PI * Scatter.get(cellX, cellY, 6 + wave % 1000);
    final float x = cellX + 0.5f + 0.66f * FastMath.cos(angle);
    final float z = cellY + 0.5f + 0.66f * FastMath.sin(angle);
    if (age < 1 && reefs.isOpenSea((int) x, (int) z)) {
      fires.addSpray(new Vector3f(x, 0, z), 0.17f + 0.10f * Scatter.get(cellX, wave, 7), age, 40 * angle);
    }
  }

  private List<Column> findColumns() {
    final List<Column> found = new ArrayList<>();
    final int rows = (int) (Position.MAP_CELLS / ROW_DISTANCE);
    final int columnsPerRow = (int) (Position.MAP_CELLS / COLUMN_DISTANCE);
    for (int row = 1; row < rows; row++) {
      for (int column = 1; column < columnsPerRow; column++) {
        final Vector2f middle =
            new Vector2f((column + 0.5f * Math.floorMod(row, 2)) * COLUMN_DISTANCE, row * ROW_DISTANCE);
        final float distance = reefs.getDistance(middle.x, middle.y);
        final float chance = Scatter.get(column, row, 1);
        final float ragged = distance + 0.10f * (Scatter.get(column, row, 2) - 0.5f);
        final boolean isStump = ragged >= HALF_WIDTH && isStump(middle, ragged, chance);
        if (ragged < HALF_WIDTH || isStump) {
          final float top = isStump ? 0.02f + 0.12f * Scatter.get(column, row, 4) : getTop(middle, ragged, chance);
          final float wait = LONGEST_WAIT * Scatter.get(column, row, 3);
          found.add(new Column(middle, getCorners(middle), top, reefs.getBirth(middle.x, middle.y) + wait, chance));
        }
      }
    }
    return found;
  }

  /**
   * The nearer to the rock, the more stumps.
   */
  private boolean isStump(Vector2f place, float distance, float chance) {
    final float share = 1 - (distance - HALF_WIDTH) / (FARTHEST_STUMP - HALF_WIDTH);
    return chance < 1.2f * share * Blend.smoothStep(0.30f, 0.60f, Crags.getNoise(1.3f * place.x + 7, 1.3f * place.y))
        && reefs.isOpenSea((int) place.x, (int) place.y);
  }

  private float getTop(Vector2f place, float distance, float chance) {
    final float way = HEIGHT + UNEVENNESS * chance;
    // (above 0 towards the eye)
    final float side =
        reefs.getDistance(place.x + 0.15f, place.y + 0.15f) - reefs.getDistance(place.x - 0.15f, place.y - 0.15f);
    if (side >= 0) {
      return way - Blend.smoothStep(HALF_WIDTH_OF_TOP, HALF_WIDTH, distance) * (0.08f + 0.18f * chance);
    }
    if (!reefs.isReef((int) place.x, (int) place.y)) {
      return way;
    }
    final float group = Blend.smoothStep(0.34f, 0.64f, Crags.getNoise(0.85f * place.x + 50, 0.85f * place.y + 20));
    final float backwards = Blend.smoothStep(FIRST_TALL, 0.44f, distance) * Blend.smoothStep(0, 0.12f, -side);
    // (the ways onto the land stay free, those on the side of the eye, too)
    final float open =
        Math.max(
            0, 1 - 3 * reefs.getCoastShare(place.x, place.y) - 3 * reefs.getCoastShare(place.x + 0.4f, place.y + 0.4f));
    return way + TALLEST * open * backwards * group * (0.70f + 0.30f * chance);
  }

  private static Vector2f[] getCorners(Vector2f middle) {
    final Vector2f[] corners = new Vector2f[SIDES];
    for (int corner = 0; corner < SIDES; corner++) {
      final float angle = FastMath.TWO_PI * (corner + 0.5f) / SIDES;
      final float x = middle.x + RADIUS * FastMath.cos(angle);
      final float z = middle.y + RADIUS * FastMath.sin(angle);
      // (by its place alone: the three columns that meet there agree on it)
      corners[corner] =
          new Vector2f(
              x + 2 * CROOKEDNESS * (Crags.getNoise(5.3f * x, 5.3f * z) - 0.5f),
              z + 2 * CROOKEDNESS * (Crags.getNoise(5.3f * x + 300, 5.3f * z) - 0.5f));
    }
    return corners;
  }

  // -- triangles -----------------------------------------------------------------------------------------------------

  private static Mesh createMesh(List<Column> columns) {
    final int corners = CORNERS_PER_COLUMN * columns.size();
    final FloatBuffer places = BufferUtils.createFloatBuffer(3 * corners);
    final FloatBuffer normals = BufferUtils.createFloatBuffer(3 * corners);
    final FloatBuffer details = BufferUtils.createFloatBuffer(3 * corners);
    final IntBuffer triangles = BufferUtils.createIntBuffer(3 * TRIANGLES_PER_COLUMN * columns.size());
    for (final Column column : columns) {
      putColumn(column, places, normals, triangles);
      for (int corner = 0; corner < CORNERS_PER_COLUMN; corner++) {
        details.put(column.birth()).put(column.chance()).put(column.top());
      }
    }
    final Mesh mesh = new Mesh();
    mesh.setBuffer(Type.Position, 3, places.flip());
    mesh.setBuffer(Type.Normal, 3, normals.flip());
    mesh.setBuffer(Type.TexCoord, 3, details.flip());
    mesh.setBuffer(Type.Index, 3, triangles.flip());
    mesh.updateBound();
    return mesh;
  }

  private static void putColumn(Column column, FloatBuffer places, FloatBuffer normals, IntBuffer triangles) {
    final int start = places.position() / 3;
    // (broken off a little aslant)
    final Vector3f up = new Vector3f(0.22f * (column.chance() - 0.5f), 1, 0.22f * (column.chance() * 7 % 1 - 0.5f));
    up.normalizeLocal();
    for (int corner = 0; corner < SIDES; corner++) {
      put(places, column, corner, TOP, column.top());
      normals.put(up.x).put(up.y).put(up.z);
    }
    for (int corner = 2; corner < SIDES; corner++) {
      triangles.put(start).put(start + corner).put(start + corner - 1);
    }
    for (int side = 0; side < SIDES; side++) {
      final int next = (side + 1) % SIDES;
      final Vector2f edge = column.corners()[next].subtract(column.corners()[side]);
      final Vector3f outwards = new Vector3f(edge.y, 0, -edge.x).normalizeLocal();
      put(places, column, side, TOP, column.top());
      put(places, column, next, TOP, column.top());
      put(places, column, side, FILLING, column.top() - WORN);
      put(places, column, next, FILLING, column.top() - WORN);
      putSide(outwards.add(up).normalizeLocal(), start + SIDES + 8 * side, normals, triangles);
      put(places, column, side, FILLING, column.top() - WORN);
      put(places, column, next, FILLING, column.top() - WORN);
      put(places, column, side, FILLING, FOOT);
      put(places, column, next, FILLING, FOOT);
      putSide(outwards, start + SIDES + 8 * side + 4, normals, triangles);
    }
  }

  private static void put(FloatBuffer places, Column column, int corner, float share, float height) {
    final Vector2f middle = column.middle();
    final Vector2f outermost = column.corners()[corner];
    places.put(middle.x + share * (outermost.x - middle.x)).put(height);
    places.put(middle.y + share * (outermost.y - middle.y));
  }

  /**
   * Two corners above and the two below them.
   */
  private static void putSide(Vector3f normal, int first, FloatBuffer normals, IntBuffer triangles) {
    for (int corner = 0; corner < 4; corner++) {
      normals.put(normal.x).put(normal.y).put(normal.z);
    }
    triangles.put(first).put(first + 1).put(first + 2);
    triangles.put(first + 1).put(first + 3).put(first + 2);
  }
}
