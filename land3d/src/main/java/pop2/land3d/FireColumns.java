package pop2.land3d;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import java.util.HashMap;
import java.util.Map;
import pop2.gfx.LandScene;
import pop2.logic.ObjectKind;

/**
 * Columns of fire that wander over the land.
 */
final class FireColumns {

  private static final float SIZE = 1.05f;
  private static final float RISE_SECONDS = 0.45f;
  private static final float FADE_SECONDS = 0.6f;
  private static final float FOLLOW_PER_SECOND = 9;
  private static final float FARTHEST_FOLLOWED = 3;
  private static final float SCORCH_RADIUS = 1.63f;
  private static final float SCORCH_SECONDS = 7;

  /**
   * A volcano throws out columns as well. Those this near to its crater (cells) are burning vents, or they would hide
   * it.
   */
  private static final float CRATER_DISTANCE = 7;

  private final LandSurface surface;
  private final VolcanicGround ground;
  private final Fires fires;
  private final FireBeams beams;
  private final ScorchedGround scorched;
  private final Map<Integer, Column> burning = new HashMap<>();

  FireColumns(LandSurface surface, VolcanicGround ground, Fires fires, FireBeams beams, ScorchedGround scorched) {
    this.surface = surface;
    this.ground = ground;
    this.fires = fires;
    this.beams = beams;
    this.scorched = scorched;
  }

  static boolean isShown(LandScene.Body body) {
    return body.kind() == ObjectKind.FIRE_COLUMN;
  }

  void update(LandScene scene, float seconds) {
    for (final LandScene.Foot foot : scene.bodies()) {
      if (isShown(foot.body())) {
        final float x = (float) foot.x();
        final float z = (float) foot.y();
        final Vector3f place = new Vector3f(x, Math.max(0, surface.getHeight(x, z)), z);
        burning
            .computeIfAbsent(foot.body().id(), id -> new Column(foot.body(), place, isAtCrater(place)))
            .follow(place, seconds);
      }
    }
    burning.values().removeIf(column -> !column.isLeft(scene.area(), seconds));
    burning.values().forEach(this::show);
  }

  private boolean isAtCrater(Vector3f place) {
    return ground.getCraters().stream()
        .anyMatch(
            crater ->
                crater.open()
                    && FastMath.sqr(crater.middle().x - place.x) + FastMath.sqr(crater.middle().y - place.z)
                        < CRATER_DISTANCE * CRATER_DISTANCE);
  }

  private void show(Column column) {
    if (column.isSmall()) {
      fires.addVent(column.getPlace(), column.getShare());
    } else {
      beams.add(column.getPlace(), column.getShare(), column.getRisen(), column.getStrength(), SIZE, false);
      column.getTrail().burn(column.getPlace());
    }
  }

  private final class Column {

    private final Vector3f place;
    private final float share;
    private final boolean small;
    private ScorchedGround.Trail trail = createTrail();
    private float risen;
    private float strength = 1;
    private boolean seen;

    Column(LandScene.Body body, Vector3f place, boolean small) {
      this.place = place.clone();
      this.small = small;
      share = Scatter.get(body.id());
    }

    private ScorchedGround.Trail createTrail() {
      return getScorched().new Trail(SCORCH_RADIUS, SCORCH_SECONDS);
    }

    void follow(Vector3f target, float seconds) {
      seen = true;
      if (place.distance(target) > FARTHEST_FOLLOWED) {
        place.set(target);
        trail = createTrail();
      } else {
        place.interpolateLocal(target, 1 - (float) Math.exp(-FOLLOW_PER_SECOND * seconds));
      }
      risen = Math.min(1, risen + seconds / RISE_SECONDS);
    }

    /**
     * It dies down when the game tells no more of it; false when nothing of it is left.
     */
    private boolean isLeft(LandScene.Area area, float seconds) {
      strength = seen ? 1 : strength - seconds / FADE_SECONDS;
      seen = false;
      return strength > 0
          && place.x >= area.left()
          && place.x <= area.right()
          && place.z >= area.top()
          && place.z <= area.bottom();
    }

    private Vector3f getPlace() {
      return place;
    }

    private float getShare() {
      return share;
    }

    private boolean isSmall() {
      return small;
    }

    private ScorchedGround.Trail getTrail() {
      return trail;
    }

    private float getRisen() {
      return risen;
    }

    private float getStrength() {
      return strength;
    }
  }

  private ScorchedGround getScorched() {
    return scorched;
  }
}
