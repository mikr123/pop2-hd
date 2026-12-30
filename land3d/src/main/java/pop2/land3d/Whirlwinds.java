package pop2.land3d;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState.FaceCullMode;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.shader.VarType;
import com.jme3.texture.Texture2D;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;
import pop2.gfx.LandScene;
import pop2.logic.ObjectKind;
import pop2.logic.Sequence;

/**
 * Whirlwinds: a funnel of cloud, the debris that circles in it, and the soil it tears up.
 */
final class Whirlwinds {

  /**
   * The shape of the funnel in cells. (Also in Whirlwind.frag.)
   */
  private static final float HEIGHT = 3.1f;

  private static final float FOOT_RADIUS = 0.17f;
  private static final float TOP_RADIUS = 1.25f;
  private static final float WIDENING = 1.9f;

  private static final float GROW_SECONDS = 0.9f;
  private static final float FOLLOW_PER_SECOND = 7;
  private static final float FARTHEST_FOLLOWED = 3;

  /**
   * The top comes so many seconds after the foot, but stays this near to it (cells).
   */
  private static final float LAG_SECONDS = 0.7f;

  private static final float FARTHEST_LAG = 0.85f;

  private static final int PIECES = 26;
  private static final float PIECES_PER_SECOND = 0.20f;

  /**
   * Torn soil: at most so many places at a time (also in Land.frag), how far apart, for how long.
   */
  private static final int MOST_SCARS = 24;

  private static final float SCAR_DISTANCE = 0.45f;
  private static final float SCAR_SECONDS = 11;
  private static final float SCAR_RADIUS = 1.05f;

  private final LandSurface surface;
  private final Material landMaterial;
  private final Material material;
  private final InstanceGroup funnels;

  /**
   * Tells the shadow filter how near the funnels are: it would draw the shadows on the land over them.
   */
  private final InstanceGroup funnelDepths;

  private final Map<DebrisModels, InstanceGroup> debris = new EnumMap<>(DebrisModels.class);
  private final Node node = new Node("whirlwinds");
  private final Map<Integer, Whirl> whirls = new HashMap<>();
  private final Deque<Scar> scars = new ArrayDeque<>();
  private float time;

  /**
   * debrisMaterial: that of the simple models.
   */
  Whirlwinds(
      LandSurface surface,
      AssetManager assets,
      Texture2D noise,
      Vector3f toSun,
      Material landMaterial,
      Material debrisMaterial) {
    this.surface = surface;
    this.landMaterial = landMaterial;
    material = createMaterial(assets, noise, toSun);
    SeeThrough.applyTo(material);
    material.getAdditionalRenderState().setDepthWrite(false);
    funnels = createFunnels(material, TransparentOrder.WHIRLWINDS);
    final Material depthMaterial = createMaterial(assets, noise, toSun);
    depthMaterial.setBoolean("OnlyDepth", true);
    depthMaterial.getAdditionalRenderState().setColorWrite(false);
    funnelDepths = createFunnels(depthMaterial, TransparentOrder.WHIRLWIND_DEPTHS);
    node.attachChild(funnels);
    node.attachChild(funnelDepths);
    for (final DebrisModels model : DebrisModels.values()) {
      final InstanceGroup group = new InstanceGroup("debris " + model, model.create(), debrisMaterial);
      group.setShadowMode(ShadowMode.CastAndReceive);
      debris.put(model, group);
      node.attachChild(group);
    }
  }

  private static Material createMaterial(AssetManager assets, Texture2D noise, Vector3f toSun) {
    final Material created = new Material(assets, "pop2/land3d/Whirlwind.j3md");
    created.setTexture("Noise", noise);
    created.setVector3("ToSun", toSun);
    created.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
    return created;
  }

  private static InstanceGroup createFunnels(Material material, TransparentOrder order) {
    final InstanceGroup group = new InstanceGroup("whirlwinds", createFoldedSquare(), material);
    group.setQueueBucket(Bucket.Transparent);
    group.setShadowMode(ShadowMode.Off);
    order.applyTo(group);
    return group;
  }

  /**
   * A square from -1 to 1 with a row of corners in its middle, where the shader folds it.
   */
  private static Mesh createFoldedSquare() {
    final Mesh mesh = new Mesh();
    mesh.setBuffer(Type.Position, 3, new float[] {-1, -1, 0, 1, -1, 0, -1, 0, 0, 1, 0, 0, -1, 1, 0, 1, 1, 0});
    mesh.setBuffer(Type.Index, 3, new short[] {0, 1, 3, 0, 3, 2, 2, 3, 5, 2, 5, 4});
    mesh.updateBound();
    return mesh;
  }

  Node getNode() {
    return node;
  }

