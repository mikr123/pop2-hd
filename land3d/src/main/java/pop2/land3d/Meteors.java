package pop2.land3d;

import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Node;
import com.jme3.shader.VarType;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import pop2.gfx.LandScene;
import pop2.logic.ObjectKind;

/**
 * The rain of fire: burning rocks that come down aslant with a tail of flames and smoke, and what they do where they
 * hit: a blast, clods that fly away, a crater that burns for a while and cools down.
 */
final class Meteors {

  /**
   * The game lets a bomb hit so many ticks earlier for each level of the land.
   */
  private static final int TICKS_PER_LEVEL = 3;

  /**
   * Where a meteor is one tick before it hits, seen from there: up and to the right on the picture.
   */
  private static final Vector3f WAY_BACK = new Vector3f(0.125f, 0.30f, -0.125f);

  private static final float FOLLOW_PER_SECOND = 14;

  /**
   * One that vanishes so shortly before it hits (ticks) has hit: the game removes it at once when somebody burns.
   */
  private static final float NEARLY_THERE = 3;

  /**
   * More of them leave no crater. (Also in Land.frag.)
   */
  private static final int MOST_CRATERS = 24;

  private static final float CRATER_SECONDS = 16;
  private static final float COOLING_PER_SECOND = 0.45f;
  private static final float BURNING_SECONDS = 6;
  private static final float SMOKING_SECONDS = 9;
  private static final float WAVE_SECONDS = 0.55f;
  private static final float FLASH_SECONDS = 0.5f;
  private static final float FLASH_STRENGTH = 4.5f;

  private static final int CLODS = 16;
  private static final float CLOD_SECONDS = 0.95f;

  private final LandSurface surface;
  private final VolcanicGround volcanic;
  private final Fires fires;
  private final Material landMaterial;
  private final InstanceGroup clods;
  private final Node node = new Node("meteors");
  private final Map<Integer, Meteor> meteors = new HashMap<>();
  private final Deque<Impact> impacts = new ArrayDeque<>();

  /**
   * clodMaterial: that of the simple models.
   */
  Meteors(LandSurface surface, VolcanicGround volcanic, Fires fires, Material landMaterial, Material clodMaterial) {
    this.surface = surface;
    this.volcanic = volcanic;
    this.fires = fires;
    this.landMaterial = landMaterial;
    clods = new InstanceGroup("clods", DebrisModels.CLOD.create(), clodMaterial);
    clods.setShadowMode(ShadowMode.CastAndReceive);
    node.attachChild(clods);
  }

  Node getNode() {
    return node;
  }

  /**
   * Whether it is one of these. The bombs of a volcano are of the same kind, but come out of its crater.
   */
  static boolean isMeteor(LandScene.Foot foot, VolcanicGround volcanic) {
    return foot.body().kind() == ObjectKind.VOLCANO_BOMB && !volcanic.isInEruption((float) foot.x(), (float) foot.y());
  }

  void update(LandScene scene, float seconds) {
    clods.clear();
    for (final LandScene.Foot foot : scene.bodies()) {
      if (isMeteor(foot, volcanic)) {
        follow(scene, foot, seconds);
      }
    }
    meteors
        .values()
        .removeIf(
            meteor -> {
              if (!meteor.isSeen() && !meteor.isLanded() && meteor.getLeft() < NEARLY_THERE) {
                land(scene, meteor);
              }
              final boolean gone = !meteor.isSeen();
              meteor.setSeen(false);
              return gone;
            });
    meteors.values().stream().filter(meteor -> !meteor.isLanded()).forEach(this::show);
    impacts.forEach(impact -> impact.setAge(impact.getAge() + (seconds)));
    impacts.removeIf(impact -> impact.getAge() > CRATER_SECONDS);
    impacts.forEach(this::show);
    clods.finish();
    showCraters();
  }

