package pop2.land3d;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState.FaceCullMode;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Node;
import com.jme3.shader.VarType;
import com.jme3.texture.Texture2D;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.Stream;
import pop2.gfx.LandScene;
import pop2.logic.ObjectKind;

/**
 * Storm clouds with their rain and lightning, and what they do to the light on everything else.
 */
final class Weather {

  /**
   * More of them light and shade nothing. (Also in Sunlight.glsllib.)
   */
  private static final int MOST = 8;

  private static final float STORM_RADIUS = 1.25f;
  private static final float THUNDER_RADIUS = 1.75f;

  /**
   * A thunder cloud is alone: smaller ones around it make it as heavy as a storm.
   */
  private static final int THUNDER_PARTS = 5;

  private static final float SHADOW_DARKNESS = 0.42f;

  /**
   * Clouds so close count as one for the light (cells).
   */
  private static final float MERGED_DISTANCE = 1.6f;

  private static final float FLASH_STRENGTH = 5.5f;

  /**
   * How often lightning runs through a cloud, and for which part of the time it is seen.
   */
  private static final float CRACKLES_PER_SECOND = 0.28f;

  private static final float CRACKLE_SHINING = 0.08f;

  private static final float GATHER_SECONDS = 0.8f;

  /**
   * The game moves a cloud in steps: it follows softly.
   */
  private static final float FOLLOW_PER_SECOND = 5;

  private static final float FARTHEST_FOLLOWED = 4;

  private final LandSurface surface;
  private final Fires fires;
  private final InstanceGroup clouds;

  private final Lightning lightning;
  private final Strikes strikes;
  private final Material cloudMaterial;
  private final List<Material> lit;
  private final Node node = new Node("weather");
  private final Map<Integer, Storm> storms = new HashMap<>();
  private float time;

  /**
   * lit: the materials that Sunlight.glsllib gives their light.
   */
  Weather(
      LandSurface surface,
      Fires fires,
      Strikes strikes,
      AssetManager assets,
      Texture2D noise,
      Vector3f toSun,
      List<Material> lit) {
    this.surface = surface;
    this.fires = fires;
    this.strikes = strikes;
    this.lit = lit;
    cloudMaterial = new Material(assets, "pop2/land3d/Cloud.j3md");
    cloudMaterial.setTexture("Noise", noise);
    cloudMaterial.setVector3("ToSun", toSun);
    cloudMaterial.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
    SeeThrough.applyTo(cloudMaterial);
    cloudMaterial.getAdditionalRenderState().setDepthWrite(false);
    clouds = new InstanceGroup("clouds", Fires.createSquare(), cloudMaterial);
    clouds.setQueueBucket(Bucket.Transparent);
    clouds.setShadowMode(ShadowMode.Off);
    TransparentOrder.CLOUDS.applyTo(clouds);
    lightning = new Lightning(assets);
    node.attachChild(clouds);
    node.attachChild(lightning.getGeometry());
  }

  Node getNode() {
    return node;
  }

  Material getCloudMaterial() {
    return cloudMaterial;
  }

  static boolean isWeather(LandScene.Body body) {
    return switch (body.kind()) {
      case STORM_CLOUD, THUNDER_CLOUD, LIGHTNING -> true;
      default -> false;
    };
  }

  /**
   * otherFlashes: what else shines on the land for a moment, places and strengths.
   */
  void update(LandScene scene, List<Vector4f> otherFlashes, float seconds) {
    time += seconds;
    clouds.clear();
    lightning.clear();
    for (final LandScene.Foot foot : scene.bodies()) {
      if (isWeather(foot.body())) {
        final float ground = Math.max(0, surface.getHeight((float) foot.x(), (float) foot.y()));
        final Vector3f place =
            new Vector3f((float) foot.x(), ground + foot.body().lift() * SceneCamera.HEIGHT_OF_POINT, (float) foot.y());
        final Storm storm = storms.computeIfAbsent(foot.body().id(), id -> new Storm(foot.body(), place));
        storm.follow(foot.body(), place, ground, seconds);
        show(storm, scene);
      }
    }
    storms.values().removeIf(storm -> !storm.takeSeen());
    strikes.update(seconds);
    clouds.finish();
    lightning.finish();
    lightEverything(otherFlashes);
  }

