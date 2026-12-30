package pop2.land3d;

import com.jme3.math.FastMath;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import pop2.gfx.LandScene;
import pop2.logic.ObjectKind;
import pop2.logic.ObjectState;
import pop2.logic.Position;
import pop2.logic.Tile;

/**
 * The paths to the doors and gates of the settlements, and the earth worn bare around them. They fit the models of
 * HouseModels and are drawn by Paths.glsllib as part of the ground.
 */
final class Paths {

  /**
   * A plan covers a square of so many cells, from the one behind and to the left of the settlement on. (Also in
   * Paths.glsllib.)
   */
  private static final int CELLS = 4;

  private static final int PIXELS_PER_CELL = 32;
  private static final int SIDE = CELLS * PIXELS_PER_CELL;
  private static final int BYTES_PER_PIXEL = 4;

  /**
   * How far from the edge of a path (in cells) the picture still tells the distance.
   */
  private static final float REACH = 0.25f;

  /**
   * Over this length (in cells) a path loses itself in the grass.
   */
  private static final float ENDING = 0.60f;

  /**
   * From this size on a settlement has a wall or fence on the cells around it.
   */
  private static final int FIRST_WITH_RING = 10;

  /**
   * The place of the settlement itself in the square.
   */
  private static final int HOME = 1 + CELLS;

  /**
   * A stretch of path from one place to another, with half its width at both ends; in cells, from the middle of the
   * settlement to the right (x) and to the front (z).
   */
  private record Stretch(float x, float z, float width, float endX, float endZ, float endWidth) {

    private float getDistance(float placeX, float placeZ) {
      final float alongX = endX - x;
      final float alongZ = endZ - z;
      final float part =
          FastMath.saturate(((placeX - x) * alongX + (placeZ - z) * alongZ) / (alongX * alongX + alongZ * alongZ));
      final float away = length(placeX - x - part * alongX, placeZ - z - part * alongZ);
      return away - FastMath.interpolateLinear(part, width, endWidth);
    }
  }

  /**
   * The paths of a kind of settlement.
   *
   * @param paved whether they and the worn ground are of slabs instead of earth
   * @param wornX how far the ground is worn to the left and right (0: not at all)
   * @param wornZ the same to the back and front
   */
  private record Plan(boolean paved, float wornX, float wornZ, List<Stretch> stretches) {

    private static Plan of(boolean paved, float wornX, float wornZ, Stretch... stretches) {
      return new Plan(paved, wornX, wornZ, List.of(stretches));
    }

    private float getPathDistance(float x, float z) {
      float nearest = REACH;
      for (final Stretch stretch : stretches) {
        nearest = Math.min(nearest, stretch.getDistance(x, z));
      }
      return nearest;
    }

    /**
     * To a rectangle with round corners, or the court within its wall.
     */
    private float getWornDistance(float x, float z) {
      if (wornX == 0) {
        return REACH;
      }
      final float round = (paved ? 0.1f : 0.6f) * Math.min(wornX, wornZ);
      return length(Math.max(0, Math.abs(x) - wornX + round), Math.max(0, Math.abs(z) - wornZ + round)) - round;
    }
  }

