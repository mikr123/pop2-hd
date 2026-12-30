package pop2.land3d;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.util.BufferUtils;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * Weathered rocks that have broken through the ground: one large block, smaller ones that lean on it, rubble, and the
 * earth they have thrown up. Lengths are those of a cell. Every point also carries how near it is to an edge of its
 * block, what it belongs to (Part) and a random number of its block.
 */
final class RockModels {

  static final int VARIANTS = 4;

  /**
   * What a point belongs to; the numbers are those of Rock.glsllib.
   */
  private enum Part {

    BLOCK,
    SMALL_BLOCK,
    RUBBLE,
    EARTH
  }

  private static final int CUTS = 15;

  /**
   * How sharp the edges are where the flat sides of a block meet.
   */
  private static final float SHARPNESS = 26;

  private static final float EDGE_WIDTH = 0.075f;
  private static final float MOUND_RADIUS = 0.42f;
  private static final int MOUND_SIDES = 30;
  private static final int MOUND_ROWS = 9;

  private final Chance chance;
  private final List<float[]> points = new ArrayList<>();
  private final List<Integer> triangles = new ArrayList<>();

  private RockModels(long seed) {
    chance = new Chance(seed);
  }

  static Mesh createRock(int variant) {
    final RockModels rock = new RockModels(900 + 37L * variant);
    final float turn = rock.chance.between(0, FastMath.TWO_PI);
    rock.addBlock(
        new Vector3f(0, 0.05f, 0),
        new Vector3f(
            rock.chance.between(0.25f, 0.31f), rock.chance.between(0.52f, 0.66f), rock.chance.between(0.24f, 0.29f)),
        24,
        Part.BLOCK);
    final int leaning = 2 + variant % 2;
    for (int block = 0; block < leaning; block++) {
      final float width = rock.chance.between(0.13f, 0.19f);
      rock.addBlock(
          getPlace(turn + (block + rock.chance.between(-0.15f, 0.15f)) * FastMath.TWO_PI / leaning, 0.23f, 0.02f),
          new Vector3f(width, width * rock.chance.between(1.1f, 1.8f), width * rock.chance.between(0.8f, 1.1f)),
          16,
          Part.BLOCK);
    }
    for (int block = 0; block < 5; block++) {
      final float width = rock.chance.between(0.045f, 0.095f);
      rock.addBlock(
          getPlace(
              turn + (block + rock.chance.between(-0.4f, 0.4f)) * FastMath.TWO_PI / 5,
              rock.chance.between(0.30f, 0.39f),
              0.01f),
          new Vector3f(width, width * rock.chance.between(0.7f, 1.1f), width * rock.chance.between(0.8f, 1.2f)),
          10,
          Part.SMALL_BLOCK);
    }
    for (int stone = 0; stone < 16; stone++) {
      final float width = rock.chance.between(0.012f, 0.032f);
      rock.addBlock(
          getPlace(rock.chance.between(0, FastMath.TWO_PI), rock.chance.between(0.31f, 0.47f), 0.012f),
          new Vector3f(width, 0.8f * width, width),
          6,
          Part.RUBBLE);
    }
    rock.addMound();
    for (int clod = 0; clod < 14; clod++) {
      final float width = rock.chance.between(0.018f, 0.042f);
      rock.addBlock(
          getPlace(rock.chance.between(0, FastMath.TWO_PI), rock.chance.between(0.30f, 0.45f), 0.015f),
          new Vector3f(width, 0.75f * width, width),
          6,
          Part.EARTH);
    }
    return rock.build();
  }

  /**
   * A single stone of radius 1 with its middle at 0.
   */
  static Mesh createStone() {
    final RockModels stone = new RockModels(77);
    stone.addBlock(new Vector3f(), new Vector3f(1, 0.85f, 0.95f), 8, Part.RUBBLE);
    return stone.build();
  }

  private static Vector3f getPlace(float angle, float away, float y) {
    return new Vector3f(away * FastMath.cos(angle), y, away * FastMath.sin(angle));
  }

  /**
   * A smooth random value, 0 to 1.
   */
  private static float getNoise(float x, float y, float z, int number) {
    final int cellX = (int) FastMath.floor(x);
    final int cellY = (int) FastMath.floor(y);
    final int cellZ = (int) FastMath.floor(z);
    final float shareX = Blend.smoothStep(0, 1, x - cellX);
    final float shareY = Blend.smoothStep(0, 1, y - cellY);
    final float shareZ = Blend.smoothStep(0, 1, z - cellZ);
    float sum = 0;
    for (int corner = 0; corner < 8; corner++) {
      final int stepX = corner % 2;
      final int stepY = corner / 2 % 2;
      final int stepZ = corner / 4;
      sum +=
          (stepX == 1 ? shareX : 1 - shareX)
              * (stepY == 1 ? shareY : 1 - shareY)
              * (stepZ == 1 ? shareZ : 1 - shareZ)
              * Scatter.get(cellX + stepX, cellZ + stepZ, number + 131 * (cellY + stepY));
    }
    return sum;
  }