  Material getMaterial() {
    return material;
  }

  static boolean isShown(LandScene.Body body) {
    return body.kind() == ObjectKind.WHIRLWIND;
  }

  /**
   * Where somebody is whom a whirlwind carries, given its foot.
   */
  static Vector3f getCarriedPlace(Vector3f foot, float share, float time) {
    final float high = 0.42f + 0.28f * share + 0.06f * FastMath.sin(1.7f * time + 40 * share);
    final float angle = 40 * share - 2.6f * time;
    final float away = getRadius(high) + 0.16f;
    return foot.add(away * FastMath.cos(angle), high * HEIGHT, away * FastMath.sin(angle));
  }

  private static float getRadius(float high) {
    return FOOT_RADIUS + (TOP_RADIUS - FOOT_RADIUS) * FastMath.pow(high, WIDENING);
  }

  void update(LandScene scene, float seconds) {
    time += seconds;
    funnels.clear();
    funnelDepths.clear();
    debris.values().forEach(InstanceGroup::clear);
    for (final LandScene.Foot foot : scene.bodies()) {
      if (isShown(foot.body())) {
        final Vector3f place = findPlace((float) foot.x(), (float) foot.y());
        whirls
            .computeIfAbsent(foot.body().id(), id -> new Whirl(foot.body(), place))
            .follow(place, foot.body().sequence() >= Sequence.WHIRLWIND_END, seconds);
      }
    }
    whirls.values().removeIf(whirl -> !whirl.isLeft(scene.area(), seconds));
    whirls.values().forEach(whirl -> show(whirl, scene.worldType()));
    funnels.finish();
    funnelDepths.finish();
    debris.values().forEach(InstanceGroup::finish);
    showScars(seconds);
  }

  private Vector3f findPlace(float x, float z) {
    return new Vector3f(x, Math.max(0, surface.getHeight(x, z)), z);
  }

  private void show(Whirl whirl, int worldType) {
    final float strength = Blend.smoothStep(0, 1, whirl.getStrength());
    final float size = 0.35f + 0.65f * strength;
    for (final InstanceGroup group : new InstanceGroup[] {funnels, funnelDepths}) {
      group.add(
          whirl.getPlace().x,
          whirl.getPlace().y,
          whirl.getPlace().z,
          size,
          40 * whirl.getShare(),
          strength,
          whirl.getLag().x,
          whirl.getLag().z,
          whirl.getWet(),
          0,
          0,
          0,
          0,
          0,
          0,
          0);
    }
    addDebris(whirl, size, strength, worldType);
  }

  /**
   * A place on the funnel, or beside it.
   */
  private Vector3f findOnFunnel(Whirl whirl, float size, float high, float angle, float beside) {
    final float away = getRadius(high) + beside;
    // (as the axis in the shader)
    final float number = 40 * whirl.getShare();
    final float sway = 0.20f * FastMath.sqrt(high);
    final float up = HEIGHT * high;
    return whirl
        .getPlace()
        .add(
            size
                * (whirl.getLag().x * high * high
                    + sway * FastMath.sin(1.3f * time + 2.6f * high + number)
                    + away * FastMath.cos(angle)),
            size * up,
            size
                * (whirl.getLag().z * high * high
                    + sway * FastMath.cos(1.1f * time + 3.1f * high + number)
                    + away * FastMath.sin(angle)));
  }

  /**
   * A piece has no memory: where it is follows from the time and its number.
   */
  private void addDebris(Whirl whirl, float size, float strength, int worldType) {
    final int pieces = (int) (PIECES * strength * (1 - 0.6f * whirl.getWet()));
    for (int piece = 0; piece < pieces; piece++) {
      final DebrisModels model = DebrisModels.choose(piece, worldType);
      final float passed = time * PIECES_PER_SECOND + piece * 0.618034f + whirl.getShare();
      final float age = passed - FastMath.floor(passed);
      final float number = Scatter.get(piece, 1);
      final float other = Scatter.get(piece, 2);
      final float high = 0.03f + (0.74f + 0.40f * Scatter.get(piece, 4)) * FastMath.pow(age, 0.42f);
      // (near the narrow foot it goes round faster)
      final float angle = FastMath.TWO_PI * number - 2.3f * time - 3.5f * (1 - age) * (1 - age);
      // (some float over the open top)
      final float over = Blend.smoothStep(0.92f, 1.02f, high) * (piece % 3 == 0 ? 0.9f : 0);
      final float beside = 0.14f + 0.55f * other + 0.35f * age * age - over;
      final Vector3f place = findOnFunnel(whirl, size, high, angle, beside);
      final float shown = Math.min(1, 7 * Math.min(age, 1 - age));
      final float scale = shown * size * (0.90f + 0.70f * Scatter.get(piece, 3));
      final float tumbled = time * model.getTumbling();
      debris
          .get(model)
          .add(
              place.x,
              place.y,
              place.z,
              9 * number + 2.9f * tumbled * (0.5f + number),
              scale,
              scale,
              9 * other + 3.7f * tumbled * (0.4f + other),
              0,
              1,
              1,
              1,
              0,
              0,
              0,
              0,
              0);
    }
  }

