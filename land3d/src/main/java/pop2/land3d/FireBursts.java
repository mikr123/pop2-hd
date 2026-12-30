package pop2.land3d;

import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import java.util.ArrayList;
import java.util.List;
import pop2.gfx.LandScene;
import pop2.logic.ObjectKind;

/**
 * Fire that bursts out of a place and runs outwards in rays.
 *
 * <p>In the game a ray is a chain of fires that stand still: each lights the next one a cell further out. Here one fire
 * runs along the chain.
 */
final class FireBursts {

  private static final float SIZE = 1;
  private static final float RISE_SECONDS = 0.35f;
  private static final float FADE_SECONDS = 0.5f;

  /**
   * The game does not tell of a fire in those ticks in which it has no picture.
   */
  private static final float GRACE_SECONDS = 0.35f;

  /**
   * The game needs so long from one fire of a ray to the next.
   */
  private static final float SECONDS_PER_CELL = 0.9f;

  private static final float SCORCH_RADIUS = 0.95f;
  private static final float SCORCH_SECONDS = 3.5f;

  private static final float BLAST_SIZE = 1.5f;
  private static final float BLAST_SECONDS = 1.3f;
  private static final float BLAST_LIGHT = 5;

  /**
   * Rays that start this near to each other (cells) and at once come from the same burst.
   */
  private static final float SAME_BURST = 0.5f;

  private final LandSurface surface;
  private final Fires fires;
  private final FireBeams beams;
  private final ScorchedGround scorched;
  private final List<Ray> rays = new ArrayList<>();
  private final List<Blast> blasts = new ArrayList<>();

  FireBursts(LandSurface surface, Fires fires, FireBeams beams, ScorchedGround scorched) {
    this.surface = surface;
    this.fires = fires;
    this.beams = beams;
    this.scorched = scorched;
  }

  static boolean isShown(LandScene.Body body) {
    return body.kind() == ObjectKind.FIRE_RAY;
  }

  void update(LandScene scene, float seconds) {
    for (final LandScene.Foot foot : scene.bodies()) {
      if (isShown(foot.body())) {
        note(foot);
      }
    }
    rays.removeIf(ray -> !ray.isLeft(scene.area(), seconds));
    for (final Ray ray : rays) {
      final Vector3f place = findPlace(ray.getPlace());
      beams.add(place, ray.getShare(), ray.getRisen(), ray.getStrength(), SIZE, true);
      if (surface.getHeight(place.x, place.z) > 0) {
        ray.getTrail().burn(place);
      }
    }
    for (final Blast blast : blasts) {
      fires.addBlast(blast.getPlace(), blast.getAge(), BLAST_SIZE, blast.getShare());
      blast.setAge(blast.getAge() + (seconds));
    }
    blasts.removeIf(blast -> blast.getAge() > BLAST_SECONDS);
  }

  /**
   * The light of the bursts themselves: places and strengths.
   */
  List<Vector4f> getFlashes() {
    return blasts.stream()
        .map(
            blast ->
                new Vector4f(
                    blast.getPlace().x,
                    blast.getPlace().y + 0.6f,
                    blast.getPlace().z,
                    BLAST_LIGHT * FastMath.sqr(1 - blast.getAge() / BLAST_SECONDS)))
        .toList();
  }

  private Vector3f findPlace(Vector2f place) {
    return new Vector3f(place.x, Math.max(0, surface.getHeight(place.x, place.y)), place.y);
  }

  /**
   * One fire of a ray: the first one, one that the ray has already reached, or the next one.
   */
  private void note(LandScene.Foot foot) {
    // (they burn in the middle of their cells, but the picture may be moved aside to show what else is there)
    final Vector2f there = new Vector2f((float) Math.floor(foot.x()) + 0.5f, (float) Math.floor(foot.y()) + 0.5f);
    final float heading = (float) foot.body().heading();
    // (a cell further, also across the corners)
    final Vector2f way = new Vector2f(Math.round(FastMath.sin(heading)), Math.round(FastMath.cos(heading)));
    for (final Ray ray : rays) {
      if (ray.getWay().equals(way) && ray.take(there)) {
        return;
      }
    }
    final Vector2f start = there.subtract(way);
    rays.add(new Ray(start, there, way, foot.body().id()));
    final Vector3f middle = findPlace(start);
    if (blasts.stream().noneMatch(blast -> blast.getPlace().distance(middle) < SAME_BURST)) {
      blasts.add(new Blast(middle, Scatter.get(blasts.size() + (int) (7 * start.x + 11 * start.y), 1)));
    }
  }

  private static final class Blast {

    private final Vector3f place;
    private final float share;
    private float age;

    Blast(Vector3f place, float share) {
      this.place = place;
      this.share = share;
    }

    private Vector3f getPlace() {
      return place;
    }

    private float getShare() {
      return share;
    }

    private float getAge() {
      return age;
    }

    private void setAge(float age) {
      this.age = age;
    }
  }

  private final class Ray {

    private final Vector2f place;
    private final Vector2f way;
    private final float share;
    private final ScorchedGround.Trail trail = getScorched().new Trail(SCORCH_RADIUS, SCORCH_SECONDS);

    /**
     * The outermost fire of the game's chain.
     */
    private Vector2f head;

    private float risen;
    private float strength = 1;
    private float unseen;

    Ray(Vector2f start, Vector2f head, Vector2f way, int id) {
      place = start.add(way.mult(0.35f));
      this.head = head;
      this.way = way;
      share = Scatter.get(id);
    }

    /**
     * Takes that fire in if it belongs to this ray; false if not.
     */
    boolean take(Vector2f fire) {
      final Vector2f beyond = fire.subtract(head);
      final float steps = beyond.dot(way) / way.dot(way);
      // (those far behind the head belong to a later burst from the same place)
      if (Math.abs(steps) > 2.1f || beyond.distance(way.mult(steps)) > 0.1f) {
        return false;
      }
      if (steps > 0.5f) {
        head = fire;
      }
      if (steps > -0.5f) {
        unseen = 0;
      }
      return true;
    }

    private boolean isLeft(LandScene.Area area, float seconds) {
      unseen += seconds;
      strength = Math.min(1, strength + (unseen < GRACE_SECONDS ? seconds : -seconds) / FADE_SECONDS);
      risen = Math.min(1, risen + seconds / RISE_SECONDS);
      final Vector2f left = head.subtract(place);
      final float step = way.length() * seconds / SECONDS_PER_CELL;
      place.addLocal(left.length() <= step ? left : left.normalizeLocal().multLocal(step));
      return strength > 0
          && place.x >= area.left()
          && place.x <= area.right()
          && place.y >= area.top()
          && place.y <= area.bottom();
    }

    private Vector2f getPlace() {
      return place;
    }

    private Vector2f getWay() {
      return way;
    }

    private float getShare() {
      return share;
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
