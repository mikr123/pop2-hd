package pop2.land3d;

import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.shader.VarType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import pop2.gfx.LandScene;
import pop2.logic.Position;
import pop2.logic.Tile;

/**
 * Whirlpools: the shader of the sea draws the funnel, here is where it is, and the spray. The game knows a whirlpool
 * only by its tiles.
 */
final class Whirlpools {

  private static final int CELLS_OF_BLOCK = 4;

  /**
   * The cells of the block clockwise, beginning at the back.
   */
  private static final int[] CELL_X = {0, 1, 1, 0};

  private static final int[] CELL_Z = {0, 0, 1, 1};

  /**
   * At most so many are shown, and the shape of the funnel in cells. (Also in Whirlpool.glsllib.)
   */
  private static final int MOST = 8;

  private static final float RADIUS = 2.6f;
  private static final float DEPTH = 1.9f;
  private static final float CORE = 0.20f;

  /**
   * How far along the ground the eye's ray gets while it sinks by 1.
   */
  private static final float RAY_ALONG = SceneCamera.getToEye().x / SceneCamera.getToEye().y;

  private static final float GROW_SECONDS = 1.1f;

  /**
   * It moves by a whole cell at a time, which is shown as drifting.
   */
  private static final float FOLLOW_PER_SECOND = 1.6f;

  private static final float FARTHEST_FOLLOWED = 2.5f;

  private static final int DROPS = 150;

  private final LandSurface surface;
  private final Fires fires;
  private final Material seaMaterial;
  private final List<Pool> pools = new ArrayList<>();
  private float time;

  Whirlpools(LandSurface surface, Fires fires, Material seaMaterial) {
    this.surface = surface;
    this.fires = fires;
    this.seaMaterial = seaMaterial;
  }

  static boolean isDrawn(int tile) {
    return tile >= Tile.WHIRLPOOL && tile <= Tile.WHIRLPOOL_LAST;
  }

  void update(LandScene scene, float seconds) {
    time += seconds;
    final List<Pool> unmatched = new ArrayList<>(pools);
    for (final Middle middle : findMiddles(scene.tiles())) {
      final Pool known =
          unmatched.stream()
              .filter(pool -> pool.getDistance(middle) < FARTHEST_FOLLOWED)
              .min(Comparator.comparingDouble(pool -> pool.getDistance(middle)))
              .orElse(null);
      if (known == null) {
        pools.add(new Pool(middle));
      } else {
        unmatched.remove(known);
        known.follow(middle, seconds);
      }
    }
    unmatched.forEach(pool -> pool.setStrength(pool.getStrength() - (seconds / GROW_SECONDS)));
    pools.removeIf(pool -> pool.getStrength() < 0);
    final List<Pool> visible = pools.stream().filter(pool -> pool.isIn(scene.area())).limit(MOST).toList();
    final Vector4f[] places = Stream.generate(Vector4f::new).limit(MOST).toArray(Vector4f[]::new);
    for (int index = 0; index < visible.size(); index++) {
      final Pool pool = visible.get(index);
      places[index].set(pool.getX(), pool.getZ(), pool.getShownStrength(), pool.getShare());
      addDrops(pool, scene.area());
    }
    seaMaterial.setInt("PoolCount", visible.size());
    seaMaterial.setParam("Pools", VarType.Vector4Array, places);
  }

  /**
   * The middle of a block.
   */
  private record Middle(int x, int z) {
  }

  /**
   * (Land or another whirlpool may cover some cells of a block.)
   */
  private static Set<Middle> findMiddles(int[] tiles) {
    final Set<Middle> middles = new LinkedHashSet<>();
    for (int number = 0; number < tiles.length; number++) {
      if (isDrawn(tiles[number])) {
        final int cell = (tiles[number] - Tile.WHIRLPOOL) % CELLS_OF_BLOCK;
        middles.add(
            new Middle(number % Position.MAP_CELLS - CELL_X[cell] + 1, number / Position.MAP_CELLS - CELL_Z[cell] + 1));
      }
    }
    return middles;
  }

