package pop2.land3d;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import pop2.gfx.LandScene;
import pop2.logic.Position;
import pop2.logic.Tile;

/**
 * The cracks of earthquakes. The game knows for whole cells which way a crack takes and how wide it is (three steps);
 * here they burst open and close bit by bit. Fault.glsllib knows their shape, Land.frag leaves them out of the ground
 * and Fault.frag shows what is inside.
 */
final class Faults {

  private static final int WAYS = 8;

  /**
   * How far a crack of each width is open.
   */
  private static final float[] OPEN = {0.26f, 0.62f, 1};

  /**
   * The sides of a cell that a crack leads to.
   */
  private enum Side {

    LEFT(-1, 0),
    RIGHT(1, 0),
    BACK(0, -1),
    FRONT(0, 1);

    private final int stepX;
    private final int stepZ;

    Side(int stepX, int stepZ) {
      this.stepX = stepX;
      this.stepZ = stepZ;
    }

    private boolean isOpposite(Side other) {
      return stepX == -other.stepX && stepZ == -other.stepZ;
    }

    private int getStepX() {
      return stepX;
    }

    private int getStepZ() {
      return stepZ;
    }
  }

  /**
   * (The numbers are those of Fault.glsllib.)
   */
  private enum Way {

    NONE(null, null),
    ALONG_Z(Side.BACK, Side.FRONT),
    ALONG_X(Side.LEFT, Side.RIGHT),
    RIGHT_FRONT(Side.RIGHT, Side.FRONT),
    LEFT_BACK(Side.LEFT, Side.BACK),
    RIGHT_BACK(Side.RIGHT, Side.BACK),
    LEFT_FRONT(Side.LEFT, Side.FRONT);

    private final Side first;
    private final Side second;

    Way(Side first, Side second) {
      this.first = first;
      this.second = second;
    }

    private boolean isOppositeTo(Side side) {
      return this != NONE && (first.isOpposite(side) || second.isOpposite(side));
    }

    private Side getFirst() {
      return first;
    }

    private Side getSecond() {
      return second;
    }
  }

  private static final List<Way> WAY_OF_TILE =
      List.of(
          Way.ALONG_Z,
          Way.ALONG_Z,
          Way.ALONG_X,
          Way.ALONG_X,
          Way.RIGHT_FRONT,
          Way.LEFT_BACK,
          Way.RIGHT_BACK,
          Way.LEFT_FRONT);

  private static final int CELLS = Position.MAP_CELLS;
  private static final int BYTES_PER_CELL = 4;
  private static final float OPENING_PER_SECOND = 1.5f;
  private static final float CLOSING_PER_SECOND = 2.2f;

  /**
   * From here on lava can be seen in a crack, and embers rise from it.
   */
  private static final float LAVA_SEEN = 0.5f;

  private static final int EMBERS = 3;
  private static final float SMOKING_CELLS = 0.22f;

  private final LandSurface surface;
  private final Fires fires;
  private final Way[] ways = new Way[CELLS * CELLS];
  private final float[] open = new float[CELLS * CELLS];
  private final ByteBuffer pixels = BufferUtils.createByteBuffer(BYTES_PER_CELL * CELLS * CELLS);
  private final Image image = new Image(Image.Format.RGBA8, CELLS, CELLS, pixels, ColorSpace.Linear);
  private final Texture2D texture = new Texture2D(image);
  private boolean changed = true;
  private float time;

  Faults(LandSurface surface, Fires fires) {
    this.surface = surface;
    this.fires = fires;
    Arrays.fill(ways, Way.NONE);
    texture.setMagFilter(Texture.MagFilter.Nearest);
    texture.setMinFilter(Texture.MinFilter.NearestNoMipMaps);
  }

  /**
   * Whether the shaders draw this tile, not the original's picture.
   */
  static boolean isDrawn(int tile) {
    return tile >= Tile.CRACK && tile < Tile.CRACK + WAYS * OPEN.length;
  }

  /**
   * Red how far the middle of a crack is open, green the number of its way, blue and alpha how far it is open where it
   * leaves the cell.
   */
  Texture2D getTexture() {
    return texture;
  }

  /**
   * otherMap: everything is to be there at once.
   */
  void update(LandScene scene, boolean otherMap, float seconds) {
    time += seconds;
    final LandScene.Area area = scene.area();
    for (int cell = 0; cell < CELLS * CELLS; cell++) {
      final int tile = scene.tiles()[cell];
      final boolean cracked = isDrawn(tile);
      if (!cracked && open[cell] == 0) {
        continue;
      }
      final Way way = cracked ? WAY_OF_TILE.get((tile - Tile.CRACK) % WAYS) : ways[cell];
      final float before = open[cell];
      final float goal = cracked ? OPEN[(tile - Tile.CRACK) / WAYS] : 0;
      open[cell] =
          otherMap
              ? goal
              : goal > before
                  ? Math.min(goal, before + OPENING_PER_SECOND * seconds)
                  : Math.max(goal, before - CLOSING_PER_SECOND * seconds);
      changed |= way != ways[cell] || before != open[cell];
      ways[cell] = open[cell] == 0 ? Way.NONE : way;
      final int x = cell % CELLS;
      final int z = cell / CELLS;
      if (x >= area.left() && x < area.right() && z >= area.top() && z < area.bottom()) {
        addAir(x, z, open[cell], open[cell] > before);
      }
    }
    if (changed) {
      writePixels();
      changed = false;
    }
  }

