package pop2.land3d;

import com.jme3.math.ColorRGBA;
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
 * Puts a model together from simple bodies. Lengths are those of a cell, y is up, the ground is at 0. Every point
 * carries its colour, its surface (Model.frag gives each its own pattern) and its place on the surface in lengths.
 */
final class MeshBuilder {

  /**
   * What a body is made of; the numbers are those of Model.frag.
   */
  enum Surface {

    PLAIN,
    PLASTER,
    TILES,
    WOOD,
    STONE,
    LEAVES,
    CLOTH,
    SHINING,
    ROCK,
    FLAG,
    PETAL,
    GLOWING_CAP,
    TENDRIL,
    LACE_CAP,
    BUBBLE,
    FLESH,
    FEATHERS,
    FOLIAGE,
    FROND,
    BARK
  }

  /**
   * One corner of the model.
   */
  private record Point(
      Vector3f place, Vector3f normal, float patternX, float patternY, int joint, ColorRGBA colour, Surface surface) {}

  private final List<Point> points = new ArrayList<>();
  private final List<Integer> triangles = new ArrayList<>();
  private ColorRGBA colour = ColorRGBA.White;
  private Surface surface = Surface.PLAIN;
  private int joint;

  /**
   * What the next bodies look like; the colour as it appears on the screen (red, green, blue).
   */
  MeshBuilder with(int rgb, Surface newSurface) {
    colour = LandColours.toLinear(rgb);
    surface = newSurface;
    return this;
  }

  MeshBuilder with(int rgb) {
    return with(rgb, Surface.PLAIN);
  }

  /**
   * With which joint of a figure the next bodies move (Pose.glsllib); 0 for none.
   */
  MeshBuilder at(int newJoint) {
    joint = newJoint;
    return this;
  }

  /**
   * A box with its middle at x, z that stands on y.
   */
  void box(float x, float y, float z, float width, float height, float depth) {
    final float left = x - width / 2;
    final float right = x + width / 2;
    final float back = z - depth / 2;
    final float front = z + depth / 2;
    final float top = y + height;
    face(at(left, y, front), at(right, y, front), at(right, top, front), at(left, top, front));
    face(at(right, y, back), at(left, y, back), at(left, top, back), at(right, top, back));
    face(at(right, y, front), at(right, y, back), at(right, top, back), at(right, top, front));
    face(at(left, y, back), at(left, y, front), at(left, top, front), at(left, top, back));
    face(at(left, top, front), at(right, top, front), at(right, top, back), at(left, top, back));
  }

  /**
   * A flat face with four corners, seen from the side where they go round against the clock. Its first edge is the
   * direction of the pattern.
   */
  void face(Vector3f first, Vector3f second, Vector3f third, Vector3f fourth) {
    final Vector3f along = second.subtract(first);
    final Vector3f normal = along.cross(fourth.subtract(first)).normalizeLocal();
    along.normalizeLocal();
    final Vector3f up = normal.cross(along);
    final int start = points.size();
    for (final Vector3f corner : new Vector3f[] {first, second, third, fourth}) {
      final Vector3f way = corner.subtract(first);
      point(corner, normal, way.dot(along), way.dot(up));
    }
    triangle(start, start + 1, start + 2);
    triangle(start, start + 2, start + 3);
  }

  void triangleFace(Vector3f first, Vector3f second, Vector3f third) {
    face(first, second, third, third);
  }

  /**
   * A gable roof whose ridge runs along x (or z), with its gables in the given colour of the wall.
   */
  void gableRoof(House house, float overhang, int wall) {
    final boolean alongX = house.alongX();
    final float halfLength = (alongX ? house.width() : house.depth()) / 2;
    final float halfSpan = (alongX ? house.depth() : house.width()) / 2;
    final float drop = overhang * house.roof() / halfSpan;
    final float ridge = house.top() + house.roof();
    final float thick = 0.018f;
    for (final int side : new int[] {-1, 1}) {
      final float length = halfLength + overhang;
      final Vector3f lowBack = house.at(side * -length, house.top() - drop + thick, side * (halfSpan + overhang));
      final Vector3f lowFront = house.at(side * length, house.top() - drop + thick, side * (halfSpan + overhang));
      final Vector3f highFront = house.at(side * length, ridge + thick, 0);
      final Vector3f highBack = house.at(side * -length, ridge + thick, 0);
      final Vector3f down = at(0, -thick * 1.6f, 0);
      if (alongX) {
        face(lowBack, lowFront, highFront, highBack);
      } else {
        face(lowFront, lowBack, highBack, highFront);
      }
      face(lowBack.add(down), lowFront.add(down), lowFront, lowBack);
      face(lowFront.add(down), highFront.add(down), highFront, lowFront);
      face(highBack.add(down), lowBack.add(down), lowBack, highBack);
    }
    final ColorRGBA roofColour = colour;
    final Surface roofSurface = surface;
    with(wall, Surface.PLASTER);
    for (final int side : new int[] {-1, 1}) {
      triangleFace(
          house.at(side * halfLength, house.top(), side * halfSpan),
          house.at(side * halfLength, house.top(), side * -halfSpan),
          house.at(side * halfLength, ridge, 0));
    }
    colour = roofColour;
    surface = roofSurface;
  }