  private static final Plan TENT = Plan.of(false, 0.50f, 0.47f, new Stretch(0.25f, 0, 0.10f, 1.10f, 0.08f, 0.08f));
  private static final Plan HUT = Plan.of(false, 0.50f, 0.43f, new Stretch(0.25f, 0, 0.10f, 1.10f, 0.08f, 0.08f));
  private static final Plan COTTAGE = Plan.of(false, 0.47f, 0.43f, new Stretch(0.07f, 0.20f, 0.10f, 0, 1.10f, 0.08f));
  private static final Plan LONG_HOUSE =
      Plan.of(false, 0.55f, 0.38f, new Stretch(-0.09f, 0.15f, 0.10f, -0.14f, 1.10f, 0.08f));
  private static final Plan PORCH_HOUSE =
      Plan.of(
          false,
          0.50f,
          0.50f,
          new Stretch(-0.03f, 0.30f, 0.12f, -0.08f, 1.10f, 0.08f),
          new Stretch(0.30f, -0.04f, 0.09f, 1.10f, 0.04f, 0.07f));
  private static final Plan WALLED_HOUSE =
      Plan.of(false, 0, 0, new Stretch(-0.11f, 0.40f, 0.11f, -0.16f, 1.20f, 0.08f));
  private static final Plan TERRACE_HOUSE =
      Plan.of(false, 0.52f, 0.45f, new Stretch(0.24f, 0.20f, 0.10f, 0.10f, 1.10f, 0.08f));
  private static final Plan TOWN_HOUSE =
      Plan.of(
          false,
          0.50f,
          0.42f,
          new Stretch(0, 0.35f, 0.24f, 0, 0.55f, 0.18f),
          new Stretch(0, 0.55f, 0.18f, -0.03f, 1.20f, 0.09f));
  private static final Plan FARM =
      Plan.of(
          false,
          1.10f,
          1.10f,
          new Stretch(0, 2.10f, 0.09f, 0, 1.05f, 0.13f),
          new Stretch(0, 1.05f, 0.13f, 0.52f, 0.76f, 0.09f),
          new Stretch(0, 1.05f, 0.13f, -0.47f, 0.40f, 0.09f),
          new Stretch(2.10f, 0, 0.09f, 1.05f, 0, 0.13f),
          new Stretch(1.05f, 0, 0.13f, 0.70f, -0.02f, 0.10f));
  private static final Plan SHRINE =
      Plan.of(
          false,
          0.95f,
          1.08f,
          new Stretch(0, 2.10f, 0.09f, 0, 1.05f, 0.13f),
          new Stretch(0, 1.05f, 0.13f, 0, 0.70f, 0.15f),
          new Stretch(2.10f, 0, 0.09f, 1.05f, 0, 0.13f),
          new Stretch(1.05f, 0, 0.13f, 0.10f, 0.92f, 0.10f));
  private static final Plan OPEN_TEMPLE =
      Plan.of(
          true,
          1.17f,
          1.17f,
          new Stretch(-0.06f, 2.10f, 0.16f, -0.06f, 0.60f, 0.18f),
          new Stretch(2.10f, 0.06f, 0.16f, 0.60f, 0.06f, 0.18f),
          new Stretch(-0.06f, 0.90f, 0.12f, 0.90f, 0.90f, 0.12f),
          new Stretch(0.90f, 0.90f, 0.12f, 0.90f, 0.06f, 0.12f));
  private static final Plan TEMPLE =
      Plan.of(
          true,
          1.17f,
          1.17f,
          new Stretch(-0.33f, 2.10f, 0.11f, -0.33f, 0.60f, 0.12f),
          new Stretch(2.10f, 0, 0.11f, 0.60f, 0, 0.12f),
          new Stretch(-0.33f, 0.98f, 0.10f, 0.96f, 0.98f, 0.10f),
          new Stretch(0.96f, 0.98f, 0.10f, 0.96f, 0, 0.10f));
  private static final Plan CASTLE =
      Plan.of(
          true,
          1.12f,
          1.12f,
          new Stretch(0, 2.10f, 0.14f, 0, 0.40f, 0.16f),
          new Stretch(2.10f, 0, 0.14f, 0.40f, 0, 0.16f));

  /**
   * Without repetitions, so that the number of a plan and a place in its square fit into one byte.
   */
  private static final List<Plan> PLANS =
      List.of(
          TENT,
          HUT,
          COTTAGE,
          LONG_HOUSE,
          PORCH_HOUSE,
          WALLED_HOUSE,
          TERRACE_HOUSE,
          TOWN_HOUSE,
          FARM,
          SHRINE,
          OPEN_TEMPLE,
          TEMPLE,
          CASTLE);

  private static final List<Plan> PLAN_OF_SIZE =
      List.of(
          TENT,
          TENT,
          HUT,
          COTTAGE,
          COTTAGE,
          LONG_HOUSE,
          PORCH_HOUSE,
          WALLED_HOUSE,
          TERRACE_HOUSE,
          TOWN_HOUSE,
          FARM,
          FARM,
          SHRINE,
          OPEN_TEMPLE,
          TEMPLE,
          TEMPLE,
          TEMPLE,
          TEMPLE,
          CASTLE);

  private final byte[] cells = new byte[Position.MAP_CELLS * Position.MAP_CELLS];

  private static float length(float x, float z) {
    return FastMath.sqrt(x * x + z * z);
  }