  private void show(Storm storm, LandScene scene) {
    final float strength = storm.getStrength();
    final float crackle = storm.getCrackle();
    if (storm.getRadius() > 0) {
      final float light = Math.max(storm.getFlash(), crackle);
      addCloud(storm.getPlace(), storm.getRadius(), storm.getShare() * 40, strength, light);
      if (storm.isThunder()) {
        for (int part = 0; part < THUNDER_PARTS; part++) {
          final float angle = FastMath.TWO_PI * part / THUNDER_PARTS + 0.7f;
          final Vector3f aside =
              new Vector3f(0.95f * FastMath.cos(angle), 0.12f * (part % 2), 0.95f * FastMath.sin(angle));
          addCloud(
              storm.getPlace().add(aside),
              0.72f * storm.getRadius(),
              storm.getShare() * 40 + 2.3f * (part + 1),
              strength,
              0.4f * light);
        }
      }
      fires.addRain(scene.area(), storm.getPlace(), storm.getRadius(), storm.getGround(), strength, storm.getShare());
    }
    if (storm.getBolt() != 0) {
      // (it leaves the cloud at its lower side)
      final Vector3f from = storm.getPlace().add(0, -0.25f * storm.getRadius(), 0);
      final Strikes.Target target = Strikes.findTarget(scene, surface, storm.getPlace());
      final Vector3f to = new Vector3f(storm.getPlace().x, storm.getGround(), storm.getPlace().z);
      if (target == Strikes.Target.ROOF) {
        to.y += Strikes.ROOF_HEIGHT;
      }
      lightning.add(from, to.add(Strikes.getBeforeBuildings()), storm.getBoltSeed(), storm.getFlash());
      strikes.strike(to, target);
    }
    if (crackle > 0) {
      addCrackle(storm, crackle);
    }
  }

  private void addCloud(Vector3f place, float radius, float number, float strength, float light) {
    clouds.add(place.x, place.y, place.z, radius, number, strength, light, 0, 0, 0, 0, 0, 0, 0, 0, 0);
  }

  /**
   * Lightning that stays in the cloud, on the side that can be seen.
   */
  private void addCrackle(Storm storm, float strength) {
    final long seed = storm.getCrackleSeed();
    final SplittableRandom random = new SplittableRandom(seed);
    final Vector3f toRight = new Vector3f(FastMath.sqrt(0.5f), 0, -FastMath.sqrt(0.5f));
    final float side = random.nextBoolean() ? 1 : -1;
    final Vector3f middle = storm.getPlace().add(SceneCamera.getToEye().mult(0.5f * storm.getRadius()));
    final Vector3f from = middle.add(toRight.mult(-0.45f * side * storm.getRadius()));
    from.y += storm.getRadius() * (float) random.nextDouble(-0.1, 0.3);
    final Vector3f to = middle.add(toRight.mult(0.4f * side * storm.getRadius()));
    to.y += storm.getRadius() * (float) random.nextDouble(-0.35, 0.05);
    lightning.addCrackle(from, to, seed, strength);
  }

  private void lightEverything(List<Vector4f> otherFlashes) {
    final Vector4f[] shadows = createZeros();
    final Vector4f[] flashes = createZeros();
    int count = 0;
    for (final Storm storm : storms.values()) {
      final int near = findNear(shadows, count, storm.getPlace());
      if (near >= 0) { // (clouds close together throw one shadow)
        final Vector4f shadow = shadows[near];
        shadow.z = Math.max(shadow.z, 1.25f * storm.getRadius() + distance(shadow, storm.getPlace()));
        if (storm.getFlash() > flashes[near].w / FLASH_STRENGTH) {
          setFlash(flashes[near], storm);
        }
      } else if (count < MOST) {
        final float dark = storm.getRadius() > 0 ? SHADOW_DARKNESS * storm.getStrength() : 0;
        shadows[count].set(storm.getPlace().x, storm.getPlace().z, 1.25f * storm.getRadius(), dark);
        setFlash(flashes[count], storm);
        count++;
      }
    }
    for (final Vector4f flash : otherFlashes) {
      if (count < MOST) {
        shadows[count].set(flash.x, flash.z, 0, 0);
        flashes[count].set(flash);
        count++;
      }
    }
    for (final Material material : lit) {
      material.setInt("StormCount", count);
      material.setParam("Storms", VarType.Vector4Array, shadows);
      material.setParam("Flashes", VarType.Vector4Array, flashes);
    }
  }

