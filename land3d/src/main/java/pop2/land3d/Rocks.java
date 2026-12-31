package pop2.land3d;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Node;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import pop2.gfx.LandScene;
import pop2.logic.Position;

/**
 * The rocks on the land. New ones (those of the batholith) push up through the ground: it bursts around them, dust
 * rises, stones roll away.
 */
final class Rocks {

  /**
   * How deep a new rock lies in the ground (points of the original's picture).
   */
  private static final float DEEPEST = 24;

  /**
   * The game lifts a rock in small jerks: how fast the picture follows, and how far it lags behind a rock that rises.
   */
  private static final float FOLLOWING = 4;

  private static final float USUAL_LAG = 0.5f;

  private static final float BURST_SECONDS = 0.6f;
  private static final float CLOSE_SECONDS = 7;
  private static final float DUST = 0.24f;

  private static final int ROLLING_STONES = 6;
  private static final float ROLL_SECONDS = 1.3f;

  private static final int CELLS = Position.MAP_CELLS;
  private static final int BYTES_PER_CELL = 4;

  private final LandSurface surface;
  private final Fires fires;
  private final Material material;
  private final Node node = new Node("rocks");
  private final InstanceGroup[] groups = new InstanceGroup[RockModels.VARIANTS];
  private final InstanceGroup stones;
  private final Map<Integer, Rock> rocks = new HashMap<>();
  private final ByteBuffer ground = BufferUtils.createByteBuffer(BYTES_PER_CELL * CELLS * CELLS);
  private final Image groundImage = new Image(Image.Format.RGBA8, CELLS, CELLS, ground, ColorSpace.Linear);
  private boolean otherMap;
  private float seconds;
  private float time;

  Rocks(LandSurface surface, Fires fires, AssetManager assets, Texture2D noise, Vector3f toSun, Material landMaterial) {
    this.surface = surface;
    this.fires = fires;
    material = new Material(assets, "pop2/land3d/Rock.j3md");
    material.setTexture("Noise", noise);
    material.setVector3("ToSun", toSun);
    for (int variant = 0; variant < groups.length; variant++) {
      groups[variant] = createGroup("rock" + variant, variant);
    }
    stones = new InstanceGroup("stones", RockModels.createStone(), material);
    stones.setShadowMode(ShadowMode.CastAndReceive);
    node.attachChild(stones);
    final Texture2D texture = new Texture2D(groundImage);
    texture.setMagFilter(Texture.MagFilter.Nearest);
    texture.setMinFilter(Texture.MinFilter.NearestNoMipMaps);
    landMaterial.setTexture("Rocks", texture);
  }

  private InstanceGroup createGroup(String name, int variant) {
    final InstanceGroup group = new InstanceGroup(name, RockModels.createRock(variant), material);
    group.setShadowMode(ShadowMode.CastAndReceive);
    node.attachChild(group);
    return group;
  }

  Node getNode() {
    return node;
  }

  Material getMaterial() {
    return material;
  }

  /**
   * otherMap: everything is to be there at once.
   */
  void begin(boolean otherMap, float seconds) {
    this.otherMap = otherMap;
    this.seconds = seconds;
    time += seconds;
    if (otherMap) {
      rocks.clear();
    }
    for (final InstanceGroup group : groups) {
      group.clear();
    }
    stones.clear();
    for (int index = 0; index < ground.capacity(); index++) {
      ground.put(index, (byte) 0);
    }
  }