  // -- torn soil -----------------------------------------------------------------------------------------------------

  private void showScars(float seconds) {
    scars.forEach(scar -> scar.setAge(scar.getAge() + (seconds)));
    scars.removeIf(scar -> scar.getAge() > SCAR_SECONDS);
    for (final Whirl whirl : whirls.values()) {
      if (whirl.getLastScar() == null || whirl.getWayFromLastScar() > SCAR_DISTANCE) {
        whirl.setLastScar(new Scar(whirl.getPlace().clone()));
        scars.addLast(whirl.getLastScar());
        if (scars.size() > MOST_SCARS) {
          scars.removeFirst();
        }
      }
      whirl.getLastScar().setAge(Math.min(whirl.getLastScar().getAge(), 1));
    }
    final Vector4f[] places = Stream.generate(Vector4f::new).limit(MOST_SCARS).toArray(Vector4f[]::new);
    int count = 0;
    for (final Whirl whirl : whirls.values()) {
      if (count < MOST_SCARS / 2) {
        places[count++].set(whirl.getPlace().x, whirl.getPlace().z, SCAR_RADIUS, whirl.getStrength());
      }
    }
    for (final Scar scar : scars) {
      if (count == MOST_SCARS) {
        break;
      }
      final float strength =
          Math.min(1, 2 * scar.getAge()) * (1 - Blend.smoothStep(0.4f, 1, scar.getAge() / SCAR_SECONDS));
      places[count++].set(scar.getPlace().x, scar.getPlace().z, SCAR_RADIUS, strength);
    }
    landMaterial.setInt("ScarCount", count);
    landMaterial.setParam("Scars", VarType.Vector4Array, places);
  }

  /**
   * A place where a whirlwind was.
   */
  private static final class Scar {

    private final Vector3f place;
    private float age;

    Scar(Vector3f place) {
      this.place = place;
    }

    private Vector3f getPlace() {
      return place;
    }

    private float getAge() {
      return age;
    }

    private void setAge(float age) {
      this.age = age;
    }
  }

  private final class Whirl {

    private final Vector3f place;
    private final float share;

    /**
     * How far the top is behind the foot.
     */
    private final Vector3f lag = new Vector3f();

    private float strength;
    private float wet;
    private boolean growing;
    private Scar lastScar;

    Whirl(LandScene.Body body, Vector3f place) {
      this.place = place.clone();
      share = Scatter.get(body.id());
      wet = isWater(place) ? 1 : 0;
    }

    void follow(Vector3f target, boolean ending, float seconds) {
      growing = !ending;
      final Vector3f before = place.clone();
      if (place.distance(target) > FARTHEST_FOLLOWED) {
        place.set(target);
        lastScar = null;
      } else {
        place.interpolateLocal(target, 1 - (float) Math.exp(-FOLLOW_PER_SECOND * seconds));
        final Vector3f wanted = before.subtractLocal(place).multLocal(LAG_SECONDS / Math.max(seconds, 0.001f));
        wanted.y = 0;
        if (wanted.length() > FARTHEST_LAG) {
          wanted.normalizeLocal().multLocal(FARTHEST_LAG);
        }
        lag.interpolateLocal(wanted, 1 - (float) Math.exp(-1.5f * seconds));
      }
      wet += ((isWater(place) ? 1 : 0) - wet) * Math.min(1, 4 * seconds);
    }

    private boolean isWater(Vector3f where) {
      return getSurface().getHeight(where.x, where.z) <= 0;
    }

    /**
     * It dies down when the game has ended it, even if it tells no more of it; false when nothing of it is left.
     */
    private boolean isLeft(LandScene.Area area, float seconds) {
      final float change = seconds / GROW_SECONDS;
      strength = FastMath.clamp(strength + (growing ? change : -change), 0, 1);
      growing = false;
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

    private Vector3f getLag() {
      return lag;
    }

    private float getStrength() {
      return strength;
    }

    private float getWet() {
      return wet;
    }

    private float getWayFromLastScar() {
      return lastScar.getPlace().distance(place);
    }

    private Scar getLastScar() {
      return lastScar;
    }

    private void setLastScar(Scar lastScar) {
      this.lastScar = lastScar;
    }
  }

  private LandSurface getSurface() {
    return surface;
  }
}
