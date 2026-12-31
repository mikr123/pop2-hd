package pop2.land3d;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import pop2.gfx.LandScene;
import pop2.logic.ObjectKind;
import pop2.logic.ObjectState;
import pop2.logic.Position;
import pop2.logic.Sequence;

/**
 * Fights as in the original: a flashing cloud hides both parties, then the winner throws the loser up out of the
 * picture and cheers. (A hero goes on at once, and whoever has won a house moves in.)
 */
final class Duels {

  private static final float HERO_STEPS = 6;

  /**
   * Steps of the animations: until then the winner holds the loser, until then he looks after him, until then he has
   * turned to the player.
   */
  private static final float THROWN = 2.2f;

  private static final float LOOKED_AFTER = 5.5f;
  private static final float TURNED = 7;

  /**
   * The loser grows smaller in his last steps, or he would vanish all of a sudden.
   */
  private static final float FAR_AWAY = 10;

  private static final float LAST_STEP = 12;

  /**
   * How fast the loser rises on the original's pictures (points for each step).
   */
  private static final float RISE = 20;

  private static final float STEPS_PER_TURN = 5.5f;

  /**
   * The left and the front of the picture.
   */
  private static final float TO_THE_LEFT = -FastMath.QUARTER_PI;

  private static final float FACING_EYE = FastMath.QUARTER_PI;

  private static final float APPEAR_SECONDS = 0.10f;
  private static final float VANISH_SECONDS = 0.22f;
  private static final float LIGHT = 0.75f;

  private static final class Cloud {

    private final Vector3f middle = new Vector3f();
    private float strength;
    private boolean going;

    private Vector3f getMiddle() {
      return middle;
    }

    private float getStrength() {
      return strength;
    }

    private void setStrength(float strength) {
      this.strength = strength;
    }

    private boolean isGoing() {
      return going;
    }

    private void setGoing(boolean going) {
      this.going = going;
    }
  }

  private final Fires fires;
  private final Map<Integer, Cloud> clouds = new HashMap<>();

  /**
   * Where the winners stand, by the numbers of their cells.
   */
  private final Map<Integer, Vector3f> winners = new HashMap<>();

  private final List<Vector4f> lights = new ArrayList<>();

  Duels(Fires fires) {
    this.fires = fires;
  }

  /**
   * How somebody is to be shown.
   */
  record Stand(Vector3f foot, float heading, float height, Pose pose, WalkerModels.Movement movement) {
  }

  /**
   * The light that the fights throw on everything around: places and strengths.
   */
  List<Vector4f> getLights() {
    return lights;
  }

  void begin(LandScene scene, LandSurface surface, boolean otherMap) {
    if (otherMap) {
      clouds.clear();
    }
    clouds.values().forEach(cloud -> cloud.setGoing(false));
    winners.clear();
    lights.clear();
    for (final LandScene.Foot foot : scene.bodies()) {
      if (foot.body().state() == ObjectState.FIGHT_WON) {
        final float x = (float) foot.x();
        final float z = (float) foot.y();
        winners.put(getCell(x, z), new Vector3f(x, Math.max(0, surface.getHeight(x, z)), z));
      }
    }
  }

  private static int getCell(float x, float z) {
    return Position.MAP_CELLS * (int) z + (int) x;
  }

  static boolean isHidden(LandScene.Body body) {
    return body.kind() == ObjectKind.WALKER
        && (body.state() == ObjectState.ATTACK || body.state() == ObjectState.DEFEND);
  }

  /**
   * Only the attacker has a cloud: both are at the same place.
   */
  void addCloud(LandScene.Body body, Vector3f middle) {
    if (body.state() == ObjectState.ATTACK) {
      final Cloud cloud = clouds.computeIfAbsent(body.id(), id -> new Cloud());
      cloud.getMiddle().set(middle);
      cloud.setGoing(true);
    }
  }

  void finish(float seconds) {
    clouds
        .values()
        .forEach(
            cloud ->
                cloud.setStrength(
                    FastMath.saturate(
                        cloud.getStrength()
                            + (cloud.isGoing() ? seconds / APPEAR_SECONDS : -seconds / VANISH_SECONDS))));
    clouds.values().removeIf(cloud -> cloud.getStrength() == 0 && !cloud.isGoing());
    clouds.forEach(
        (id, cloud) -> {
          final float share = Scatter.get(id, 0, 95);
          fires.addFightCloud(cloud.getMiddle(), cloud.getStrength(), share);
          lights.add(
              new Vector4f(cloud.getMiddle().x, cloud.getMiddle().y, cloud.getMiddle().z, LIGHT * cloud.getStrength()));
        });
  }

  /**
   * A hero who is beaten or has nobody left passes away in a light that sinks into the ground. Returns its height.
   */
  float addPassingHero(Track track, Vector3f place, float height) {
    final float share = Math.min(1, track.getStep(Sequence.HERO_DEATH) / HERO_STEPS);
    final float left = 1 - 0.80f * share;
    final float strength = 1 - Blend.smoothStep(0.70f, 1, share);
    final float top = 1.15f * height * left;
    fires.addPassing(place, top, strength, track.getShare());
    lights.add(new Vector4f(place.x, place.y + 0.4f * top, place.z, 0.5f * LIGHT * strength));
    return top;
  }

  static Stand getWinner(LandScene.Body body, Track track, Vector3f place, float height) {
    final float step = track.getStep(body.owner() == 1 ? Sequence.FIGHT_WON_1 : Sequence.FIGHT_WON_2);
    final float turned = Blend.smoothStep(LOOKED_AFTER, TURNED, step);
    final float heading = TO_THE_LEFT + (FACING_EYE - TO_THE_LEFT) * turned;
    // (bent under the load, then with all his strength upwards)
    final float lean =
        0.30f * (1 - Blend.smoothStep(THROWN - 1, THROWN, step))
            - 0.14f
                * Blend.smoothStep(THROWN - 0.6f, THROWN, step)
                * (1 - Blend.smoothStep(THROWN + 1, LOOKED_AFTER, step));
    final float seconds = track.getStateSeconds();
    return new Stand(
        place, heading, height, Pose.cheer(seconds, lean), WalkerModels.Movement.of(WalkerModels.Clip.CHEER, seconds));
  }

  Stand getLoser(Track track, Vector3f place, float height) {
    final float step = track.getStep(Sequence.CORPSE);
    final Vector3f winner = winners.get(getCell(place.x, place.z));
    // (without a winner who holds him he comes out of the cloud or the house)
    final float flown = Math.max(0, step - (winner == null ? 1 : THROWN));
    final float lifted = winner == null ? 0.5f : 0.86f + 0.22f * Blend.smoothStep(1, THROWN, step);
    final Vector3f middle =
        (winner == null ? place : winner).add(0, lifted * height + RISE * SceneCamera.HEIGHT_OF_POINT * flown, 0);
    final float lean = FastMath.HALF_PI + flown * FastMath.TWO_PI / STEPS_PER_TURN;
    final float size = height * (1 - 0.85f * Blend.smoothStep(FAR_AWAY, LAST_STEP, step));
    final float away = 0.5f * size;
    final Vector3f foot =
        middle.subtract(
            away * FastMath.sin(lean) * FastMath.sin(TO_THE_LEFT),
            away * FastMath.cos(lean),
            away * FastMath.sin(lean) * FastMath.cos(TO_THE_LEFT));
    final float seconds = track.getStateSeconds();
    return new Stand(
        foot, TO_THE_LEFT, size, Pose.fly(seconds, lean), WalkerModels.Movement.of(WalkerModels.Clip.PANIC, seconds));
  }
}
