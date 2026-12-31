package pop2.land3d;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState.FaceCullMode;
import com.jme3.math.FastMath;
import com.jme3.math.Vector4f;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.shader.VarType;
import com.jme3.texture.Texture2D;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import pop2.gfx.LandScene;
import pop2.logic.WindFront;

/**
 * The winds that push everything over one side of the map: gusts one can see, leaves or snow or sand in the air. The
 * ground, the sea and the plants learn of them too and show them with their own shaders (Wind.glsllib).
 */
final class Winds {

  /**
   * As many as the shaders know.
   */
  private static final int MOST = 4;

  private static final float RISING_SECONDS = 0.8f;
  private static final float FADING_SECONDS = 1.2f;

  /**
   * How many there are at a time, for each cell shown.
   */
  private static final float GUSTS_PER_CELL = 0.26f;

  private static final int MOST_GUSTS = 260;
  private static final float LEAVES_PER_CELL = 2.2f;
  private static final int MOST_LEAVES = 1600;

  private static final int GUST_PIECES = 64;
  private static final float LEAF_SPEED = 5.5f;

  /**
   * How often each of them starts anew, per second.
   */
  private static final float GUST_PACE = 0.50f;

  private static final float LEAF_PACE = 0.55f;

  /**
   * What the presentation remembers of a wind.
   */
  private static final class Blowing {

    private final WindFront front;
    private float strength;

    Blowing(WindFront front) {
      this.front = front;
    }

    private WindFront getFront() {
      return front;
    }

    private float getStrength() {
      return strength;
    }

    private void setStrength(float strength) {
      this.strength = strength;
    }
  }

  private final LandSurface surface;
  private final List<Material> moved;
  private final InstanceGroup gusts;
  private final InstanceGroup leaves;
  private final Node node = new Node("winds");
  private final Map<Integer, Blowing> winds = new HashMap<>();
  private float time;
  private int picturesDrawn;

  /**
   * moved: the materials of what the wind moves.
   */
  Winds(LandSurface surface, AssetManager assets, Texture2D noise, List<Material> moved) {
    this.surface = surface;
    this.moved = moved;
    gusts = createGroup(assets, noise, createStrip(), false);
    leaves = createGroup(assets, noise, Fires.createSquare(), true);
  }

  private InstanceGroup createGroup(AssetManager assets, Texture2D noise, Mesh mesh, boolean ofLeaves) {
    final Material material = new Material(assets, "pop2/land3d/Wind.j3md");
    material.setTexture("Noise", noise);
    material.setBoolean("Leaves", ofLeaves);
    material.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
    material.getAdditionalRenderState().setDepthWrite(false);
    SeeThrough.applyTo(material);
    final InstanceGroup group = new InstanceGroup("winds", mesh, material);
    group.setQueueBucket(Bucket.Transparent);
    group.setShadowMode(ShadowMode.Off);
    TransparentOrder.WINDS.applyTo(group);
    node.attachChild(group);
    return group;
  }

  /**
   * A strip from 0 to 1 along x, from -1 to 1 along y, to be bent by the shader.
   */
  static Mesh createStrip() {
    final float[] places = new float[6 * (GUST_PIECES + 1)];
    final int[] corners = new int[6 * GUST_PIECES];
    for (int piece = 0; piece <= GUST_PIECES; piece++) {
      for (int side = 0; side < 2; side++) {
        places[6 * piece + 3 * side] = (float) piece / GUST_PIECES;
        places[6 * piece + 3 * side + 1] = 2 * side - 1;
      }
      if (piece < GUST_PIECES) {
        final int first = 2 * piece;
        System.arraycopy(
            new int[] {first, first + 1, first + 3, first, first + 3, first + 2}, 0, corners, 6 * piece, 6);
      }
    }
    final Mesh mesh = new Mesh();
    mesh.setBuffer(Type.Position, 3, places);
    mesh.setBuffer(Type.Index, 3, corners);
    mesh.updateBound();
    return mesh;
  }

  Node getNode() {
    return node;
  }

  void setWorldType(WorldLook look) {
    look.applyToWind(gusts.getMaterial());
    look.applyToWind(leaves.getMaterial());
  }

  void update(LandScene scene, boolean otherMap, float seconds) {
    time += seconds;
    follow(scene.winds(), otherMap, seconds);
    tellMaterials();
    gusts.clear();
    leaves.clear();
    if (picturesDrawn < JmeLandEngine.PREPARED) {
      picturesDrawn++;
      addUnseen(scene.area());
    }
    for (final Blowing wind : winds.values()) {
      addGusts(scene.area(), wind);
      addLeaves(scene.area(), wind);
    }
    gusts.finish();
    leaves.finish();
  }

  private void follow(Map<Integer, WindFront> fronts, boolean otherMap, float seconds) {
    if (otherMap) {
      winds.clear();
    }
    fronts.forEach(
        (number, front) -> {
          final Blowing known = winds.get(number);
          if (known == null && winds.size() < MOST || known != null && !known.getFront().equals(front)) {
            winds.put(number, new Blowing(front));
          }
        });
    winds.forEach(
        (number, wind) ->
            wind.setStrength(
                wind.getStrength()
                    + (fronts.containsKey(number) ? seconds / RISING_SECONDS : -seconds / FADING_SECONDS)));
    winds.values().removeIf(wind -> wind.getStrength() <= 0);
    winds.values().forEach(wind -> wind.setStrength(Math.min(1, wind.getStrength())));
  }

