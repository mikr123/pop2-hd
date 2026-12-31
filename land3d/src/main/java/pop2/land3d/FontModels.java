package pop2.land3d;

import static pop2.land3d.MeshBuilder.at;

import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import pop2.land3d.MeshBuilder.Surface;

/**
 * The ring of old hewn stones around a baptismal font. (Font.glsllib draws what lies inside it.)
 */
final class FontModels {

  private static final int STONES = 13;
  private static final float BELOW_GROUND = -0.05f;
  private static final float BEVEL = 0.013f;

  private final MeshBuilder mesh = new MeshBuilder();
  private final Chance chance;

  private FontModels(long seed) {
    chance = new Chance(seed);
  }

  static Mesh createRing(ColorRGBA stone, ColorRGBA moss) {
    final FontModels model = new FontModels(910);
    final int stoneColour = stone.getAsSrgb().asIntARGB();
    final int mossColour = moss.getAsSrgb().asIntARGB();
    model.mesh.with(TreeModels.shade(stoneColour, 0.62f), Surface.ROCK);
    model.addBed();
    for (int number = 0; number < STONES; number++) {
      model.mesh.with(TreeModels.shade(stoneColour, model.chance.between(1.02f, 1.30f)), Surface.ROCK);
      model.addStone(number);
      if (number % 4 == 1) {
        final float angle = (number + 1) * FastMath.TWO_PI / STONES;
        final float away = Fonts.RADIUS + 0.095f;
        model
            .mesh
            .with(mossColour, Surface.ROCK)
            .ball(at(away * FastMath.cos(angle), 0.004f, away * FastMath.sin(angle)), 0.034f, 0.022f, 0.030f, 7);
      }
    }
    return model.mesh.build();
  }

  /**
   * What shows in the joints, or one would see the water through them.
   */
  private void addBed() {
    final int parts = 2 * STONES;
    final float inner = Fonts.RADIUS - 0.012f;
    final float outer = Fonts.RADIUS + 0.070f;
    final float top = 0.036f;
    for (int part = 0; part < parts; part++) {
      final float from = part * FastMath.TWO_PI / parts;
      final float to = (part + 1) * FastMath.TWO_PI / parts;
      mesh.face(place(inner, from, top), place(inner, to, top), place(outer, to, top), place(outer, from, top));
      mesh.face(
          place(inner, from, BELOW_GROUND),
          place(inner, to, BELOW_GROUND),
          place(inner, to, top),
          place(inner, from, top));
      mesh.face(
          place(outer, to, BELOW_GROUND),
          place(outer, from, BELOW_GROUND),
          place(outer, from, top),
          place(outer, to, top));
    }
  }

  private void addStone(int number) {
    final float whole = FastMath.TWO_PI / STONES;
    final float from = (number + chance.between(0.02f, 0.06f)) * whole;
    final float to = (number + chance.between(0.94f, 0.98f)) * whole;
    final float inner = Fonts.RADIUS + chance.between(-0.024f, -0.012f);
    final float outer = Fonts.RADIUS + chance.between(0.075f, 0.100f);
    final float top = chance.between(0.045f, 0.075f);
    final float tilt = chance.between(-0.010f, 0.010f);
    final Vector3f[] foot = {
      place(inner, from, BELOW_GROUND), place(inner, to, BELOW_GROUND),
      place(outer, to, BELOW_GROUND), place(outer, from, BELOW_GROUND)
    };
    final Vector3f[] shoulder = {
      place(inner, from, top - BEVEL), place(inner, to, top - BEVEL + tilt),
      place(outer, to, top - 1.6f * BEVEL + tilt), place(outer, from, top - 1.6f * BEVEL)
    };
    final float turn = BEVEL / Fonts.RADIUS;
    final Vector3f[] crown = {
      place(inner + BEVEL, from + turn, top), place(inner + BEVEL, to - turn, top + tilt),
      place(outer - BEVEL, to - turn, top + tilt), place(outer - BEVEL, from + turn, top)
    };
    for (int side = 0; side < 4; side++) {
      final int next = (side + 1) % 4;
      mesh.face(foot[side], foot[next], shoulder[next], shoulder[side]);
      mesh.face(shoulder[side], shoulder[next], crown[next], crown[side]);
    }
    mesh.face(crown[0], crown[1], crown[2], crown[3]);
  }

  private static Vector3f place(float away, float angle, float high) {
    return at(away * FastMath.cos(angle), high, away * FastMath.sin(angle));
  }
}