  private void writePixels() {
    pixels.clear();
    for (int cell = 0; cell < CELLS * CELLS; cell++) {
      final Way way = ways[cell];
      pixels.put(Blend.toByte(open[cell])).put((byte) way.ordinal());
      pixels.put(Blend.toByte(getOpenAt(cell, way.getFirst()))).put(Blend.toByte(getOpenAt(cell, way.getSecond())));
    }
    pixels.flip();
    image.setUpdateNeeded();
  }

  /**
   * A crack that does not go on in the next cell runs out to a point.
   */
  private float getOpenAt(int cell, Side side) {
    if (side == null) {
      return 0;
    }
    final int x = cell % CELLS + side.getStepX();
    final int z = cell / CELLS + side.getStepZ();
    if (x < 0 || z < 0 || x >= CELLS || z >= CELLS) {
      return open[cell];
    }
    final int next = CELLS * z + x;
    return ways[next].isOppositeTo(side) ? (open[cell] + open[next]) / 2 : 0;
  }

  /**
   * Whether the ground of a cell is open so far that somebody falls in.
   */
  private boolean isOpen(int x, int z) {
    return MapCells.isInMap(x, z) && open[CELLS * z + x] > 0;
  }

  /**
   * The cells with cracks, for the parts of the land that have to show them.
   */
  boolean isAnyIn(CornerArea area) {
    for (int z = area.top(); z < area.bottom(); z++) {
      for (int x = area.left(); x < area.right(); x++) {
        if (isOpen(x, z)) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * Where in the crack somebody is who has fallen into it at this place.
   */
  Vector3f findInside(Vector3f place) {
    final int cellX = (int) place.x;
    final int cellZ = (int) place.z;
    if (!isOpen(cellX, cellZ)) {
      return place;
    }
    final Way way = ways[CELLS * cellZ + cellX];
    final Vector3f inside = place.clone();
    if (way == Way.ALONG_X) {
      inside.z = cellZ + 0.5f;
    } else if (way == Way.ALONG_Z) {
      inside.x = cellX + 0.5f;
    } else {
      // (a quarter of a circle around a corner of the cell)
      final float cornerX = cellX + (way.getFirst() == Side.RIGHT ? 1 : 0);
      final float cornerZ = cellZ + (way.getSecond() == Side.FRONT ? 1 : 0);
      final float awayX = place.x - cornerX;
      final float awayZ = place.z - cornerZ;
      final float away = Math.max(0.01f, FastMath.sqrt(awayX * awayX + awayZ * awayZ));
      inside.x = cornerX + 0.5f * awayX / away;
      inside.z = cornerZ + 0.5f * awayZ / away;
    }
    return inside;
  }

  /**
   * Dust while the ground bursts, then embers and a little smoke.
   */
  private void addAir(int cellX, int cellZ, float opened, boolean bursting) {
    final float share = Scatter.get(cellX, cellZ, 300);
    final Vector3f middle =
        findInside(
            new Vector3f(cellX + 0.25f + 0.5f * share, 0, cellZ + 0.25f + 0.5f * Scatter.get(cellX, cellZ, 301)));
    middle.y = surface.getHeight(middle.x, middle.z);
    if (bursting) {
      fires.addDust(middle, 0.20f, share);
    }
    if (opened < LAVA_SEEN) {
      return;
    }
    if (share < SMOKING_CELLS) {
      fires.addSmoke(middle, 0.10f, 5 * share);
    }
    for (int ember = 0; ember < EMBERS; ember++) {
      final float turns = time * (0.45f + 0.35f * share) + 0.37f * ember + 11 * share;
      final float age = turns - FastMath.floor(turns);
      // (each time from another spot)
      final int number = 310 + 3 * (ember + EMBERS * ((int) turns % 50));
      if (Scatter.get(cellX, cellZ, number) < 0.45f) {
        final float sway = 0.10f * FastMath.sin(5 * age + 30 * share);
        fires.addEmber(
            middle.add(
                0.6f * (Scatter.get(cellX, cellZ, number + 1) - 0.5f) * 0.5f + sway,
                0.85f * age - 0.15f,
                0.6f * (Scatter.get(cellX, cellZ, number + 2) - 0.5f) * 0.5f - sway),
            0.020f + 0.012f * share,
            age);
      }
    }
  }
}
