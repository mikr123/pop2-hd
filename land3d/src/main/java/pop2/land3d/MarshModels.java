package pop2.land3d;

import static pop2.land3d.MeshBuilder.at;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import pop2.land3d.MeshBuilder.Surface;

/**
 * What stands and lies in a swamp. (The land hides what is below the ground.)
 */
final class MarshModels {

  private static final int BARK = 0x4E4234;
  private static final int MOSS = 0x6E7F2C;
  private static final int BONE = 0xD6CBA8;
  private static final int HOLLOW = 0x2A2118;
  private static final int SLIME = 0x7C8A34;

  private final MeshBuilder mesh = new MeshBuilder();
  private final Chance chance;

  private MarshModels(long seed) {
    chance = new Chance(seed);
  }

  /**
   * What is left of a dead tree: a broken stump on roots that arch over the water, with moss hanging down.
   */
  static Mesh createStump(int variant) {
    final MarshModels model = new MarshModels(700 + variant);
    final float height = 0.24f + 0.06f * variant;
    final Vector3f top = at(0.06f, height, -0.03f);
    model.mesh.with(BARK, Surface.WOOD);
    model.mesh.tube(
        new Vector3f[] {at(0, 0.02f, 0), at(0.01f, 0.5f * height, 0.01f), top},
        new float[] {0.052f, 0.036f, 0.030f},
        7);
    for (int splinter = 0; splinter < 4; splinter++) {
      final float angle = 1.6f * splinter;
      final Vector3f from = top.add(0.017f * FastMath.cos(angle), -0.02f, 0.017f * FastMath.sin(angle));
      model.mesh.bar(from, from.add(0.012f, model.chance.between(0.05f, 0.11f), 0.004f), 0.013f, 0.001f, 4);
    }
    for (int root = 0; root < 7; root++) {
      final float angle = root * FastMath.TWO_PI / 7 + model.chance.between(-0.3f, 0.3f);
      final float far = model.chance.between(0.15f, 0.25f);
      final Vector3f[] line = new Vector3f[4];
      for (int place = 0; place < line.length; place++) {
        final float part = place / 3f;
        final float turned = angle + 0.4f * part * FastMath.sin(5 * angle);
        final float high = 0.085f * (1 - part) + 0.06f * FastMath.sin(FastMath.PI * part) - 0.03f * part;
        line[place] = at(far * part * FastMath.cos(turned), high, far * part * FastMath.sin(turned));
      }
      model.mesh.tube(line, new float[] {0.026f, 0.020f, 0.014f, 0.006f}, 5);
    }
    final Vector3f elbow = at(0.03f, 0.8f * height, 0.02f);
    final Vector3f tip = elbow.add(0.10f, 0.07f, 0.13f);
    model.mesh.bar(elbow, tip, 0.016f, 0.006f, 5);
    for (int strand = 0; strand < 9; strand++) {
      final Vector3f from = elbow.clone().interpolateLocal(tip, model.chance.between(0.25f, 1));
      model.addStrand(from, model.chance.between(0.06f, 0.12f));
    }
    return model.mesh.build();
  }

  private void addStrand(Vector3f from, float length) {
    final float angle = chance.between(0, FastMath.PI);
    final Vector3f side = at(0.008f * FastMath.cos(angle), 0, 0.008f * FastMath.sin(angle));
    final Vector3f light = at(0, 0.8f, 0.6f);
    mesh.with(TreeModels.shade(MOSS, chance.between(0.7f, 1.2f)));
    final int start = mesh.point(from.subtract(side), light, 0, 0);
    mesh.point(from.add(side), light, 0.016f, 0);
    mesh.point(from.add(0, -length, 0), light, 0, length);
    mesh.triangle(start, start + 1, start + 2);
  }

  /**
   * Ribs that stick out of the mud, and a skull.
   */
  static Mesh createBones() {
    final MarshModels model = new MarshModels(720);
    model.mesh.with(BONE);
    for (int rib = 0; rib < 5; rib++) {
      final float along = -0.10f + 0.048f * rib;
      final float high = 0.13f - 0.018f * Math.abs(rib - 1.5f);
      for (final int side : new int[] {-1, 1}) {
        final Vector3f[] line = new Vector3f[5];
        final float[] radii = new float[line.length];
        for (int place = 0; place < line.length; place++) {
          final float part = place / 4f;
          line[place] =
              at(
                  along + 0.02f * part,
                  high * FastMath.sin(0.55f * FastMath.PI * part + 0.1f) - 0.02f,
                  side * (0.075f - 0.06f * part * part));
          radii[place] = 0.0085f * (1 - 0.65f * part);
        }
        model.mesh.tube(line, radii, 5);
      }
    }
    final Vector3f skull = at(0.19f, 0.045f, 0.05f);
    model.mesh.ball(skull, 0.050f, 0.046f, 0.044f, 10);
    model.mesh.ball(skull.add(0.034f, -0.024f, 0.022f), 0.030f, 0.022f, 0.028f, 8);
    model.mesh.with(HOLLOW);
    model.mesh.ball(skull.add(0.043f, 0.004f, 0.004f), 0.012f, 0.013f, 0.012f, 6);
    model.mesh.ball(skull.add(0.018f, 0.004f, 0.036f), 0.012f, 0.013f, 0.012f, 6);
    return model.mesh.build();
  }

  /**
   * A trunk that lies in the water.
   */
  static Mesh createLog() {
    final MarshModels model = new MarshModels(730);
    model.mesh.with(BARK, Surface.WOOD);
    model.mesh.tube(
        new Vector3f[] {at(-0.24f, 0.015f, 0), at(0, 0.030f, 0.02f), at(0.22f, 0.055f, -0.01f)},
        new float[] {0.040f, 0.045f, 0.038f},
        8);
    model.mesh.bar(at(0.05f, 0.05f, 0.01f), at(0.10f, 0.15f, 0.06f), 0.014f, 0.005f, 5);
    model.mesh.with(MOSS, Surface.LEAVES);
    for (int tuft = 0; tuft < 9; tuft++) {
      final float along = model.chance.between(-0.17f, 0.16f);
      final float size = model.chance.between(0.030f, 0.045f);
      model.mesh.tuft(
          at(along, 0.072f, model.chance.between(-0.01f, 0.03f)),
          Vector3f.UNIT_Y,
          at(size, 0, size),
          at(-size, 0.01f, size));
    }
    return model.mesh.build();
  }

  /**
   * A bubble of marsh gas, of radius 1.
   */
  static Mesh createBubble() {
    final MarshModels model = new MarshModels(740);
    model.mesh.with(SLIME, Surface.BUBBLE).ball(Vector3f.ZERO, 1, 12);
    return model.mesh.build();
  }
}
