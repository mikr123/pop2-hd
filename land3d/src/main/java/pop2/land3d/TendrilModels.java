package pop2.land3d;

import static pop2.land3d.MeshBuilder.at;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import pop2.land3d.MeshBuilder.Surface;

/**
 * The threads of the fungus that bind a person: they come out of the ground, creep up to it and wind up its body. The
 * person is one length high and looks towards z. Pose.glsllib lets the threads grow from their roots.
 */
final class TendrilModels {

  private static final int TENDRILS = 6;
  private static final int PIECES = 72;
  private static final int SIDES = 7;

  /**
   * The part of its length that a thread needs to reach the body. (Pose.glsllib knows it too)
   */
  private static final float APPROACH = 0.36f;

  private static final int ROOT = 0x6E5450;
  private static final int MIDDLE = 0x94706C;
  private static final int TIP = 0xD8C6B0;
  private static final int CAP = 0x6A5688;

  /**
   * How far the body reaches to the side at some heights, its arms included, all of it one length high.
   */
  private static final float[] HEIGHTS = {0, 0.30f, 0.46f, 0.62f, 0.78f, 0.86f, 1};

  private static final float[] WIDTHS = {0.12f, 0.14f, 0.19f, 0.19f, 0.175f, 0.085f, 0.085f};
  private static final float DEPTH = 0.68f;

  private final MeshBuilder mesh = new MeshBuilder();
  private final Chance chance;

  private TendrilModels(long seed) {
    chance = new Chance(seed);
  }

  static Mesh create(int variant) {
    final TendrilModels snare = new TendrilModels(900 + variant);
    for (int tendril = 0; tendril < TENDRILS; tendril++) {
      snare.addTendril(tendril);
    }
    return snare.mesh.build();
  }

  private void addTendril(int number) {
    final float angle = FastMath.TWO_PI * number / TENDRILS + chance.between(-0.3f, 0.3f);
    final float direction = number % 2 == 0 ? 1 : -1;
    final float turns = direction * chance.between(1.1f, 1.7f);
    final float away = chance.between(0.42f, 0.66f);
    final float low = chance.between(0.05f, 0.22f);
    final float high = 0.40f + 0.46f * (number + chance.between(0, 0.6f)) / TENDRILS;
    final float thick = chance.between(0.014f, 0.020f);
    final Vector3f[] line = new Vector3f[PIECES + 1];
    for (int piece = 0; piece <= PIECES; piece++) {
      final float part = (float) piece / PIECES;
      line[piece] =
          part < APPROACH
              ? getApproach(part / APPROACH, angle, away, low, direction, 0.6f * thick)
              : getWinding((part - APPROACH) / (1 - APPROACH), angle + 0.5f * direction, turns, low, high);
    }
    final int start = mesh.nextPoint();
    for (int piece = 0; piece <= PIECES; piece++) {
      final float part = (float) piece / PIECES;
      final Vector3f along = line[Math.min(PIECES, piece + 1)].subtract(line[Math.max(0, piece - 1)]).normalizeLocal();
      final Vector3f aside = along.cross(Vector3f.UNIT_Y).normalizeLocal();
      final Vector3f across = along.cross(aside);
      final float radius = thick * (1.15f - 0.75f * FastMath.pow(part, 4));
      mesh.with(getColour(part), Surface.TENDRIL);
      for (int side = 0; side <= SIDES; side++) {
        final float around = FastMath.TWO_PI * side / SIDES;
        addPoint(
            line[piece], aside.mult(FastMath.cos(around)).addLocal(across.mult(FastMath.sin(around))), radius, part);
      }
    }
    mesh.connectRows(start, PIECES, SIDES);
    for (int cap = 0; cap < 2; cap++) {
      final int piece = PIECES / 2 + (int) (chance.between(0, 0.45f) * PIECES);
      addCap(line[piece], thick * chance.between(1.3f, 2.0f), (float) piece / PIECES);
    }
  }

  /**
   * Out of the ground, along it like a snake, and only at the end up to the legs.
   */
  private static Vector3f getApproach(float part, float angle, float away, float low, float direction, float lying) {
    final float distance = FastMath.interpolateLinear(part, away, getWidth(low));
    final float snaking = 0.30f * FastMath.sin(2.2f * FastMath.PI * part) * (1 - part);
    final float turned = angle + direction * (0.5f * part * part + snaking);
    final float ground = FastMath.interpolateLinear(Blend.smoothStep(0, 0.25f, part), -0.05f, lying);
    final float height = FastMath.interpolateLinear(Blend.smoothStep(0.55f, 1, part), ground, low);
    return at(
        distance * FastMath.cos(turned),
        height,
        distance * FastMath.sin(turned) * FastMath.interpolateLinear(part, 1, DEPTH));
  }

  private static Vector3f getWinding(float part, float angle, float turns, float low, float high) {
    final float height = low + (high - low) * part;
    final float turned = angle + FastMath.TWO_PI * turns * part;
    final float width = getWidth(height);
    return at(width * FastMath.cos(turned), height, DEPTH * width * FastMath.sin(turned));
  }

  private static float getWidth(float height) {
    int index = 1;
    while (index < HEIGHTS.length - 1 && HEIGHTS[index] < height) {
      index++;
    }
    final float part = FastMath.saturate((height - HEIGHTS[index - 1]) / (HEIGHTS[index] - HEIGHTS[index - 1]));
    return FastMath.interpolateLinear(part, WIDTHS[index - 1], WIDTHS[index]);
  }

  private static int getColour(float part) {
    return part < 0.5f
        ? TreeModels.mix(ROOT, MIDDLE, 2 * part)
        : TreeModels.mix(MIDDLE, TIP, FastMath.sqr(2 * part - 1));
  }

  /**
   * A small mushroom that breaks out of a thread.
   */
  private void addCap(Vector3f middle, float radius, float part) {
    final int rows = 4;
    final int sides = 7;
    mesh.with(CAP, Surface.TENDRIL);
    final int start = mesh.nextPoint();
    for (int row = 0; row <= rows; row++) {
      final float fall = FastMath.PI * row / rows;
      for (int side = 0; side <= sides; side++) {
        final float angle = FastMath.TWO_PI * side / sides;
        final Vector3f out =
            at(FastMath.sin(fall) * FastMath.cos(angle), FastMath.cos(fall), FastMath.sin(fall) * FastMath.sin(angle));
        addPoint(middle, out, radius, part);
      }
    }
    mesh.connectRows(start, rows, sides);
  }

  /**
   * The shader finds the middle of the thread again by its radius, to leave out what has not grown yet.
   */
  private void addPoint(Vector3f middle, Vector3f out, float radius, float part) {
    mesh.point(middle.add(out.mult(radius)), out, radius, part);
  }
}
