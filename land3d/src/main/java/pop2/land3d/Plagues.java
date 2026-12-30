package pop2.land3d;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState.FaceCullMode;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Node;
import com.jme3.texture.Texture2D;
import java.util.HashMap;
import java.util.Map;

/**
 * The plague around a person or house: fog over the ground, swathes of it that wind upwards and carry insects, and a
 * vulture that circles above and leaves when there is nothing left to wait for.
 */
final class Plagues {

  private static final float COMING_SECONDS = 1.6f;
  private static final float LEAVING_SECONDS = 2.2f;

  /**
   * Around things nearer to each other than this one vulture circles for all; it takes a little more to part them, or a
   * bird would come and go all the time.
   */
  private static final float SHARED = 0.7f;

  private static final float PARTED = 1.1f;

  /**
   * From tip to tip.
   */
  private static final float WINGSPAN = 1.45f;

  private static final float CIRCLE = 0.70f;
  private static final float ABOVE = 0.95f;
  private static final float FLIGHT_SPEED = 1.05f;
  private static final float BANK = 0.42f;

  /**
   * How far away it is when it comes or goes.
   */
  private static final float FAR_UP = 2.6f;

  private static final float FAR_ASIDE = 1.8f;

  /**
   * It beats its wings only now and then.
   */
  private static final float BEATS_EVERY = 4.6f;

  private static final float BEATING_SECONDS = 1.3f;

  private static final float BIG = 0.5f;
  private static final int SWATHES_OF_HOUSE = 6;
  private static final int SWATHES_OF_PERSON = 4;
  private static final float SWATHE_PACE = 0.19f;

  /**
   * What the presentation remembers of one that is ill.
   */
  private static final class Haunt {

    private final Vector3f place;
    private float radius;
    private float height;
    private final float share;
    private boolean seen = true;
    private float strength;
    private boolean circled;
    private float near;

    /**
     * The way of the vulture: it changes slowly, also when a small thing takes the place of a big one.
     */
    private float circle;

    private float above;
    private float turned;

    Haunt(Vector3f place, float radius, float height, float share) {
      this.place = place.clone();
      this.share = share;
      circle = findCircle(radius);
      above = height;
      turned = FastMath.TWO_PI * share;
    }

    private Vector3f getPlace() {
      return place;
    }

    private float getRadius() {
      return radius;
    }

    private void setRadius(float radius) {
      this.radius = radius;
    }

    private float getHeight() {
      return height;
    }

    private void setHeight(float height) {
      this.height = height;
    }

    private float getShare() {
      return share;
    }

    private boolean isSeen() {
      return seen;
    }

    private void setSeen(boolean seen) {
      this.seen = seen;
    }

    private float getStrength() {
      return strength;
    }

    private void setStrength(float strength) {
      this.strength = strength;
    }

    private boolean isCircled() {
      return circled;
    }

    private void setCircled(boolean circled) {
      this.circled = circled;
    }

    private float getNear() {
      return near;
    }

    private void setNear(float near) {
      this.near = near;
    }

    private float getCircle() {
      return circle;
    }

    private void setCircle(float circle) {
      this.circle = circle;
    }

    private float getAbove() {
      return above;
    }

    private void setAbove(float above) {
      this.above = above;
    }

    private float getTurned() {
      return turned;
    }

    private void setTurned(float turned) {
      this.turned = turned;
    }
  }

  private final Fires fires;
  private final InstanceGroup swathes;
  private final InstanceGroup vultures;
  private final Node node = new Node("plagues");
  private final Map<Integer, Haunt> haunts = new HashMap<>();
  private float time;
  private float seconds;

  Plagues(Fires fires, AssetManager assets, Texture2D noise, Material modelMaterial) {
    this.fires = fires;
    final Material material = new Material(assets, "pop2/land3d/Miasma.j3md");
    material.setTexture("Noise", noise);
    material.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
    material.getAdditionalRenderState().setDepthWrite(false);
    SeeThrough.applyTo(material);
    swathes = new InstanceGroup("swathes", Winds.createStrip(), material);
    swathes.setQueueBucket(Bucket.Transparent);
    swathes.setShadowMode(ShadowMode.Off);
    TransparentOrder.MIASMAS.applyTo(swathes);
    vultures = new InstanceGroup("vultures", VultureModel.create(), modelMaterial);
    vultures.setShadowMode(ShadowMode.CastAndReceive);
    node.attachChild(swathes);
    node.attachChild(vultures);
  }

  Node getNode() {
    return node;
  }

  void begin(boolean otherMap, float newSeconds) {
    seconds = newSeconds;
    time += seconds;
    if (otherMap) {
      haunts.clear();
    }
    haunts.values().forEach(haunt -> haunt.setSeen(false));
    swathes.clear();
    vultures.clear();
  }

