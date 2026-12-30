package pop2.land3d;

import static pop2.land3d.MeshBuilder.at;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import pop2.gfx.Colour;
import pop2.land3d.MeshBuilder.Surface;

/**
 * What tells the player something about a settlement or walker: the flag, the marks of the leaders and the mark of the
 * query tool. The marks float with their middle at the ground of the model.
 */
final class EmblemModels {

  private static final int GOLD = 0xF2B632;
  private static final int POLE = 0x8A6238;
  private static final int MEDUSA_SKIN = 0x8FB06A;
  private static final int MEDUSA_EYE = 0xE03020;
  private static final int MEDUSA_MOUTH = 0x3A1010;
  private static final int SNAKE = 0x4F7A34;
  private static final int LIGHT_SNAKE = 0x6A9A40;

  private EmblemModels() {
  }

  static Mesh createPole(float height) {
    final MeshBuilder mesh = new MeshBuilder();
    mesh.with(POLE, Surface.WOOD).column(0, -0.05f, 0, height + 0.05f, 0.016f, 0.012f, 7);
    mesh.with(GOLD, Surface.SHINING).ball(at(0, height, 0), 0.026f, 7);
    return mesh.build();
  }

  /**
   * The cloth of the flag, to be drawn at the height it is raised to; the wind moves it.
   */
  static Mesh createFlag() {
    final MeshBuilder mesh = new MeshBuilder();
    mesh.with(Colour.WHITE, Surface.FLAG);
    final int pieces = 10;
    for (int piece = 0; piece < pieces; piece++) {
      final float from = 0.36f * piece / pieces;
      final float to = 0.36f * (piece + 1) / pieces;
      mesh.face(at(0, 0, from), at(0, 0, to), at(0, 0.22f, to), at(0, 0.22f, from));
    }
    return mesh.build();
  }

  static Mesh createSun() {
    final MeshBuilder mesh = new MeshBuilder();
    mesh.with(GOLD, Surface.SHINING).ball(at(0, 0, 0), 0.10f, 12);
    for (int ray = 0; ray < 10; ray++) {
      final float angle = ray * FastMath.TWO_PI / 10;
      final Vector3f out = at(FastMath.cos(angle), FastMath.sin(angle), 0);
      mesh.bar(out.mult(0.12f), out.mult(ray % 2 == 0 ? 0.21f : 0.17f), 0.026f, 0.002f, 5);
    }
    return mesh.build();
  }

  static Mesh createMedusaHead() {
    final MeshBuilder mesh = new MeshBuilder();
    mesh.with(MEDUSA_SKIN).ball(at(0, 0, 0), 0.09f, 0.115f, 0.09f, 12);
    mesh.with(MEDUSA_EYE, Surface.SHINING).ball(at(0.035f, 0.02f, 0.08f), 0.018f, 6);
    mesh.ball(at(-0.035f, 0.02f, 0.08f), 0.018f, 6);
    mesh.with(MEDUSA_MOUTH).ball(at(0, -0.05f, 0.075f), 0.035f, 0.016f, 0.02f, 7);
    for (int snake = 0; snake < 11; snake++) {
      final float angle = -0.5f + snake * (FastMath.PI + 1) / 10;
      Vector3f from = at(0.07f * FastMath.cos(angle), 0.03f + 0.07f * FastMath.sin(angle), 0);
      mesh.with(snake % 2 == 0 ? SNAKE : LIGHT_SNAKE);
      for (int piece = 0; piece < 4; piece++) {
        final float bend = angle + 0.7f * FastMath.sin(piece * 1.9f + snake);
        final Vector3f to = from.add(0.042f * FastMath.cos(bend), 0.042f * FastMath.sin(bend), 0.012f);
        mesh.bar(from, to, 0.020f - 0.003f * piece, 0.017f - 0.003f * piece, 5);
        from = to;
      }
    }
    return mesh.build();
  }

  static Mesh createQueryMark() {
    final MeshBuilder mesh = new MeshBuilder();
    mesh.with(GOLD, Surface.SHINING).ball(at(0, -0.14f, 0), 0.036f, 8);
    Vector3f from = at(0, -0.075f, 0);
    final float[][] way = {
      {0, -0.02f},
      {0.035f, 0.02f},
      {0.075f, 0.06f},
      {0.08f, 0.11f},
      {0.045f, 0.155f},
      {-0.01f, 0.165f},
      {-0.06f, 0.14f},
      {-0.08f, 0.09f}
    };
    for (final float[] step : way) {
      final Vector3f to = at(step[0], step[1], 0);
      mesh.bar(from, to, 0.027f, 0.027f, 7);
      mesh.ball(to, 0.027f, 6);
      from = to;
    }
    return mesh.build();
  }
}
