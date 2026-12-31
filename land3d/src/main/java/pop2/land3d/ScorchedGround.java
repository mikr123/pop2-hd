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

/**
 * Ground that fire has burst and heated: it glows, burns along its edge and cools down.
 */
final class ScorchedGround {

  /**
   * At most so many places at a time. (Also in Land.frag.)
   */
  private static final int MOST = 48;

  /**
   * How far apart the places of one trail are, as a part of their radius.
   */
  private static final float DISTANCE = 0.36f;

  private static final int MOST_EDGE_FIRES = 6;

  private final LandSurface surface;
  private final Fires fires;
  private final Material landMaterial;
  private final Deque<Scorch> scorches = new ArrayDeque<>();
  private int nextNumber = -1;

  ScorchedGround(LandSurface surface, Fires fires, Material landMaterial) {
    this.surface = surface;
    this.fires = fires;
    this.landMaterial = landMaterial;
  }

  void update(LandScene.Area area, float seconds) {
    scorches.removeIf(scorch -> scorch.getAge() > scorch.getLasting());
    final Vector4f[] places = Stream.generate(Vector4f::new).limit(MOST).toArray(Vector4f[]::new);
    int count = 0;
    for (final Scorch scorch : scorches) {
      final float strength = scorch.getGrown() * (1 - Blend.smoothStep(0, 1, scorch.getAge() / scorch.getLasting()));
      places[count++].set(scorch.getPlace().x, scorch.getPlace().z, scorch.getRadius(), strength);
      addEdgeFires(area, scorch, strength);
      scorch.setAge(scorch.getAge() + (seconds));
    }
    landMaterial.setInt("ScorchCount", count);
    landMaterial.setParam("Scorches", VarType.Vector4Array, places);
  }

  /**
   * Small fires around the burst ground. Where another place overlaps this one they are left out: they would burn in
   * the middle of the way.
   */
  private void addEdgeFires(LandScene.Area area, Scorch scorch, float strength) {
    if (strength < 0.15f) {
      return;
    }
    final int count = Math.min(MOST_EDGE_FIRES, Math.round(3.6f * scorch.getRadius()));
    for (int fire = 0; fire < count; fire++) {
      final int number = fire + MOST_EDGE_FIRES * scorch.getNumber();
      final float angle = FastMath.TWO_PI * (fire + 0.8f * Scatter.get(number, 7)) / count;
      final float away = scorch.getRadius() * (0.68f + 0.24f * Scatter.get(number, 8));
      final float x = scorch.getPlace().x + away * FastMath.cos(angle);
      final float z = scorch.getPlace().z + away * FastMath.sin(angle);
      if (x > area.left()
          && x < area.right()
          && z > area.top()
          && z < area.bottom()
          && surface.getHeight(x, z) > 0.05f
          && !isWithinOther(scorch, x, z)) {
        final float size = scorch.getRadius() * (0.06f + 0.09f * Scatter.get(number, 10));
        fires.addFire(new Vector3f(x, surface.getHeight(x, z), z), size * strength, Scatter.get(number, 9));
      }
    }
  }

  /**
   * Whether fire has bared the ground at a place, until it has cooled down.
   */
  boolean isBurnt(float x, float z) {
    return scorches.stream()
        .anyMatch(
            scorch ->
                FastMath.sqr(scorch.getPlace().x - x) + FastMath.sqr(scorch.getPlace().z - z)
                    < FastMath.sqr(scorch.getRadius()));
  }

  private boolean isWithinOther(Scorch scorch, float x, float z) {
    return scorches.stream()
        .anyMatch(
            other ->
                other != scorch
                    && FastMath.sqr(other.getPlace().x - x) + FastMath.sqr(other.getPlace().z - z)
                        < FastMath.sqr(0.7f * other.getRadius()));
  }

  private int takeNumber() {
    nextNumber = (nextNumber + 1) % 1000;
    return nextNumber;
  }

  /**
   * What a fire that moves leaves behind.
   */
  final class Trail {

    private final float radius;
    private final float lasting;
    private Scorch last;

    /**
     * lasting: how long the ground needs to cool down (seconds).
     */
    Trail(float radius, float lasting) {
      this.radius = radius;
      this.lasting = lasting;
    }

    /**
     * The fire is there now.
     */
    void burn(Vector3f place) {
      if (last == null || last.getPlace().distance(place) > DISTANCE * radius) {
        final float grown = last == null ? 0 : 0.6f;
        last = new Scorch(place.clone(), radius, lasting, takeNumber());
        last.setGrown(grown);
        if (getScorches().size() == MOST) {
          getScorches().removeFirst();
        }
        getScorches().addLast(last);
      }
      last.setGrown(Math.min(1, last.getGrown() + 0.05f));
      last.setAge(0);
    }
  }

  private static final class Scorch {

    private final Vector3f place;
    private final float radius;
    private final float lasting;
    private final int number;
    private float age;
    private float grown;

    Scorch(Vector3f place, float radius, float lasting, int number) {
      this.place = place;
      this.radius = radius;
      this.lasting = lasting;
      this.number = number;
    }

    private Vector3f getPlace() {
      return place;
    }

    private float getRadius() {
      return radius;
    }

    private float getLasting() {
      return lasting;
    }

    private int getNumber() {
      return number;
    }

    private float getAge() {
      return age;
    }

    private void setAge(float age) {
      this.age = age;
    }

    private float getGrown() {
      return grown;
    }

    private void setGrown(float grown) {
      this.grown = grown;
    }
  }

  private Deque<Scorch> getScorches() {
    return scorches;
  }
}