  /**
   * One that is ill, by its number; radius and height: how much room it takes.
   */
  void add(int number, Vector3f place, float radius, float height, float share) {
    final Haunt haunt = haunts.computeIfAbsent(number, unknown -> new Haunt(place, radius, height, share));
    haunt.setSeen(true);
    haunt.setRadius(radius);
    haunt.setHeight(height);
    // (the bird follows a little behind)
    final float following = haunt.getPlace().distance(place) > PARTED ? 1 : Math.min(1, 3 * seconds);
    haunt.getPlace().interpolateLocal(place, following);
    haunt.setCircle(haunt.getCircle() + (following * (findCircle(radius) - haunt.getCircle())));
    haunt.setAbove(haunt.getAbove() + (following * (height - haunt.getAbove())));
    fires.addPlague(place, radius, height, haunt.getStrength(), share);
    addSwathes(place, haunt);
  }

  void finish() {
    haunts.values().removeIf(haunt -> !haunt.isSeen() && haunt.getNear() <= 0);
    for (final Haunt haunt : haunts.values()) {
      haunt.setStrength(Math.min(1, haunt.getStrength() + seconds / COMING_SECONDS));
      haunt.setCircled(haunt.isSeen() && !isShared(haunt));
      haunt.setNear(
          FastMath.saturate(
              haunt.getNear() + (haunt.isCircled() ? seconds / COMING_SECONDS : -seconds / LEAVING_SECONDS)));
      if (haunt.getNear() > 0) {
        addVulture(haunt);
      }
    }
    swathes.finish();
    vultures.finish();
  }

  private boolean isShared(Haunt haunt) {
    final float apart = haunt.isCircled() ? SHARED : PARTED;
    return haunts.values().stream()
        .anyMatch(other -> other != haunt && other.isCircled() && other.getPlace().distance(haunt.getPlace()) < apart);
  }

  private static float findCircle(float radius) {
    return CIRCLE + 0.45f * radius;
  }

  private void addVulture(Haunt haunt) {
    haunt.setTurned((haunt.getTurned() + seconds * FLIGHT_SPEED / haunt.getCircle()) % FastMath.TWO_PI);
    final float far = FastMath.sqr(1 - Blend.smoothStep(0, 1, haunt.getNear()));
    final float circle = haunt.getCircle() + FAR_ASIDE * far;
    final float size = WINGSPAN * Blend.smoothStep(0, 0.18f, haunt.getNear());
    final float rise =
        haunt.getAbove() + ABOVE + 0.10f * FastMath.sin(0.8f * time + 20 * haunt.getShare()) + FAR_UP * far;
    final float beating = (time + 9 * haunt.getShare()) % BEATS_EVERY;
    final float effort =
        Blend.smoothStep(0, 0.25f, beating) * (1 - Blend.smoothStep(BEATING_SECONDS - 0.4f, BEATING_SECONDS, beating));
    final float beat = 10.5f * beating;
    vultures.add(
        haunt.getPlace().x + circle * FastMath.cos(haunt.getTurned()),
        haunt.getPlace().y + rise - VultureModel.HEIGHT * size,
        haunt.getPlace().z + circle * FastMath.sin(haunt.getTurned()),
        -haunt.getTurned(),
        size,
        size,
        0,
        0,
        1,
        1,
        1,
        0,
        0.20f + 0.50f * effort * FastMath.sin(beat),
        0.10f + 0.42f * effort * FastMath.sin(beat - 0.9f),
        BANK,
        0);
  }

  private void addSwathes(Vector3f place, Haunt haunt) {
    final int count = haunt.getRadius() > BIG ? SWATHES_OF_HOUSE : SWATHES_OF_PERSON;
    for (int swathe = 0; swathe < count; swathe++) {
      final float passed = time * SWATHE_PACE + 13 * haunt.getShare() + (float) swathe / count;
      final int life = (int) passed;
      final int own = (int) (4096 * haunt.getShare()) + 7 * swathe;
      swathes.add(
          place.x,
          place.y,
          place.z,
          haunt.getRadius() * (0.95f + 0.45f * Scatter.get(own, life % 4096, 301)),
          passed - life,
          60 * Scatter.get(own, life % 4096, 302),
          haunt.getHeight() * (0.55f + 0.75f * Scatter.get(own, life % 4096, 303)),
          haunt.getStrength(),
          Scatter.get(own, life % 4096, 304) < 0.5f ? -1 : 1,
          0,
          0,
          0,
          0,
          0,
          0,
          0);
    }
  }
}
