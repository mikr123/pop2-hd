package pop2.land3d;

import static pop2.land3d.MeshBuilder.at;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import pop2.gfx.Colour;
import pop2.land3d.MeshBuilder.Surface;

/**
 * Bushes, leaves and stones as parts of other models, and the slender trees beside houses.
 */
final class TreeModels {

  private static final int CYPRESS = 0x44602C;
  private static final int ROCK = 0x8D8474;
  private static final int CYPRESS_INSIDE = 0x26351A;

  private final MeshBuilder mesh;
  private final Chance chance;

  private TreeModels(long seed) {
    this(new MeshBuilder(), seed);
  }

  /**
   * To add pieces of trees to another model.
   */
  TreeModels(MeshBuilder mesh, long seed) {
    this.mesh = mesh;
    chance = new Chance(seed);
  }

  private Vector3f chooseDirection() {
    final float up = chance.between(-1, 1);
    final float angle = chance.between(0, FastMath.TWO_PI);
    final float side = FastMath.sqrt(1 - up * up);
    return at(side * FastMath.cos(angle), up, side * FastMath.sin(angle));
  }

  /**
   * A dense ball of leaves around a darker inside.
   */
  void addCrown(Vector3f middle, float radius, float height, int tufts, int leaf, int inside) {
    mesh.with(inside, Surface.PLAIN).ball(middle, radius * 0.90f, height * 0.90f, radius * 0.90f, 9);
    for (int tuft = 0; tuft < tufts; tuft++) {
      final Vector3f out = chooseDirection();
      addTuft(
          middle.add(out.x * radius, out.y * height, out.z * radius),
          out,
          chance.between(0.050f, 0.075f) * getLeafSize(radius),
          leaf);
    }
  }

  /**
   * Small bushes have smaller leaves.
   */
  private static float getLeafSize(float radius) {
    return Math.min(1, 0.35f + 4 * radius);
  }

  private void addTuft(Vector3f place, Vector3f out, float size, int colour) {
    final float brightness = chance.between(0.80f, 1.25f) * (0.95f + 0.15f * out.y);
    mesh.with(shade(colour, brightness), Surface.LEAVES);
    final Vector3f tilted = out.add(chooseDirection().multLocal(0.45f)).normalizeLocal();
    final Vector3f along = tilted.cross(chooseDirection()).normalizeLocal();
    final Vector3f across = tilted.cross(along).normalizeLocal();
    mesh.tuft(place, out, along.multLocal(size), across.multLocal(size));
  }

  static int shade(int rgb, float brightness) {
    final int red = Math.min(255, (int) (Colour.redOf(rgb) * brightness));
    final int green = Math.min(255, (int) (Colour.greenOf(rgb) * brightness));
    final int blue = Math.min(255, (int) (Colour.blueOf(rgb) * brightness));
    return Colour.of(red, green, blue);
  }

  static int mix(int from, int to, float part) {
    return Colour.of(
        Math.round(Blend.mix(Colour.redOf(from), Colour.redOf(to), part)),
        Math.round(Blend.mix(Colour.greenOf(from), Colour.greenOf(to), part)),
        Math.round(Blend.mix(Colour.blueOf(from), Colour.blueOf(to), part)));
  }

  /**
   * A slender dark tree beside a house.
   */
  static void addCone(MeshBuilder mesh, float x, float z, float height) {
    final TreeModels tree = new TreeModels(Float.floatToIntBits(x) * 31L + Float.floatToIntBits(z));
    mesh.with(CYPRESS_INSIDE, Surface.PLAIN).column(x, 0.06f, z, height - 0.1f, height * 0.17f, 0.01f, 8);
    for (int tuft = 0; tuft < 44; tuft++) {
      final float part = (float) Math.sqrt(tree.chance.nextShare());
      final float angle = tree.chance.between(0, FastMath.TWO_PI);
      final Vector3f out = at(FastMath.cos(angle), 0.35f, FastMath.sin(angle)).normalizeLocal();
      final float radius = height * 0.19f * part + 0.01f;
      final Vector3f place = at(x + out.x * radius, 0.06f + (height - 0.06f) * (1 - part), z + out.z * radius);
      mesh.with(shade(CYPRESS, tree.chance.between(0.8f, 1.25f)), Surface.LEAVES);
      final Vector3f across = at(-out.z, 0, out.x).normalizeLocal().multLocal(0.05f);
      mesh.tuft(place, out, at(0, 0.07f, 0), across);
    }
  }

  /**
   * A long leaf that bends down under its weight, folded along its rib.
   */
  void addPalmLeaf(Vector3f start, float angle, float rise, float droop, float length, int colour) {
    final int pieces = 6;
    final Vector3f away = at(FastMath.cos(angle), 0, FastMath.sin(angle));
    final Vector3f side = at(-away.z, 0, away.x);
    Vector3f from = start;
    float fromWidth = 0.012f;
    for (int piece = 0; piece < pieces; piece++) {
      final float part = (piece + 1f) / pieces;
      final float slope = rise - droop * part * part;
      final Vector3f step = away.mult(FastMath.cos(slope)).addLocal(0, FastMath.sin(slope), 0);
      final Vector3f to = from.add(step.mult(length / pieces));
      final float width = 0.085f * FastMath.sin(FastMath.PI * Math.min(0.98f, 0.15f + 0.85f * part)) + 0.004f;
      for (final int half : new int[] {-1, 1}) {
        mesh.with(shade(colour, half > 0 ? 1.05f : 0.88f), Surface.PLAIN);
        final Vector3f fromEdge = from.add(side.mult(half * fromWidth)).addLocal(0, fromWidth * 0.4f, 0);
        final Vector3f toEdge = to.add(side.mult(half * width)).addLocal(0, width * 0.4f, 0);
        if (half > 0) {
          mesh.face(from, fromEdge, toEdge, to);
        } else {
          mesh.face(fromEdge, from, to, toEdge);
        }
      }
      from = to;
      fromWidth = width;
    }
  }

  /**
   * A block with flat faces.
   */
  void addRock(Vector3f middle, float radius, float height) {
    addRock(middle, radius, height, ROCK);
  }

  void addRock(Vector3f middle, float radius, float height, int colour) {
    final int sides = 7;
    final int rows = 4;
    final Vector3f[][] corners = new Vector3f[rows + 1][sides];
    for (int row = 0; row <= rows; row++) {
      final float fall = FastMath.PI * 0.62f * row / rows;
      for (int side = 0; side < sides; side++) {
        final float angle = FastMath.TWO_PI * (side + 0.5f * (row % 2)) / sides;
        final float wide = row == 0 ? 0 : radius * FastMath.sin(fall) * chance.between(0.78f, 1.15f);
        final float high = height * FastMath.cos(fall) * (row == 0 ? 1 : chance.between(0.85f, 1.1f));
        corners[row][side] = middle.add(wide * FastMath.cos(angle), high, wide * FastMath.sin(angle));
      }
    }
    for (int row = 0; row < rows; row++) {
      for (int side = 0; side < sides; side++) {
        final int next = (side + 1) % sides;
        mesh.with(shade(colour, chance.between(0.8f, 1.15f)), Surface.ROCK);
        mesh.triangleFace(corners[row + 1][next], corners[row + 1][side], corners[row][side]);
        if (row > 0) {
          mesh.triangleFace(corners[row][side], corners[row][next], corners[row + 1][next]);
        }
      }
    }
  }
}
