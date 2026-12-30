package pop2.land3d;

import static pop2.land3d.MeshBuilder.at;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import pop2.land3d.MeshBuilder.Surface;
import pop2.logic.HeroType;

/**
 * The people: the walkers of the original's eight graphics classes and the six heroes. They look towards z and are one
 * length high; their left is at x. Cloth takes on the colour of the deity. Pose.glsllib moves their joints.
 */
final class PeopleModels {

  private static final int LEFT_THIGH = 1;
  private static final int LEFT_SHIN = 2;
  private static final int RIGHT_THIGH = 3;
  private static final int RIGHT_SHIN = 4;
  private static final int LEFT_ARM = 5;
  private static final int RIGHT_ARM = 6;

  /**
   * (Also in Pose.glsllib.)
   */
  private static final float HIP = 0.48f;

  private static final float KNEE = 0.26f;
  private static final float SHOULDER = 0.79f;

  private static final int SKIN = 0xD39A66;
  private static final int CLOTH = 0xFFFFFF;
  private static final int WHITE = 0xF0EBDD;
  private static final int BROWN_HAIR = 0x4A2C18;
  private static final int BLOND_HAIR = 0xE3B457;
  private static final int WHITE_HAIR = 0xE8E4DA;
  private static final int BRONZE = 0xD09A3A;
  private static final int IRON = 0xB9BCC2;
  private static final int SANDAL = 0x6B4426;
  private static final int RED_HAIR = 0x9A5A2A;
  private static final int BLACK_HAIR = 0x2A1A10;
  private static final int SPEAR = 0x7A5230;
  private static final int FOLIAGE = 0x55702B;
  private static final int TWIG = 0x5A4428;
  private static final int TWIG_LEAF = 0x6C8A34;
  private static final int GOLDEN_HAIR = 0xF0C868;

  private final MeshBuilder mesh = new MeshBuilder();

  private PeopleModels() {
  }

  static Mesh createWalker(int graphicsClass) {
    final PeopleModels person = new PeopleModels();
    switch (graphicsClass) {
      case 1 -> person.addWoman(BLOND_HAIR);
      case 2 -> person.addWoman(RED_HAIR);
      case 3, 4 -> person.addMan(BLOND_HAIR);
      case 5 -> {
        person.addMan(WHITE_HAIR);
        person.mesh.with(WHITE_HAIR).ball(at(0, 0.865f, 0.066f), 0.056f, 0.07f, 0.042f, 7);
      }
      case 6 -> person.addSoldier();
      default -> person.addMan(BROWN_HAIR);
    }
    return person.mesh.build();
  }

  static Mesh createHero(HeroType hero) {
    final PeopleModels person = new PeopleModels();
    switch (hero) {
      case PERSEUS -> person.addPerseus();
      case ADONIS -> person.addAdonis();
      case ODYSSEUS -> {
        person.addStrongMan();
        person.addHelmet(IRON, false);
      }
      case HELEN -> person.addHelen();
      case ACHILLES -> person.addStrongMan();
      default -> {
        person.addStrongMan();
        person.addHair(BLACK_HAIR);
        person.mesh.with(BLACK_HAIR).ball(at(0, 0.875f, 0.058f), 0.062f, 0.042f, 0.042f, 7);
      }
    }
    return person.mesh.build();
  }

  // -- whole people --------------------------------------------------------------------------------------------------

  private void addMan(int hair) {
    addBody(1.25f, CLOTH, 0.17f, 0.42f);
    addHead();
    addHair(hair);
  }

  private void addWoman(int hair) {
    addBody(1.05f, CLOTH, 0.17f, 0.39f);
    addHead();
    addLongHair(hair);
  }

  private void addSoldier() {
    addBody(1.3f, CLOTH, 0.17f, 0.42f);
    mesh.with(WHITE, Surface.SHINING).bar(at(0, 0.54f, 0), at(0, 0.80f, 0), 0.118f, 0.150f, 10);
    addHead();
    addHelmet(IRON, true);
  }