  // -- blocks --------------------------------------------------------------------------------------------------------

  /**
   * The shape of a block about its middle: cut flat on many sides, in layers, worn.
   */
  private final class Shape {

    private final Vector3f[] cuts = new Vector3f[CUTS];
    private final float[] distances = new float[CUTS];
    private final Vector3f layers;
    private final float leanX = getChance().between(-0.22f, 0.22f);
    private final float leanZ = getChance().between(-0.22f, 0.22f);
    private final int number = getChance().nextIndex(1000);
    private final Vector3f radii;

    Shape(Vector3f radii) {
      this.radii = radii;
      final float turn = getChance().between(0, FastMath.TWO_PI);
      for (int cut = 0; cut < CUTS; cut++) {
        // (spread evenly over the ball, then moved about)
        final float up = 1 - 2 * (cut + 0.5f) / CUTS;
        final float side = FastMath.sqrt(1 - up * up);
        final float angle = turn + 2.39996f * cut;
        cuts[cut] =
            new Vector3f(side * FastMath.cos(angle), up, side * FastMath.sin(angle))
                .addLocal(
                    getChance().between(-0.28f, 0.28f),
                    getChance().between(-0.28f, 0.28f),
                    getChance().between(-0.28f, 0.28f))
                .normalizeLocal();
        distances[cut] = getChance().between(0.66f, 0.96f);
      }
      // (broken off at the top, or it would be a cone)
      cuts[0] =
          new Vector3f(getChance().between(-0.45f, 0.45f), 1, getChance().between(-0.45f, 0.45f)).normalizeLocal();
      distances[0] = getChance().between(0.62f, 0.74f);
      layers = new Vector3f(getChance().between(-0.4f, 0.4f), 1, getChance().between(-0.4f, 0.4f)).normalizeLocal();
    }

    /**
     * How far the cuts leave the block standing in a direction; edge[0]: how near that is to an edge (0 to 1).
     */
    private float getDistance(Vector3f direction, float[] edge) {
      float sum = 0;
      float nearest = Float.MAX_VALUE;
      float second = Float.MAX_VALUE;
      for (int cut = 0; cut < CUTS; cut++) {
        final float distance = distances[cut] / Math.max(0.12f, cuts[cut].dot(direction));
        sum += FastMath.exp(-SHARPNESS * (distance - 0.7f));
        if (distance < nearest) {
          second = nearest;
          nearest = distance;
        } else {
          second = Math.min(second, distance);
        }
      }
      edge[0] = FastMath.exp(-(second - nearest) / EDGE_WIDTH);
      return 0.7f - FastMath.log(sum) / SHARPNESS;
    }

    private Vector3f getPoint(Vector3f direction, float[] edge) {
      float distance = getDistance(direction, edge);
      final Vector3f place = direction.mult(distance);
      distance *=
          1
              + 0.14f * (getNoise(2.1f * place.x + 5, 2.1f * place.y + 5, 2.1f * place.z + 5, number) - 0.5f)
              + 0.07f * (getNoise(6 * place.x + 9, 6 * place.y + 9, 6 * place.z + 9, number + 1) - 0.5f);
      final float level = 3.4f * place.dot(layers) + 0.6f * getNoise(place.x + 3, 3, place.z + 3, number + 2);
      final float inLayer = level - FastMath.floor(level);
      distance *= 1 - 0.07f * (1 - Blend.smoothStep(0, 0.22f, Math.min(inLayer, 1 - inLayer)));
      place.set(direction).multLocal(distance).multLocal(radii);
      return place.addLocal(leanX * Math.max(0, place.y), 0, leanZ * Math.max(0, place.y));
    }

    private Vector3f getNormal(Vector3f direction) {
      final float step = 0.035f;
      final float[] unused = new float[1];
      final Vector3f aside =
          (Math.abs(direction.y) > 0.9f ? Vector3f.UNIT_X : Vector3f.UNIT_Y).cross(direction).normalizeLocal();
      final Vector3f across = direction.cross(aside);
      final Vector3f alongAside =
          getPoint(direction.add(aside.mult(step)).normalizeLocal(), unused)
              .subtractLocal(getPoint(direction.subtract(aside.mult(step)).normalizeLocal(), unused));
      final Vector3f alongAcross =
          getPoint(direction.add(across.mult(step)).normalizeLocal(), unused)
              .subtractLocal(getPoint(direction.subtract(across.mult(step)).normalizeLocal(), unused));
      return alongAside.cross(alongAcross).normalizeLocal();
    }
  }