  private void tellMaterials() {
    final Vector4f[] told = new Vector4f[MOST];
    Arrays.setAll(told, index -> new Vector4f());
    int count = 0;
    for (final Blowing wind : winds.values()) {
      told[count++].set(wind.getFront().stepX(), wind.getFront().stepY(), wind.getFront().start(), wind.getStrength());
    }
    for (final Material material : moved) {
      material.setInt("WindCount", count);
      material.setParam("Winds", VarType.Vector4Array, told);
    }
  }

  /**
   * Where a flag points to: the wind turns it from its usual heading.
   */
  float turnFlag(float x, float z, float usual) {
    float alongX = FastMath.sin(usual);
    float alongZ = FastMath.cos(usual);
    for (final Blowing wind : winds.values()) {
      if (isReached(wind.getFront(), x, z)) {
        alongX += 6 * wind.getStrength() * wind.getFront().stepX();
        alongZ += 6 * wind.getStrength() * wind.getFront().stepY();
      }
    }
    return FastMath.atan2(alongX, alongZ);
  }

  private static boolean isReached(WindFront front, float x, float z) {
    return front.stepX() * x + front.stepY() * z >= front.start();
  }

  /**
   * The graphics card is to translate the shaders in the pictures that nobody sees yet, as for the papal magnets.
   */
  private void addUnseen(LandScene.Area area) {
    final float x = 0.5f * (area.left() + area.right());
    final float z = 0.5f * (area.top() + area.bottom());
    final float height = surface.getHeight(x, z) + 1;
    gusts.add(x, z, 1, 0, height, height, height, 0, 3, 0.2f, 0.5f, 0, 0, 0, 0, 0);
    leaves.add(x, height, z, 0.2f, 0.5f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
  }

  // -- gusts ---------------------------------------------------------------------------------------------------------

  private static int count(LandScene.Area area, float perCell, int most) {
    return Math.min(most, (int) (perCell * (area.right() - area.left()) * (area.bottom() - area.top())));
  }

  /**
   * A place that differs from one life of a gust or leaf to the next (0 to 1).
   */
  private static float scatter(int number, int life, int purpose) {
    return Scatter.get(number, life % 4096, purpose);
  }

  private void addGusts(LandScene.Area area, Blowing wind) {
    final int count = count(area, GUSTS_PER_CELL, MOST_GUSTS);
    for (int gust = 0; gust < count; gust++) {
      final float passed = time * GUST_PACE + gust * 0.618034f;
      final int life = (int) passed;
      final float length = 4.5f + 4 * scatter(gust, life, 203);
      final float x =
          pick(area.left(), area.right(), scatter(gust, life, 201)) - 0.5f * length * wind.getFront().stepX();
      final float z =
          pick(area.top(), area.bottom(), scatter(gust, life, 202)) - 0.5f * length * wind.getFront().stepY();
      if (!isReached(wind.getFront(), x, z)) {
        continue;
      }
      final boolean curled = scatter(gust, life, 207) < 0.34f;
      final float lift = 0.30f + 1.15f * scatter(gust, life, 204);
      gusts.add(
          x,
          z,
          wind.getFront().stepX(),
          wind.getFront().stepY(),
          getHeight(wind.getFront(), x, z, 0) + lift,
          getHeight(wind.getFront(), x, z, 0.5f * length) + lift,
          getHeight(wind.getFront(), x, z, length) + lift,
          passed - life,
          length,
          curled ? 0.07f : 0.10f + 0.20f * scatter(gust, life, 205),
          60 * scatter(gust, life, 206),
          wind.getStrength(),
          curled ? 0.34f + 0.20f * scatter(gust, life, 208) : 0,
          0,
          0,
          0);
    }
  }

  private static float pick(int from, int to, float share) {
    return from + (to - from) * share;
  }

  private float getHeight(WindFront front, float x, float z, float away) {
    return Math.max(0, surface.getHeight(x + away * front.stepX(), z + away * front.stepY()));
  }

  // -- leaves, snow, sand --------------------------------------------------------------------------------------------

  private void addLeaves(LandScene.Area area, Blowing wind) {
    final int count = count(area, LEAVES_PER_CELL, MOST_LEAVES);
    for (int leaf = 0; leaf < count; leaf++) {
      final float passed = time * LEAF_PACE + leaf * 0.618034f;
      final int life = (int) passed;
      final float age = passed - life;
      final float number = 60 * scatter(leaf, life, 214);
      final float speed = LEAF_SPEED * (0.7f + 0.6f * scatter(leaf, life, 213)) / LEAF_PACE;
      final float along = speed * (age - 0.5f);
      final float aside = 0.35f * FastMath.sin(5 * age + number);
      final float x =
          pick(area.left(), area.right(), scatter(leaf, life, 211))
              + along * wind.getFront().stepX()
              + aside * wind.getFront().stepY();
      final float z =
          pick(area.top(), area.bottom(), scatter(leaf, life, 212))
              + along * wind.getFront().stepY()
              + aside * wind.getFront().stepX();
      if (!isReached(wind.getFront(), x, z)) {
        continue;
      }
      final float hop = FastMath.abs(FastMath.sin(6 * age + number));
      final float lift = 0.06f + (0.25f + 0.9f * scatter(leaf, life, 215)) * hop;
      leaves.add(
          x,
          Math.max(0, surface.getHeight(x, z)) + lift,
          z,
          0.6f + 0.8f * scatter(leaf, life, 216),
          age,
          number,
          wind.getStrength(),
          scatter(leaf, life, 217),
          0,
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