  private void addPerseus() {
    addBody(1.3f, WHITE, 0.17f, 0.42f);
    mesh.with(BRONZE, Surface.SHINING).bar(at(0, 0.54f, 0), at(0, 0.80f, 0), 0.12f, 0.150f, 10);
    addHead();
    addHelmet(BRONZE, true);
    mesh.at(LEFT_ARM);
    final Vector3f hand = at(0.20f, 0.60f, 0.10f);
    mesh.with(BRONZE, Surface.SHINING).ball(hand.add(0.02f, 0, 0.03f), 0.05f, 0.19f, 0.19f, 14);
    mesh.with(CLOTH, Surface.CLOTH).ball(hand.add(0.045f, 0, 0.035f), 0.035f, 0.10f, 0.10f, 10);
    mesh.at(RIGHT_ARM);
    mesh.with(SPEAR, Surface.WOOD).bar(at(-0.16f, 0.12f, 0.14f), at(-0.16f, 1.10f, 0.14f), 0.013f, 0.013f, 6);
    mesh.with(IRON, Surface.SHINING).bar(at(-0.16f, 1.10f, 0.14f), at(-0.16f, 1.22f, 0.14f), 0.030f, 0.002f, 6);
    mesh.at(0);
  }

  /**
   * His head has become a tree.
   */
  private void addAdonis() {
    addStrongMan();
    mesh.with(FOLIAGE, Surface.PLAIN).ball(at(0, 0.93f, 0), 0.09f, 0.10f, 0.09f, 8);
    for (int twig = 0; twig < 15; twig++) {
      final float angle = twig * 2.4f;
      final float rise = 0.15f + 0.09f * twig / 2;
      final Vector3f out =
          at(FastMath.cos(angle) * FastMath.cos(rise), FastMath.sin(rise), FastMath.sin(angle) * FastMath.cos(rise));
      final Vector3f end = at(0, 0.95f, 0).addLocal(out.mult(0.25f));
      mesh.with(TWIG, Surface.WOOD).bar(at(0, 0.94f, 0), end, 0.016f, 0.004f, 5);
      mesh.with(TWIG_LEAF, Surface.LEAVES);
      final Vector3f along = out.cross(Vector3f.UNIT_Y).normalizeLocal();
      mesh.tuft(end, out, along.mult(0.05f), out.cross(along).multLocal(0.05f));
    }
    mesh.with(FOLIAGE, Surface.LEAVES);
    for (int leaf = 0; leaf < 12; leaf++) {
      final float angle = leaf * FastMath.TWO_PI / 12;
      final Vector3f out = at(FastMath.cos(angle), 0, FastMath.sin(angle));
      mesh.tuft(out.mult(0.12f).addLocal(0, 0.45f, 0), out, at(0, 0.08f, 0), at(-out.z * 0.05f, 0, out.x * 0.05f));
    }
  }

  private void addHelen() {
    addBody(1.0f, WHITE, 0.16f, 0.36f);
    addHead();
    addLongHair(GOLDEN_HAIR);
    mesh.with(BRONZE, Surface.SHINING).column(0, 0.545f, 0, 0.025f, 0.10f, 0.10f, 10);
  }

  private void addStrongMan() {
    addBody(1.4f, SKIN, 0, 0);
    mesh.with(CLOTH, Surface.CLOTH).bar(at(0, 0.40f, 0), at(0, 0.53f, 0), 0.145f, 0.126f, 10);
    mesh.with(SKIN).ball(at(0.06f, 0.73f, 0.075f), 0.07f, 0.055f, 0.06f, 7);
    mesh.ball(at(-0.06f, 0.73f, 0.075f), 0.07f, 0.055f, 0.06f, 7);
    addHead();
  }

  // -- parts ---------------------------------------------------------------------------------------------------------