  private void addBlock(Vector3f middle, Vector3f radii, int sides, Part part) {
    final Shape shape = new Shape(radii);
    final float drawn = chance.between(0, 1);
    final int rows = Math.max(4, sides * 3 / 4);
    final int start = points.size();
    final float[] edge = new float[1];
    for (int row = 0; row <= rows; row++) {
      final float fall = FastMath.PI * row / rows;
      for (int side = 0; side <= sides; side++) {
        final float angle = FastMath.TWO_PI * (side % sides) / sides;
        final Vector3f direction =
            new Vector3f(
                FastMath.sin(fall) * FastMath.cos(angle), FastMath.cos(fall), FastMath.sin(fall) * FastMath.sin(angle));
        final Vector3f normal = shape.getNormal(direction);
        add(shape.getPoint(direction, edge).addLocal(middle), normal, edge[0], part, drawn);
      }
    }
    connect(start, rows, sides);
  }

  // -- earth ---------------------------------------------------------------------------------------------------------

  private float getMoundHeight(float x, float z, int number) {
    final float away =
        FastMath.sqrt(x * x + z * z) / MOUND_RADIUS + 0.95f * (getNoise(4.5f * x + 9, 1, 4.5f * z + 9, number) - 0.5f);
    final float lumps =
        getNoise(17 * x + 20, 2, 17 * z + 20, number) + 0.5f * getNoise(38 * x + 40, 3, 38 * z + 40, number);
    return (0.012f + 0.050f * lumps) * (1 - Blend.smoothStep(0.62f, 1.02f, away))
        - 0.018f * Blend.smoothStep(0.80f, 1.05f, away);
  }

  private void addMound() {
    final int number = chance.nextIndex(1000);
    final int start = points.size();
    final float step = 0.012f;
    for (int row = 0; row <= MOUND_ROWS; row++) {
      final float away = MOUND_RADIUS * (0.25f + 0.80f * row / MOUND_ROWS);
      for (int side = 0; side <= MOUND_SIDES; side++) {
        final Vector3f place = getPlace(FastMath.TWO_PI * (side % MOUND_SIDES) / MOUND_SIDES, away, 0);
        place.y = getMoundHeight(place.x, place.z, number);
        final Vector3f normal =
            new Vector3f(
                    getMoundHeight(place.x - step, place.z, number) - getMoundHeight(place.x + step, place.z, number),
                    2 * step,
                    getMoundHeight(place.x, place.z - step, number) - getMoundHeight(place.x, place.z + step, number))
                .normalizeLocal();
        add(place, normal, 0, Part.EARTH, 0.5f);
      }
    }
    connect(start, MOUND_ROWS, MOUND_SIDES);
  }

  // -- the mesh ------------------------------------------------------------------------------------------------------

  private void add(Vector3f place, Vector3f normal, float edge, Part part, float drawn) {
    points.add(new float[] {place.x, place.y, place.z, normal.x, normal.y, normal.z, edge, part.ordinal(), drawn});
  }

  /**
   * The faces between rows of points, from the top row down; each row has sides + 1 points.
   */
  private void connect(int start, int rows, int sides) {
    for (int row = 0; row < rows; row++) {
      for (int side = 0; side < sides; side++) {
        final int first = start + row * (sides + 1) + side;
        final int below = first + sides + 1;
        triangles.addAll(List.of(first, first + 1, below + 1, first, below + 1, below));
      }
    }
  }

  private Mesh build() {
    final FloatBuffer places = BufferUtils.createFloatBuffer(3 * points.size());
    final FloatBuffer normals = BufferUtils.createFloatBuffer(3 * points.size());
    final FloatBuffer kinds = BufferUtils.createFloatBuffer(3 * points.size());
    for (final float[] point : points) {
      places.put(point, 0, 3);
      normals.put(point, 3, 3);
      kinds.put(point, 6, 3);
    }
    final IntBuffer corners = BufferUtils.createIntBuffer(triangles.size());
    triangles.forEach(corners::put);
    final Mesh mesh = new Mesh();
    mesh.setBuffer(Type.Position, 3, places.flip());
    mesh.setBuffer(Type.Normal, 3, normals.flip());
    mesh.setBuffer(Type.TexCoord, 3, kinds.flip());
    mesh.setBuffer(Type.Index, 3, corners.flip());
    mesh.updateBound();
    mesh.updateCounts();
    return mesh;
  }

  private Chance getChance() {
    return chance;
  }
}
