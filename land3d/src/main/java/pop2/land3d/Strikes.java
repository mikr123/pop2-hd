package pop2.land3d;

import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.shader.VarType;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.stream.Stream;
import pop2.gfx.LandScene;
import pop2.logic.ObjectKind;

/**
 * Where lightning struck: sparks and smoke while it strikes and shortly after, and cracks in the ground that glow and
 * cool down.
 */
final class Strikes {

  /**
   * More of them leave no cracks. (Also in Land.frag.)
   */
  private static final int MOST = 12;

  /**
   * What is hit.
   */
  enum Target {

    GROUND,
    WATER,
    ROOF
  }

  /**
   * Moves what a strike shows nearer to the eye, to the same place on the picture: no building hides it.
   */
  private static final Vector3f BEFORE_BUILDINGS = SceneCamera.getToEye().mult(1.6f);

  static final float ROOF_HEIGHT = 0.75f;

  private static final float SECONDS = 7;
  private static final float COOLING_PER_SECOND = 0.8f;
  private static final float SMOKE_SECONDS = 3;

  /**
   * Strokes so close hit the same place (cells).
   */
  private static final float SAME_PLACE = 0.3f;

  private final Fires fires;
  private final Material landMaterial;
  private final Deque<Strike> strikes = new ArrayDeque<>();

  Strikes(Fires fires, Material landMaterial) {
    this.fires = fires;
    this.landMaterial = landMaterial;
  }

  /**
   * What something that comes down there hits.
   */
  static Target findTarget(LandScene scene, LandSurface surface, Vector3f place) {
    final boolean built =
        scene.bodies().stream()
            .anyMatch(
                foot ->
                    (foot.body().kind() == ObjectKind.SETTLEMENT || foot.body().kind() == ObjectKind.NONE)
                        && Math.abs(foot.x() - place.x) < 0.5
                        && Math.abs(foot.y() - place.z) < 0.5);
    if (built) {
      return Target.ROOF;
    }
    return surface.getHeight(place.x, place.z) <= 0 ? Target.WATER : Target.GROUND;
  }

  /**
   * Lightning is striking there.
   */
  void strike(Vector3f place, Target target) {
    for (final Strike strike : strikes) {
      if (strike.getPlace().distance(place) < SAME_PLACE) {
        strike.setSinceStroke(0);
        return;
      }
    }
    if (strikes.size() == MOST) {
      strikes.removeFirst();
    }
    strikes.addLast(new Strike(place.clone(), target));
  }

  void update(float seconds) {
    strikes.forEach(strike -> strike.pass(seconds));
    strikes.removeIf(strike -> strike.getSinceStroke() > SECONDS);
    final Vector4f[] places = Stream.generate(Vector4f::new).limit(MOST).toArray(Vector4f[]::new);
    int count = 0;
    for (final Strike strike : strikes) {
      show(strike);
      if (strike.getTarget() == Target.GROUND) {
        final float heat = (float) Math.exp(-COOLING_PER_SECOND * strike.getSinceStroke());
        final float mark = 1 - Blend.smoothStep(0.5f, 1, strike.getSinceStroke() / SECONDS);
        places[count++].set(strike.getPlace().x, strike.getPlace().z, heat, mark * Math.min(1, 8 * strike.getAge()));
      }
    }
    landMaterial.setInt("StrikeCount", count);
    landMaterial.setParam("Strikes", VarType.Vector4Array, places);
  }

  private void show(Strike strike) {
    if (strike.getTarget() == Target.WATER) {
      if (strike.getSinceStroke() < 0.6f) {
        fires.addSpray(
            strike.getPlace(),
            0.34f,
            FastMath.clamp(strike.getSinceStroke() / 0.6f + 0.15f, 0, 1),
            strike.getShare() * 40);
      }
      return;
    }
    final Vector3f seen = strike.getPlace().add(BEFORE_BUILDINGS);
    fires.addBurst(seen, strike.getSinceStroke(), strike.getShare());
    final float smoke = 1 - strike.getSinceStroke() / SMOKE_SECONDS;
    if (smoke > 0) {
      fires.addSmoke(seen, 0.24f * FastMath.sqrt(smoke), strike.getShare());
    }
  }

  private static final class Strike {

    private final Vector3f place;
    private final Target target;
    private final float share;
    private float age;
    private float sinceStroke;

    Strike(Vector3f place, Target target) {
      this.place = place;
      this.target = target;
      final float mixed = 43758.547f * FastMath.sin(12.9898f * place.x + 78.233f * place.z);
      share = mixed - FastMath.floor(mixed);
    }

    void pass(float seconds) {
      age += seconds;
      sinceStroke += seconds;
    }

    private Vector3f getPlace() {
      return place;
    }

    private Target getTarget() {
      return target;
    }

    private float getShare() {
      return share;
    }

    private float getAge() {
      return age;
    }

    private float getSinceStroke() {
      return sinceStroke;
    }

    private void setSinceStroke(float sinceStroke) {
      this.sinceStroke = sinceStroke;
    }
  }

  static Vector3f getBeforeBuildings() {
    return BEFORE_BUILDINGS;
  }
}