  private static float getDepth(float away, float strength) {
    return strength * DEPTH * CORE / (away * away + CORE) * (1 - Blend.smoothStep(0.35f * RADIUS, RADIUS, away));
  }

  /**
   * Where something on the water of the funnel is drawn. The sea is drawn as a plane, which would hide what is below
   * it: so the thing comes nearer to the eye, up to that plane, and is seen at the same place of the picture.
   */
  private static Vector3f findOnWater(Pool pool, float angle, float away) {
    final float nearer = RAY_ALONG * getDepth(away, pool.getShownStrength());
    return new Vector3f(
        pool.getX() + away * FastMath.cos(angle) + nearer, 0, pool.getZ() + away * FastMath.sin(angle) + nearer);
  }

  private boolean isOpenWater(LandScene.Area area, float x, float z) {
    return x > area.left()
        && x < area.right()
        && z > area.top()
        && z < area.bottom()
        && surface.getHeight(x, z) < -0.06f;
  }

  /**
   * Drops torn off the arms of foam.
   */
  private void addDrops(Pool pool, LandScene.Area area) {
    for (int drop = 0; drop < DROPS; drop++) {
      final float passed = time * (1.1f + 0.7f * Scatter.get(drop, 3)) + drop * 0.618034f + pool.getShare();
      final float age = passed - FastMath.floor(passed);
      // (every one flies elsewhere the next time)
      final int number = drop + DROPS * (int) (passed % 100);
      final float away = 0.60f + 1.15f * Scatter.get(number, 4);
      final float angle = FastMath.TWO_PI * Scatter.get(number, 5) - 0.7f * age;
      final Vector3f place = findOnWater(pool, angle, away);
      if (isOpenWater(area, place.x, place.z)) {
        final float size = 0.009f + 0.015f * Scatter.get(number, 6) * Scatter.get(number, 8);
        place.y += (0.5f + 0.9f * Scatter.get(number, 7)) * age * (1 - age);
        fires.addDrop(place, size * pool.getShownStrength(), age);
      }
    }
  }

  /**
   * Where somebody is whom a whirlpool pulls down, given the place of the game and for how long already.
   */
  Vector3f findSwallowed(Vector3f given, float share, float seconds) {
    final Pool pool =
        pools.stream()
            .min(Comparator.comparingDouble(each -> Math.hypot(given.x - each.getX(), given.z - each.getZ())))
            .filter(nearest -> Math.hypot(given.x - nearest.getX(), given.z - nearest.getZ()) < RADIUS)
            .orElse(null);
    if (pool == null) {
      return given;
    }
    final float away = 0.75f + 0.35f * (float) Math.exp(-0.5f * seconds);
    final float start = FastMath.atan2(given.z - pool.getZ(), given.x - pool.getX());
    return findOnWater(pool, start - 1.5f * seconds + 0.6f * share, away);
  }

  private static final class Pool {

    private final float share;
    private float x;
    private float z;
    private float strength;

    Pool(Middle middle) {
      x = middle.x();
      z = middle.z();
      share = Scatter.get(middle.x() + Position.MAP_CELLS * middle.z(), 0);
    }

    private double getDistance(Middle middle) {
      return Math.hypot(middle.x() - x, middle.z() - z);
    }

    void follow(Middle middle, float seconds) {
      strength = Math.min(1, strength + seconds / GROW_SECONDS);
      final float part = 1 - (float) Math.exp(-FOLLOW_PER_SECOND * seconds);
      x += part * (middle.x() - x);
      z += part * (middle.z() - z);
    }

    private float getShownStrength() {
      return Blend.smoothStep(0, 1, strength);
    }

    private boolean isIn(LandScene.Area area) {
      return x > area.left() - RADIUS
          && x < area.right() + RADIUS
          && z > area.top() - RADIUS
          && z < area.bottom() + RADIUS;
    }

    private float getShare() {
      return share;
    }

    private float getX() {
      return x;
    }

    private float getZ() {
      return z;
    }

    private float getStrength() {
      return strength;
    }

    private void setStrength(float strength) {
      this.strength = strength;
    }
  }
}