  private static void setFlash(Vector4f flash, Storm storm) {
    flash.set(storm.getPlace().x, storm.getGround() + 0.7f, storm.getPlace().z, FLASH_STRENGTH * storm.getFlash());
  }

  /**
   * Which of the first shadows is close to a place, -1 for none.
   */
  private static int findNear(Vector4f[] shadows, int count, Vector3f place) {
    for (int index = 0; index < count; index++) {
      if (distance(shadows[index], place) < MERGED_DISTANCE) {
        return index;
      }
    }
    return -1;
  }

  private static float distance(Vector4f shadow, Vector3f place) {
    return FastMath.sqrt(FastMath.sqr(shadow.x - place.x) + FastMath.sqr(shadow.y - place.z));
  }

  private static Vector4f[] createZeros() {
    return Stream.generate(Vector4f::new).limit(MOST).toArray(Vector4f[]::new);
  }

  /**
   * One cloud, or only its lightning (radius 0).
   */
  private final class Storm {

    private final Vector3f place = new Vector3f();
    private final float radius;
    private final boolean thunder;
    private final float share;
    private float ground;
    private float age;
    private int bolt;
    private float flash;
    private boolean seen;

    Storm(LandScene.Body body, Vector3f place) {
      this.place.set(place);
      radius =
          body.kind() == ObjectKind.LIGHTNING
              ? 0
              : body.kind() == ObjectKind.THUNDER_CLOUD ? THUNDER_RADIUS : STORM_RADIUS;
      thunder = body.kind() == ObjectKind.THUNDER_CLOUD;
      share = Scatter.get(body.id());
    }

    void follow(LandScene.Body body, Vector3f target, float newGround, float seconds) {
      seen = true;
      age += seconds;
      ground = newGround;
      if (place.distance(target) > FARTHEST_FOLLOWED || radius == 0) {
        place.set(target);
      } else {
        place.interpolateLocal(target, 1 - (float) Math.exp(-FOLLOW_PER_SECOND * seconds));
      }
      bolt = body.bolt();
      final float flicker = 0.65f + 0.35f * FastMath.sin(getTime() * 71 + share * 9) * FastMath.sin(getTime() * 43);
      flash = bolt != 0 ? flicker : flash * (float) Math.exp(-7 * seconds);
    }

    private float getStrength() {
      return Math.min(1, age / GATHER_SECONDS);
    }

    /**
     * How bright lightning within the cloud is now.
     */
    private float getCrackle() {
      final float passed = getCracklesPassed();
      final float part = (passed - FastMath.floor(passed)) / CRACKLE_SHINING;
      return radius == 0 || part >= 1 ? 0 : (0.7f + 0.3f * FastMath.sin(getTime() * 67)) * FastMath.sqrt(1 - part);
    }

    private long getCrackleSeed() {
      return (long) getCracklesPassed() * 31 + (long) (share * 10007);
    }

    private float getCracklesPassed() {
      return CRACKLES_PER_SECOND * getTime() + 7 * share;
    }

    private long getBoltSeed() {
      return bolt * 31L + (long) (share * 1000) * 7919;
    }

    boolean takeSeen() {
      final boolean was = seen;
      seen = false;
      return was;
    }

    private Vector3f getPlace() {
      return place;
    }

    private float getRadius() {
      return radius;
    }

    private boolean isThunder() {
      return thunder;
    }

    private float getShare() {
      return share;
    }

    private float getGround() {
      return ground;
    }

    private int getBolt() {
      return bolt;
    }

    private float getFlash() {
      return flash;
    }
  }

  private float getTime() {
    return time;
  }
}