  /**
   * Adds a rock. share: a random number of its own, 0 to 1.
   */
  void add(LandScene.Body body, Vector3f place, float share) {
    final Rock rock = rocks.computeIfAbsent(body.id(), id -> new Rock(body.form()));
    rock.follow(body.form(), otherMap, seconds);
    final float size = 0.92f + 0.16f * share;
    final float step = 0.3f;
    final float slopeX = surface.getRise(place.x, place.z, step, 0) / (2 * step);
    final float slopeZ = surface.getRise(place.x, place.z, 0, step) / (2 * step);
    final float shaking = 0.007f * rock.getRising();
    final boolean onLand = place.y > 0.02f;
    groups[Math.min((int) (share * groups.length), groups.length - 1)].add(
        place.x + shaking * FastMath.sin(41 * time + 60 * share),
        place.y,
        place.z + shaking * FastMath.sin(47 * time + 90 * share),
        17 * share,
        size,
        slopeX,
        slopeZ,
        share,
        rock.getDepth() * SceneCamera.HEIGHT_OF_POINT,
        onLand ? rock.getGrown() : 0,
        0,
        0,
        0,
        0,
        0,
        0);
    if (onLand) {
      markGround(rock, place);
      if (rock.getRising() > 0.05f) {
        fires.addGroundDust(place, DUST * rock.getRising() * (0.45f + 0.55f * rock.getDepth() / DEEPEST), share);
        addRollingStones(rock, place, share);
      }
    }
  }

  private void markGround(Rock rock, Vector3f place) {
    final int cellX = (int) place.x;
    final int cellZ = (int) place.z;
    final int index = BYTES_PER_CELL * (cellZ * CELLS + cellX);
    ground.put(index, Blend.toByte(place.x - cellX));
    ground.put(index + 1, Blend.toByte(place.z - cellZ));
    ground.put(index + 2, Blend.toByte(rock.getBurst()));
    ground.put(index + 3, Blend.toByte(rock.getGrown()));
  }

  /**
   * Stones that jump off the rock and roll away over the ground.
   */
  private void addRollingStones(Rock rock, Vector3f place, float share) {
    for (int stone = 0; stone < ROLLING_STONES; stone++) {
      final float turns = time / ROLL_SECONDS + (stone + share) / ROLLING_STONES;
      final int number = 8 * ((int) turns % 100) + stone;
      final float age = turns - FastMath.floor(turns);
      final int own = (int) (1000 * share);
      final float angle = FastMath.TWO_PI * Scatter.get(own, number, 1);
      final float away = 0.20f + (0.28f + 0.25f * Scatter.get(own, number, 2)) * (1 - FastMath.sqr(1 - age));
      final float x = place.x + away * FastMath.cos(angle);
      final float z = place.z + away * FastMath.sin(angle);
      // (lower with every jump)
      final float jump = 0.13f * (1 - age) * Math.abs(FastMath.cos(FastMath.PI * 2.5f * age));
      final float size =
          rock.getRising() * (0.014f + 0.018f * Scatter.get(own, number, 3)) * (1 - Blend.smoothStep(0.8f, 1, age));
      stones.add(
          x,
          surface.getHeight(x, z) + 0.6f * size + jump,
          z,
          9 * age + angle,
          size,
          0,
          0,
          share,
          0,
          1,
          0,
          0,
          0,
          0,
          0,
          0);
    }
  }

  void finish() {
    rocks.values().removeIf(rock -> !rock.takeSeen());
    for (final InstanceGroup group : groups) {
      group.finish();
    }
    stones.finish();
    groundImage.setUpdateNeeded();
  }

  /**
   * What the picture remembers of a rock.
   */
  private static final class Rock {

    private float depth;

    /**
     * 1 while the game lifts it
     */
    private float rising;

    /**
     * how far the ground around it has burst
     */
    private float burst;

    private boolean seen;

    Rock(float depth) {
      this.depth = depth;
    }

    private void follow(float wanted, boolean atOnce, float seconds) {
      seen = true;
      if (atOnce) {
        depth = wanted;
      }
      rising = FastMath.saturate((depth - wanted) / USUAL_LAG);
      depth += (wanted - depth) * Math.min(1, FOLLOWING * seconds);
      burst = FastMath.saturate(burst + (rising > 0.1f ? seconds / BURST_SECONDS : -seconds / CLOSE_SECONDS));
    }

    /**
     * How much of the earth around it has been thrown up: that comes first.
     */
    private float getGrown() {
      return FastMath.saturate(3 * (1 - depth / DEEPEST));
    }

    private boolean takeSeen() {
      final boolean was = seen;
      seen = false;
      return was;
    }

    private float getDepth() {
      return depth;
    }

    private float getRising() {
      return rising;
    }

    private float getBurst() {
      return burst;
    }
  }
}