  /**
   * Everything below the neck.
   *
   * @param build how sturdy it is
   * @param skirt the radius of the hem of the dress, 0 for none
   * @param hem the height of the hem
   */
  private void addBody(float build, int dress, float skirt, float hem) {
    final Surface surface = dress == SKIN ? Surface.PLAIN : Surface.CLOTH;
    // (white cloth would take on the colour of the deity)
    mesh.with(dress, dress == WHITE ? Surface.PLAIN : surface);
    mesh.bar(at(0, 0.49f, 0), at(0, 0.62f, 0), 0.088f * build, 0.085f * build, 10);
    mesh.bar(at(0, 0.62f, 0), at(0, 0.78f, 0), 0.085f * build, 0.110f * build, 10);
    mesh.ball(at(0, 0.78f, 0), 0.118f * build, 0.045f, 0.075f * build, 10);
    if (skirt > 0) {
      mesh.bar(at(0, hem, 0), at(0, 0.53f, 0), skirt, 0.088f * build, 12);
    }
    mesh.with(SKIN).bar(at(0, 0.79f, 0), at(0, 0.87f, 0), 0.034f * build, 0.032f * build, 7);
    addLeg(1, LEFT_THIGH, LEFT_SHIN, build);
    addLeg(-1, RIGHT_THIGH, RIGHT_SHIN, build);
    addArm(1, LEFT_ARM, build);
    addArm(-1, RIGHT_ARM, build);
    mesh.at(0);
  }

  private void addLeg(int side, int thigh, int shin, float build) {
    final float x = side * 0.052f * build;
    mesh.with(SKIN).at(thigh);
    mesh.bar(at(x, KNEE, 0), at(x, HIP + 0.02f, 0), 0.038f * build, 0.055f * build, 8);
    mesh.ball(at(x, KNEE, 0), 0.038f * build, 7);
    mesh.at(shin);
    mesh.bar(at(x, 0.03f, 0), at(x, KNEE, 0), 0.024f * build, 0.038f * build, 8);
    mesh.with(SANDAL).ball(at(x, 0.022f, 0.03f), 0.030f, 0.022f, 0.062f, 7);
  }

  private void addArm(int side, int joint, float build) {
    final Vector3f shoulder = at(side * 0.125f * build, SHOULDER, 0);
    final Vector3f elbow = at(side * 0.155f * build, 0.645f, -0.01f);
    final Vector3f hand = at(side * 0.145f * build, 0.60f, 0.12f);
    mesh.with(SKIN).at(joint);
    mesh.ball(shoulder, 0.044f * build, 7);
    mesh.bar(elbow, shoulder, 0.030f * build, 0.040f * build, 7);
    mesh.ball(elbow, 0.030f * build, 6);
    mesh.bar(hand, elbow, 0.022f * build, 0.030f * build, 7);
    mesh.ball(hand, 0.030f, 6);
  }

  private void addHead() {
    mesh.with(SKIN).ball(at(0, 0.930f, 0.005f), 0.078f, 0.088f, 0.080f, 10);
    mesh.ball(at(0, 0.922f, 0.086f), 0.014f, 0.018f, 0.016f, 5);
  }

  private void addHair(int colour) {
    mesh.with(colour).ball(at(0, 0.958f, -0.016f), 0.087f, 0.078f, 0.082f, 9);
  }

  private void addLongHair(int colour) {
    mesh.with(colour).ball(at(0, 0.958f, -0.016f), 0.092f, 0.082f, 0.084f, 9);
    mesh.ball(at(0, 0.86f, -0.062f), 0.095f, 0.115f, 0.050f, 9);
  }

  private void addHelmet(int colour, boolean plumed) {
    mesh.with(colour, Surface.SHINING).ball(at(0, 0.960f, -0.004f), 0.094f, 0.094f, 0.096f, 11);
    mesh.box(0.070f, 0.86f, 0.040f, 0.026f, 0.08f, 0.07f);
    mesh.box(-0.070f, 0.86f, 0.040f, 0.026f, 0.08f, 0.07f);
    if (plumed) {
      mesh.with(CLOTH, Surface.CLOTH);
      Vector3f from = at(0, 1.04f, 0.10f);
      for (int piece = 1; piece <= 6; piece++) {
        final float angle = 0.9f - piece * 0.48f;
        final Vector3f to = at(0, 0.955f + 0.145f * FastMath.cos(angle), 0.13f * FastMath.sin(angle));
        mesh.bar(from, to, 0.032f, 0.032f, 6);
        from = to;
      }
    }
  }
}