  /**
   * A roof that rises from all four sides to a point.
   */
  void pyramidRoof(House house, float overhang) {
    final float right = house.width() / 2 + overhang;
    final float front = house.depth() / 2 + overhang;
    final float low = house.top() - overhang * house.roof() / (house.width() / 2);
    final Vector3f top = at(house.x(), house.top() + house.roof(), house.z());
    final Vector3f[] corners = {
      at(house.x() - right, low, house.z() + front),
      at(house.x() + right, low, house.z() + front),
      at(house.x() + right, low, house.z() - front),
      at(house.x() - right, low, house.z() - front)
    };
    for (int side = 0; side < 4; side++) {
      triangleFace(corners[side], corners[(side + 1) % 4], top);
    }
    box(house.x(), low - 0.02f, house.z(), 2 * right, 0.02f, 2 * front);
  }

  /**
   * A round bar between two places, with a radius at each end.
   */
  void bar(Vector3f from, Vector3f to, float fromRadius, float toRadius, int sides) {
    final Vector3f along = to.subtract(from);
    final float length = along.length();
    along.divideLocal(Math.max(length, 1e-5f));
    final Vector3f aside = (Math.abs(along.y) > 0.9f ? Vector3f.UNIT_X : Vector3f.UNIT_Y).cross(along).normalizeLocal();
    final Vector3f across = along.cross(aside);
    final int start = points.size();
    for (int side = 0; side <= sides; side++) {
      final float angle = FastMath.TWO_PI * side / sides;
      final Vector3f out = aside.mult(FastMath.cos(angle)).addLocal(across.mult(FastMath.sin(angle)));
      final Vector3f normal = out.add(along.mult((fromRadius - toRadius) / Math.max(length, 1e-5f))).normalizeLocal();
      final float around = angle * Math.max(fromRadius, toRadius);
      point(from.add(out.mult(fromRadius)), normal, around, 0);
      point(to.add(out.mult(toRadius)), normal, around, length);
    }
    for (int side = 0; side < sides; side++) {
      final int first = start + 2 * side;
      triangle(first, first + 2, first + 3);
      triangle(first, first + 3, first + 1);
    }
  }

  /**
   * A bent round bar: its middle line, and its radius at every place of it.
   */
  void tube(Vector3f[] line, float[] radii, int sides) {
    final int start = points.size();
    final int last = line.length - 1;
    Vector3f aside = null;
    for (int piece = 0; piece <= last; piece++) {
      final Vector3f along = line[Math.min(last, piece + 1)].subtract(line[Math.max(0, piece - 1)]).normalizeLocal();
      if (aside == null) {
        aside = along.cross(Math.abs(along.y) > 0.9f ? Vector3f.UNIT_X : Vector3f.UNIT_Y);
      }
      // (it must not turn from one piece to the next, or the tube would be wrung)
      aside = aside.subtract(along.mult(aside.dot(along))).normalizeLocal();
      final Vector3f across = along.cross(aside);
      for (int side = 0; side <= sides; side++) {
        final float angle = FastMath.TWO_PI * side / sides;
        final Vector3f out = aside.mult(FastMath.cos(angle)).addLocal(across.mult(FastMath.sin(angle)));
        point(line[piece].add(out.mult(radii[piece])), out, angle, (float) piece / last);
      }
    }
    connectRows(start, last, sides);
  }

  /**
   * A standing round bar.
   */
  void column(float x, float y, float z, float height, float lowRadius, float highRadius, int sides) {
    bar(at(x, y, z), at(x, y + height, z), lowRadius, highRadius, sides);
  }