  /**
   * The light of the impacts: places and strengths.
   */
  List<Vector4f> getFlashes() {
    final List<Vector4f> flashes = new ArrayList<>();
    for (final Impact impact : impacts) {
      if (impact.getAge() < FLASH_SECONDS && impact.getTarget() != Strikes.Target.WATER) {
        final float left = 1 - impact.getAge() / FLASH_SECONDS;
        flashes.add(
            new Vector4f(
                impact.getPlace().x,
                impact.getPlace().y + 0.6f,
                impact.getPlace().z,
                FLASH_STRENGTH * impact.getSize() * left));
      }
    }
    return flashes;
  }

  private void follow(LandScene scene, LandScene.Foot foot, float seconds) {
    final int step = foot.body().sequence() - Eruptions.BOMB_FALLS;
    // (before its first step it waits, high up)
    final boolean falling = step >= -4 && step < 4 * Eruptions.BOMB_TICKS;
    final float x = (float) foot.x();
    final float z = (float) foot.y();
    final float ground = Math.max(0, surface.getHeight(x, z));
    final float left =
        Math.max(0, Eruptions.BOMB_TICKS - step / 4f - TICKS_PER_LEVEL * ground / LandSurface.LEVEL_HEIGHT);
    Meteor meteor = meteors.get(foot.body().id());
    if (meteor == null || meteor.isLanded() && falling) {
      if (!falling) { // (it hit before this place came into view)
        return;
      }
      meteor = new Meteor(new Vector3f(x, ground, z), foot.body().id(), left);
      meteors.put(foot.body().id(), meteor);
    }
    meteor.setSeen(true);
    if (falling) {
      meteor.setAge(meteor.getAge() + (seconds));
      meteor.setLeft(
          meteor.getLeft() + ((left - meteor.getLeft()) * (1 - (float) Math.exp(-FOLLOW_PER_SECOND * seconds))));
    } else if (!meteor.isLanded()) {
      land(scene, meteor);
    }
  }

  private void land(LandScene scene, Meteor meteor) {
    meteor.setLanded(true);
    if (impacts.size() == MOST_CRATERS) {
      impacts.removeFirst();
    }
    impacts.addLast(new Impact(meteor, Strikes.findTarget(scene, surface, meteor.getGround())));
  }

  private void show(Meteor meteor) {
    // (it does not appear out of nothing)
    final float grown = Math.min(1, 0.25f + 3 * meteor.getAge());
    final Vector3f place =
        meteor.getGround().add(WAY_BACK.mult(meteor.getLeft())).addLocal(Strikes.getBeforeBuildings());
    fires.addMeteor(place, WAY_BACK, 0.235f * meteor.getSize() * grown, meteor.getShare());
  }

  private void show(Impact impact) {
    final Vector3f seen = impact.getPlace().add(Strikes.getBeforeBuildings());
    if (impact.getTarget() == Strikes.Target.WATER) {
      if (impact.getAge() < 0.9f) {
        fires.addSpray(impact.getPlace(), 0.62f * impact.getSize(), impact.getAge() / 0.9f, 40 * impact.getShare());
      }
      if (impact.getAge() < 2.5f) {
        fires.addSteam(impact.getPlace(), impact.getShare());
      }
      return;
    }
    fires.addBlast(seen, impact.getAge(), impact.getSize(), impact.getShare());
    final float smoking = 1 - impact.getAge() / SMOKING_SECONDS;
    if (smoking > 0) {
      fires.addDarkSmoke(impact.getPlace(), 0.34f * impact.getSize(), smoking, impact.getShare());
    }
    final float burning = 1 - impact.getAge() / BURNING_SECONDS;
    if (burning > 0) {
      fires.addFire(impact.getPlace(), 0.19f * impact.getSize() * FastMath.sqrt(burning), impact.getShare());
    }
    if (impact.getAge() < CLOD_SECONDS) {
      addClods(impact);
    }
  }

