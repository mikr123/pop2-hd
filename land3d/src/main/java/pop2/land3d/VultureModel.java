package pop2.land3d;

import static pop2.land3d.MeshBuilder.at;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import pop2.land3d.MeshBuilder.Surface;

/**
 * The vulture that waits for the victims of the plague: flying towards +z, its wings spread along x, one length from
 * tip to tip. Its parts move with the joints BODY, INNER_WING and OUTER_WING of Pose.glsllib.
 */
final class VultureModel {

  /**
   * (Models that lie on the ground are darker below.)
   */
  static final float HEIGHT = 0.5f;

  private static final int BODY = 8;
  private static final int INNER_WING = 9;
  private static final int OUTER_WING = 10;

  private static final int DARK = 0x4A382B;
  private static final int BROWN = 0x7E6147;
  private static final int LIGHT_BROWN = 0xA98864;
  private static final int BLACK = 0x2C221C;
  private static final int RUFF = 0xEDE6D8;
  private static final int SKIN = 0xCF9A8A;
  private static final int HORN = 0x54453C;

  private static final int SECONDARIES = 9;
  private static final int PRIMARIES = 8;
  private static final float ELBOW = 0.25f;

  private final MeshBuilder mesh = new MeshBuilder();

  private VultureModel() {
  }

  static Mesh create() {
    final VultureModel vulture = new VultureModel();
    vulture.addBody();
    vulture.addWing(1);
    vulture.addWing(-1);
    return vulture.mesh.build();
  }

  private static Vector3f place(float x, float up, float z) {
    return at(x, HEIGHT + up, z);
  }

  private void addBody() {
    mesh.at(BODY).with(DARK, Surface.FEATHERS);
    mesh.ball(place(0, 0, 0), 0.058f, 0.052f, 0.150f, 12);
    for (int feather = -3; feather <= 3; feather++) {
      final float turned = 0.17f * feather;
      final Vector3f root = place(0.008f * feather, 0.012f, -0.11f);
      final Vector3f tip = root.add(0.17f * FastMath.sin(turned), -0.012f, -0.17f * FastMath.cos(turned));
      addFeather(root, tip, 0.020f, feather % 2 == 0 ? DARK : BLACK, 0.001f * Math.abs(feather));
    }
    mesh.with(RUFF, Surface.FEATHERS);
    mesh.ball(place(0, 0.016f, 0.135f), 0.054f, 0.050f, 0.040f, 10);
    mesh.with(SKIN);
    mesh.bar(place(0, 0.014f, 0.150f), place(0, 0.008f, 0.205f), 0.022f, 0.017f, 8);
    mesh.ball(place(0, 0.010f, 0.215f), 0.022f, 0.022f, 0.028f, 10);
    mesh.with(HORN);
    mesh.bar(place(0, 0.006f, 0.234f), place(0, 0, 0.262f), 0.013f, 0.009f, 7);
    mesh.bar(place(0, 0, 0.262f), place(0, -0.018f, 0.268f), 0.009f, 0.001f, 7);
    for (final int side : new int[] {-1, 1}) {
      mesh.with(HORN);
      mesh.bar(place(0.024f * side, -0.035f, -0.04f), place(0.026f * side, -0.078f, -0.075f), 0.010f, 0.005f, 6);
      mesh.bar(place(0.026f * side, -0.078f, -0.075f), place(0.026f * side, -0.086f, -0.105f), 0.006f, 0.002f, 6);
    }
  }

  private void addWing(int side) {
    mesh.at(INNER_WING);
    for (int feather = 0; feather < SECONDARIES; feather++) {
      final float part = (float) feather / (SECONDARIES - 1);
      final float x = FastMath.interpolateLinear(part, 0.035f, ELBOW + 0.005f);
      final Vector3f root = place(side * x, 0.004f, 0.045f);
      final Vector3f tip = place(side * (x + 0.012f), -0.004f, -0.125f - 0.030f * FastMath.sin(FastMath.PI * part));
      addFeather(root, tip, 0.019f, feather % 2 == 0 ? DARK : BLACK, 0.001f * (feather % 2));
      addFeather(
          place(side * x, 0.009f, 0.055f),
          place(side * (x + 0.006f), 0.007f, -0.045f),
          0.017f,
          feather % 2 == 0 ? BROWN : LIGHT_BROWN,
          0.001f * (feather % 2));
    }
    mesh.with(BROWN, Surface.FEATHERS);
    mesh.bar(place(side * 0.02f, 0.006f, 0.050f), place(side * ELBOW, 0.006f, 0.068f), 0.021f, 0.013f, 8);
    mesh.at(OUTER_WING);
    for (int feather = 0; feather < PRIMARIES; feather++) {
      final float part = (float) feather / (PRIMARIES - 1);
      final Vector3f root = place(side * (ELBOW + 0.075f * part), 0.004f, 0.050f + 0.006f * part);
      final float turned = FastMath.interpolateLinear(part, 0.12f, 1.42f);
      final float length = 0.17f + 0.045f * FastMath.sin(FastMath.PI * (0.25f + 0.6f * part));
      final Vector3f tip =
          root.add(side * length * FastMath.sin(turned), 0.018f * part, -length * FastMath.cos(turned));
      addFeather(root, tip, 0.017f, feather % 2 == 0 ? BLACK : DARK, 0.001f * (feather % 2));
      addFeather(root.add(0, 0.005f, 0), root.interpolateLocal(tip, 0.42f).addLocal(0, 0.006f, 0), 0.015f, BROWN, 0);
    }
    mesh.with(BROWN, Surface.FEATHERS);
    mesh.bar(place(side * ELBOW, 0.006f, 0.068f), place(side * (ELBOW + 0.085f), 0.006f, 0.054f), 0.013f, 0.006f, 8);
  }

  /**
   * Flat, widest behind its middle and pointed at its end. lift: feathers in one plane would flicker.
   */
  private void addFeather(Vector3f root, Vector3f tip, float halfWidth, int colour, float lift) {
    mesh.with(colour, Surface.FEATHERS);
    final Vector3f from = root.add(0, lift, 0);
    final Vector3f to = tip.add(0, lift, 0);
    final Vector3f along = to.subtract(from);
    final Vector3f across = along.cross(Vector3f.UNIT_Y).normalizeLocal().multLocal(halfWidth);
    final Vector3f wide = from.add(along.mult(0.68f));
    final Vector3f narrow = across.mult(0.6f);
    mesh.face(from.subtract(narrow), wide.subtract(across), wide.add(across), from.add(narrow));
    mesh.triangleFace(wide.subtract(across), to, wide.add(across));
  }
}