  /**
   * A ball, stretched by its three radii.
   */
  void ball(Vector3f middle, float radiusX, float radiusY, float radiusZ, int sides) {
    final int rows = Math.max(3, sides / 2 + 1);
    final int start = points.size();
    for (int row = 0; row <= rows; row++) {
      final float fall = FastMath.PI * row / rows;
      for (int side = 0; side <= sides; side++) {
        final float angle = FastMath.TWO_PI * side / sides;
        final Vector3f out =
            at(FastMath.sin(fall) * FastMath.cos(angle), FastMath.cos(fall), FastMath.sin(fall) * FastMath.sin(angle));
        final Vector3f normal = at(out.x / radiusX, out.y / radiusY, out.z / radiusZ).normalizeLocal();
        point(middle.add(out.x * radiusX, out.y * radiusY, out.z * radiusZ), normal, angle * radiusX, fall * radiusY);
      }
    }
    connectRows(start, rows, sides);
  }

  /**
   * The faces between rows of points, from the top row down; each row has sides + 1 points.
   */
  void connectRows(int start, int rows, int sides) {
    for (int row = 0; row < rows; row++) {
      for (int side = 0; side < sides; side++) {
        final int first = start + row * (sides + 1) + side;
        triangle(first, first + 1, first + sides + 2);
        triangle(first, first + sides + 2, first + sides + 1);
      }
    }
  }

  /**
   * The number that the next point will have.
   */
  int nextPoint() {
    return points.size();
  }

  void ball(Vector3f middle, float radius, int sides) {
    ball(middle, radius, radius, radius, sides);
  }

  /**
   * A small flat piece whose light is that of a bigger shape around it: a tuft of leaves.
   */
  void tuft(Vector3f middle, Vector3f normal, Vector3f along, Vector3f across) {
    final int start = points.size();
    point(middle.subtract(along), normal, 0, 0);
    point(middle.add(across), normal, 1, 0);
    point(middle.add(along), normal, 1, 1);
    point(middle.subtract(across), normal, 0, 1);
    triangle(start, start + 1, start + 2);
    triangle(start, start + 2, start + 3);
  }

  int point(Vector3f place, Vector3f normal, float patternX, float patternY) {
    points.add(new Point(place, normal, patternX, patternY, joint, colour, surface));
    return points.size() - 1;
  }

  void triangle(int first, int second, int third) {
    triangles.add(first);
    triangles.add(second);
    triangles.add(third);
  }

  static Vector3f at(float x, float y, float z) {
    return new Vector3f(x, y, z);
  }

  Mesh build() {
    final FloatBuffer places = BufferUtils.createFloatBuffer(3 * points.size());
    final FloatBuffer normals = BufferUtils.createFloatBuffer(3 * points.size());
    final FloatBuffer patterns = BufferUtils.createFloatBuffer(3 * points.size());
    final FloatBuffer colours = BufferUtils.createFloatBuffer(4 * points.size());
    for (final Point point : points) {
      places.put(point.place().x).put(point.place().y).put(point.place().z);
      normals.put(point.normal().x).put(point.normal().y).put(point.normal().z);
      patterns.put(point.patternX()).put(point.patternY()).put(point.joint());
      colours.put(point.colour().r).put(point.colour().g).put(point.colour().b).put(point.surface().ordinal());
    }
    final IntBuffer corners = BufferUtils.createIntBuffer(triangles.size());
    triangles.forEach(corners::put);
    final Mesh mesh = new Mesh();
    mesh.setBuffer(Type.Position, 3, places.flip());
    mesh.setBuffer(Type.Normal, 3, normals.flip());
    mesh.setBuffer(Type.TexCoord, 3, patterns.flip());
    mesh.setBuffer(Type.Color, 4, colours.flip());
    mesh.setBuffer(Type.Index, 3, corners.flip());
    mesh.updateBound();
    mesh.updateCounts();
    return mesh;
  }

  /**
   * The walls of a house: the middle of its floor, its lengths, the height of the walls and of the roof above them.
   *
   * @param alongX whether the ridge runs along x, not z
   */
  record House(float x, float y, float z, float width, float depth, float wall, float roof, boolean alongX) {

    float top() {
      return y + wall;
    }

    /**
     * A place by its way along the ridge and across it.
     */
    private Vector3f at(float along, float height, float across) {
      return alongX ? new Vector3f(x + along, height, z + across) : new Vector3f(x + across, height, z + along);
    }
  }
}