  private void addClods(Impact impact) {
    final float age = impact.getAge();
    for (int clod = 0; clod < CLODS; clod++) {
      final float number = clod * 12.9898f + 97 * impact.getShare();
      final float angle = 43.7f * FastMath.sin(number);
      final float away = (0.10f + (0.7f + 0.7f * FastMath.abs(FastMath.sin(7.3f * number))) * age) * impact.getSize();
      final float speed = 2.3f + 1.0f * FastMath.sin(3.1f * number);
      final float high = speed * age - 3.4f * age * age;
      if (high < -0.05f) {
        continue;
      }
      final float scale = impact.getSize() * (2.0f + 1.1f * FastMath.sin(5.3f * number));
      clods.add(
          impact.getPlace().x + away * FastMath.cos(angle),
          impact.getPlace().y + high,
          impact.getPlace().z + away * FastMath.sin(angle),
          number + 7 * age,
          scale,
          scale,
          2 * number + 9 * age,
          0,
          0.55f,
          0.50f,
          0.48f,
          0,
          0,
          0,
          0,
          0);
    }
  }

  private void showCraters() {
    final Vector4f[] places = createZeros();
    final Vector4f[] forms = createZeros();
    int count = 0;
    for (final Impact impact : impacts) {
      if (impact.getTarget() != Strikes.Target.WATER) {
        final float heat = (float) Math.exp(-COOLING_PER_SECOND * impact.getAge());
        final float mark = 1 - Blend.smoothStep(0.6f, 1, impact.getAge() / CRATER_SECONDS);
        places[count].set(impact.getPlace().x, impact.getPlace().z, heat, mark * Math.min(1, 10 * impact.getAge()));
        final float wave = Math.min(1, impact.getAge() / WAVE_SECONDS);
        forms[count].set(
            1.05f * impact.getSize(), 1.35f * impact.getSize() * FastMath.sqrt(wave), (1 - wave) * (1 - wave), 0);
        count++;
      }
    }
    landMaterial.setInt("CraterCount", count);
    landMaterial.setParam("Craters", VarType.Vector4Array, places);
    landMaterial.setParam("CraterForms", VarType.Vector4Array, forms);
  }

  private static Vector4f[] createZeros() {
    return Stream.generate(Vector4f::new).limit(MOST_CRATERS).toArray(Vector4f[]::new);
  }

  private static final class Meteor {

    /**
     * Where it will hit.
     */
    private final Vector3f ground;

    private final float share;
    private final float size;

    /**
     * Ticks until it hits.
     */
    private float left;

    private float age;
    private boolean landed;
    private boolean seen;

    Meteor(Vector3f ground, int id, float left) {
      this.ground = ground;
      this.left = left;
      final float mixed = 43758.547f * FastMath.sin(12.9898f * ground.x + 78.233f * ground.z + id);
      share = mixed - FastMath.floor(mixed);
      // (a few large ones among many small ones)
      size = 0.65f + 0.85f * share * share * share;
    }

    private Vector3f getGround() {
      return ground;
    }

    private float getShare() {
      return share;
    }

    private float getSize() {
      return size;
    }

    private float getLeft() {
      return left;
    }

    private void setLeft(float left) {
      this.left = left;
    }

    private float getAge() {
      return age;
    }

    private void setAge(float age) {
      this.age = age;
    }

    private boolean isLanded() {
      return landed;
    }

    private void setLanded(boolean landed) {
      this.landed = landed;
    }

    private boolean isSeen() {
      return seen;
    }

    private void setSeen(boolean seen) {
      this.seen = seen;
    }
  }

  private static final class Impact {

    private final Vector3f place;
    private final Strikes.Target target;
    private final float share;
    private final float size;
    private float age;

    Impact(Meteor meteor, Strikes.Target target) {
      place = meteor.getGround().clone();
      if (target == Strikes.Target.ROOF) {
        place.y += Strikes.ROOF_HEIGHT;
      }
      this.target = target;
      share = meteor.getShare();
      size = 0.75f + 0.35f * meteor.getSize();
    }

    private Vector3f getPlace() {
      return place;
    }

    private Strikes.Target getTarget() {
      return target;
    }

    private float getShare() {
      return share;
    }

    private float getSize() {
      return size;
    }

    private float getAge() {
      return age;
    }

    private void setAge(float age) {
      this.age = age;
    }
  }
}