  /**
   * The plans one below the other: red how near a path is, green how near worn ground is (one half: at the edge), blue
   * whether the paths are paved, alpha how far they are from their end.
   */
  static Texture2D createPlans() {
    final ByteBuffer pixels = BufferUtils.createByteBuffer(BYTES_PER_PIXEL * SIDE * SIDE * PLANS.size());
    for (final Plan plan : PLANS) {
      for (int row = 0; row < SIDE; row++) {
        for (int column = 0; column < SIDE; column++) {
          final float x = (column + 0.5f) / PIXELS_PER_CELL - 1.5f;
          final float z = (row + 0.5f) / PIXELS_PER_CELL - 1.5f;
          pixels.put(getNearness(plan.getPathDistance(x, z))).put(getNearness(plan.getWornDistance(x, z)));
          pixels.put((byte) (plan.paved() ? 255 : 0)).put(getEnding(plan, x, z));
        }
      }
    }
    pixels.flip();
    final Texture2D texture =
        new Texture2D(new Image(Image.Format.RGBA8, SIDE, SIDE * PLANS.size(), pixels, ColorSpace.Linear));
    texture.setMagFilter(Texture.MagFilter.Bilinear);
    texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
    return texture;
  }

  private static byte getNearness(float distance) {
    return (byte) Math.round(255 * FastMath.saturate(0.5f - 0.5f * distance / REACH));
  }

  /**
   * All paths end at the same distance from the settlement, within the cell in front of the door or gate.
   */
  private static byte getEnding(Plan plan, float x, float z) {
    final int size = PLAN_OF_SIZE.indexOf(plan);
    final float end = size < FIRST_WITH_RING ? 1.05f : 2.0f;
    return (byte) Math.round(255 * FastMath.saturate((end - Math.max(x, z)) / ENDING));
  }

  /**
   * For every cell of the map 0, or 1 plus the place in the square of a plan plus 16 times the number of the plan.
   */
  byte[] findCells(LandScene scene, HouseModels houses) {
    Arrays.fill(cells, (byte) 0);
    for (final LandScene.Foot foot : scene.bodies()) {
      final LandScene.Body body = foot.body();
      if (isInhabited(body) && houses.isSettlementAvailable(body.form(), body.owner())) {
        cells[Position.MAP_CELLS * (int) foot.y() + (int) foot.x()] = getNumber(body.form(), HOME);
      } else if (body.kind() == ObjectKind.NONE) {
        final int size = body.sequence() / 9;
        final int place = body.sequence() % 9;
        if (size >= FIRST_WITH_RING && size < PLAN_OF_SIZE.size() && houses.isSettlementAvailable(size, body.owner())) {
          cells[body.id()] = getNumber(size, place / 3 * CELLS + place % 3);
        }
      }
    }
    for (final LandScene.Foot foot : scene.bodies()) {
      final LandScene.Body body = foot.body();
      if (isInhabited(body) && houses.isSettlementAvailable(body.form(), body.owner())) {
        final int steps = body.form() < FIRST_WITH_RING ? 1 : 2;
        leadOut(scene, (int) foot.x(), (int) foot.y(), body.form(), steps, 0);
        leadOut(scene, (int) foot.x(), (int) foot.y(), body.form(), 0, steps);
      }
    }
    return cells;
  }

  static boolean isRinged(int size) {
    return size >= FIRST_WITH_RING;
  }

  private static boolean isInhabited(LandScene.Body body) {
    return body.kind() == ObjectKind.SETTLEMENT
        && body.form() < PLAN_OF_SIZE.size()
        && body.state() != ObjectState.RUIN
        && body.state() != ObjectState.NEUTRAL_RUIN;
  }

  private static byte getNumber(int size, int place) {
    return (byte) (1 + place + CELLS * CELLS * PLANS.indexOf(PLAN_OF_SIZE.get(size)));
  }

  /**
   * A path goes on into the cell in front of a door or gate, unless something else is there.
   */
  private void leadOut(LandScene scene, int x, int y, int size, int right, int front) {
    if (!MapCells.isInMap(x + right, y + front)) {
      return;
    }
    final int home = Position.MAP_CELLS * y + x;
    final int cell = home + Position.MAP_CELLS * front + right;
    final int tile = scene.tiles()[cell];
    if (cells[cell] == 0
        && (tile == Tile.GRASS || tile == Tile.FARMLAND_1 || tile == Tile.FARMLAND_2)
        && scene.levels()[cell] == scene.levels()[home]) {
      cells[cell] = getNumber(size, HOME + CELLS * front + right);
    }
  }
}
