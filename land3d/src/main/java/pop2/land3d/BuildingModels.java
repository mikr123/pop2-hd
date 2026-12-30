package pop2.land3d;

import static pop2.land3d.MeshBuilder.at;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import pop2.land3d.MeshBuilder.House;
import pop2.land3d.MeshBuilder.Surface;

/**
 * The settlements of the 19 sizes, from the tent to the castle, and the walls and outbuildings around the bigger ones.
 * The eye sees the sides towards x (to the right) and z (to the left).
 */
final class BuildingModels {

  private static final int WALL = 0xEBD9B4;
  private static final int WARM_WALL = 0xD9C096;
  private static final int WHITE_STONE = 0xE9E4DA;
  private static final int GREY_STONE = 0xB9AFA0;
  private static final int TILE = 0xC8713A;
  private static final int DARK_TILE = 0xA9562E;
  private static final int SLATE = 0x9C9AA6;
  private static final int THATCH = 0xA88B45;
  private static final int WOOD = 0x7A5230;
  private static final int PALE_WOOD = 0xA47743;
  private static final int DARK = 0x1E1712;
  private static final int GILT = 0xD9A93A;
  private static final int THATCH_GABLE = 0x8A6A3C;
  private static final int POT = 0xA85A32;
  private static final int AWNING = 0xE8DDC4;
  private static final int SOOTY_WALL = 0xA39482;
  private static final int CHARRED_WOOD = 0x2A201A;
  private static final int RUBBLE = 0x6A5A4C;
  private static final int PAVING = 0xB08E84;
  private static final int[] GOODS = {0xD8782A, 0xC23A2C, 0x7F9A3A, 0xE0B040, 0xC23A2C};
  private static final int[] DEITY = {0x8A8A8A, 0x2458B8, 0xB3261E};
  private static final int[] DEITY_BESIDE = {0xD8D0C0, 0xE8DFCB, 0xE8DFCB};

  private final MeshBuilder mesh = new MeshBuilder();

  private BuildingModels() {
  }

  static Mesh createSettlement(int size, int owner) {
    final BuildingModels models = new BuildingModels();
    models.addSettlement(size, owner);
    return models.mesh.build();
  }

  /**
   * What a fire leaves of a house.
   */
  static Mesh createRuin() {
    final BuildingModels models = new BuildingModels();
    models.addRuin();
    return models.mesh.build();
  }

  static Mesh createPart(int number) {
    final BuildingModels models = new BuildingModels();
    models.addPart(number);
    return models.mesh.build();
  }

  private void addSettlement(int size, int owner) {
    final int deity = Math.min(owner, DEITY.length - 1);
    switch (size) {
      case 0, 1 -> addTent(deity);
      case 2 -> addHut();
      case 3 -> addHouse(new House(0, 0, 0, 0.44f, 0.38f, 0.30f, 0.15f, true), WALL, TILE);
      case 4 -> {
        addHouse(new House(0, 0, 0, 0.60f, 0.44f, 0.32f, 0.18f, true), WALL, TILE);
        addPot(0.36f, 0.12f);
      }
      case 5 -> {
        addHouse(new House(0, 0, 0, 0.70f, 0.48f, 0.34f, 0.19f, true), WALL, TILE);
        addLeanTo(0, 0.24f, 0.3f);
        addPot(0.42f, 0.2f);
      }
      case 6 -> {
        addHouse(new House(0, 0, -0.08f, 0.50f, 0.42f, 0.56f, 0.16f, true), WALL, TILE);
        addAwning(0, 0.13f, 0.46f, deity);
      }
      case 7 -> {
        addHouse(new House(0.12f, 0, -0.1f, 0.46f, 0.46f, 0.60f, 0.16f, true), WALL, TILE);
        addHouse(new House(-0.18f, 0, 0.12f, 0.40f, 0.40f, 0.30f, 0.12f, false), WARM_WALL, DARK_TILE);
        addAwning(0.16f, 0.13f, 0.3f, deity);
      }
      case 8 -> addPavilion(deity);
      case 9 -> addTownHouse(deity);
      case 10 -> {
        addHouse(new House(-0.08f, 0, -0.12f, 0.62f, 0.38f, 0.40f, 0.16f, true), WALL, TILE);
        addHouse(new House(0.16f, 0, 0.14f, 0.36f, 0.50f, 0.32f, 0.15f, false), WARM_WALL, TILE);
        addHouse(new House(-0.2f, 0, -0.14f, 0.26f, 0.30f, 0.66f, 0.12f, true), WALL, DARK_TILE);
      }
      case 11 -> {
        addHouse(new House(0, 0, -0.18f, 0.80f, 0.34f, 0.52f, 0.17f, true), WALL, TILE);
        addHouse(new House(-0.2f, 0, 0.18f, 0.40f, 0.44f, 0.34f, 0.15f, false), WARM_WALL, TILE);
        addHouse(new House(0.24f, 0, 0.12f, 0.32f, 0.36f, 0.30f, 0.12f, false), WALL, DARK_TILE);
      }
      case 12 -> {
        addHouse(new House(-0.22f, 0, -0.14f, 0.44f, 0.5f, 0.38f, 0.15f, true), WALL, TILE);
        addTemple(0.12f, 0, 0.52f, 0.66f, 0.42f, THATCH);
      }
      case 13 -> addTemple(0, 0, 0.80f, 0.92f, 0.50f, WHITE_STONE);
      case 14 -> addTemple(0, 0, 0.86f, 0.98f, 0.54f, THATCH);
      case 15, 16 -> addTemple(0, 0, 0.90f, 1.02f, 0.58f, SLATE);
      default -> {
        addTemple(0, 0, 0.98f, 1.10f, 0.72f, SLATE);
        mesh.with(GILT, Surface.SHINING);
        mesh.ball(at(0, 1.13f, 0.58f), 0.05f, 8);
      }
    }
  }

  // -- houses --------------------------------------------------------------------------------------------------------

  /**
   * Striped in the colours of its deity; the entrance towards x.
   */
  private void addTent(int deity) {
    final int stripes = 6;
    final int sides = 10;
    final float length = 0.56f;
    final float half = 0.27f;
    final float high = 0.44f;
    for (int stripe = 0; stripe < stripes; stripe++) {
      mesh.with(stripe % 2 == 0 ? DEITY[deity] : DEITY_BESIDE[deity], Surface.CLOTH);
      final float back = -length / 2 + length * stripe / stripes;
      final float front = back + length / stripes;
      for (int side = 0; side < sides; side++) {
        final float from = FastMath.PI * side / sides;
        final float to = FastMath.PI * (side + 1) / sides;
        mesh.face(
            at(back, high * FastMath.sin(from), half * FastMath.cos(from)),
            at(front, high * FastMath.sin(from), half * FastMath.cos(from)),
            at(front, high * FastMath.sin(to), half * FastMath.cos(to)),
            at(back, high * FastMath.sin(to), half * FastMath.cos(to)));
      }
    }
    for (final int end : new int[] {-1, 1}) {
      mesh.with(DEITY[deity], Surface.CLOTH);
      for (int side = 0; side < sides; side++) {
        final float from = FastMath.PI * side / sides;
        final float to = FastMath.PI * (side + 1) / sides;
        mesh.triangleFace(
            at(end * length / 2, 0, 0),
            at(end * length / 2, high * FastMath.sin(from), -end * half * FastMath.cos(from)),
            at(end * length / 2, high * FastMath.sin(to), -end * half * FastMath.cos(to)));
      }
    }
    mesh.with(DARK);
    mesh.triangleFace(
        at(length / 2 + 0.006f, 0, 0.11f), at(length / 2 + 0.006f, 0, -0.11f), at(length / 2 + 0.006f, 0.34f, 0));
    mesh.with(PALE_WOOD, Surface.WOOD);
    mesh.bar(at(length / 2 + 0.02f, 0, 0.13f), at(length / 2 + 0.02f, high, 0), 0.012f, 0.01f, 6);
    mesh.bar(at(length / 2 + 0.02f, 0, -0.13f), at(length / 2 + 0.02f, high, 0), 0.012f, 0.01f, 6);
  }

  private void addHut() {
    final House house = new House(0, 0, 0, 0.42f, 0.38f, 0.26f, 0.20f, true);
    mesh.with(WOOD, Surface.WOOD).box(0, 0, 0, house.width(), house.wall(), house.depth());
    mesh.with(PALE_WOOD, Surface.WOOD);
    for (int post = 0; post <= 6; post++) {
      final float part = post / 6f - 0.5f;
      mesh.column(part * house.width(), 0, house.depth() / 2, house.wall(), 0.018f, 0.016f, 6);
      mesh.column(house.width() / 2, 0, part * house.depth(), house.wall(), 0.018f, 0.016f, 6);
    }
    mesh.with(THATCH, Surface.WOOD).gableRoof(house, 0.07f, THATCH_GABLE);
    addDoor(house, true, 0, 0.11f, 0.2f);
  }

  private void addHouse(House house, int wall, int roof) {
    mesh.with(GREY_STONE, Surface.STONE)
        .box(house.x(), house.y() - 0.1f, house.z(), house.width() + 0.03f, 0.14f, house.depth() + 0.03f);
    mesh.with(wall, Surface.PLASTER).box(house.x(), house.y(), house.z(), house.width(), house.wall(), house.depth());
    mesh.with(roof, Surface.TILES).gableRoof(house, 0.05f, wall);
    addDoor(house, false, -0.22f * house.width(), 0.10f, 0.2f);
    addWindows(house, 0.15f);
    if (house.wall() > 0.5f) {
      addWindows(house, 0.40f);
    }
  }

  /**
   * One window in the side towards x and as many towards z as there is room for, right of the door.
   */
  private void addWindows(House house, float height) {
    addOpening(house, true, 0, height, 0.07f, 0.09f);
    final int count = Math.max(1, Math.round(house.width() / 0.24f) - (height < 0.3f ? 1 : 0));
    for (int window = 0; window < count; window++) {
      final float place = house.width() * ((window + 1f) / (count + 1) - 0.5f + (height < 0.3f ? 0.15f : 0));
      addOpening(house, false, place, height, 0.065f, 0.09f);
    }
  }

  private void addDoor(House house, boolean towardsX, float place, float width, float height) {
    addOpening(house, towardsX, place, 0, width, height);
  }

  /**
   * A dark opening with a frame.
   */
  private void addOpening(House house, boolean towardsX, float place, float height, float width, float tall) {
    final float out = towardsX ? house.x() + house.width() / 2 : house.z() + house.depth() / 2;
    final float middle = (towardsX ? house.z() : house.x()) + place;
    mesh.with(WOOD, Surface.WOOD);
    addPlate(towardsX, out, middle, house.y() + height, width + 0.03f, tall + 0.018f, 0.012f);
    mesh.with(DARK);
    addPlate(towardsX, out, middle, house.y() + height + (height > 0 ? 0.009f : 0), width, tall, 0.016f);
  }

  /**
   * A thin box on a side of a house.
   */
  private void addPlate(boolean towardsX, float out, float middle, float height, float width, float tall, float thick) {
    if (towardsX) {
      mesh.box(out, height, middle, thick, tall, width);
    } else {
      mesh.box(middle, height, out, width, tall, thick);
    }
  }

  private void addPot(float x, float z) {
    mesh.with(POT);
    mesh.ball(at(x, 0.05f, z), 0.045f, 0.055f, 0.045f, 8);
    mesh.column(x, 0.09f, z, 0.03f, 0.022f, 0.03f, 8);
  }

  private void addLeanTo(float x, float z, float width) {
    mesh.with(DARK_TILE, Surface.TILES);
    mesh.face(
        at(x - width / 2, 0.2f, z + 0.17f),
        at(x + width / 2, 0.2f, z + 0.17f),
        at(x + width / 2, 0.29f, z),
        at(x - width / 2, 0.29f, z));
    mesh.with(WOOD, Surface.WOOD);
    mesh.column(x - width / 2 + 0.02f, 0, z + 0.15f, 0.2f, 0.014f, 0.014f, 6);
    mesh.column(x + width / 2 - 0.02f, 0, z + 0.15f, 0.2f, 0.014f, 0.014f, 6);
  }

  /**
   * A market stall in front of the side towards z.
   */
  private void addAwning(float x, float z, float width, int deity) {
    final int stripes = 6;
    for (int stripe = 0; stripe < stripes; stripe++) {
      mesh.with(stripe % 2 == 0 ? DEITY[deity] : AWNING, Surface.CLOTH);
      final float left = x - width / 2 + width * stripe / stripes;
      final float right = left + width / stripes;
      mesh.face(at(left, 0.24f, z + 0.24f), at(right, 0.24f, z + 0.24f), at(right, 0.35f, z), at(left, 0.35f, z));
    }
    mesh.with(WOOD, Surface.WOOD);
    mesh.column(x - width / 2 + 0.02f, 0, z + 0.22f, 0.25f, 0.012f, 0.012f, 6);
    mesh.column(x + width / 2 - 0.02f, 0, z + 0.22f, 0.25f, 0.012f, 0.012f, 6);
    mesh.with(PALE_WOOD, Surface.WOOD).box(x, 0, z + 0.17f, width * 0.8f, 0.1f, 0.08f);
    for (int index = 0; index < GOODS.length; index++) {
      mesh.with(GOODS[index]).ball(at(x + width * 0.16f * (index - 2), 0.115f, z + 0.17f), 0.026f, 6);
    }
  }

  private void addPavilion(int deity) {
    final House low = new House(0, 0, 0, 0.62f, 0.62f, 0.30f, 0, true);
    mesh.with(WALL, Surface.PLASTER).box(0, 0, 0, low.width(), low.wall(), low.depth());
    addDoor(low, false, 0, 0.12f, 0.2f);
    addOpening(low, true, 0, 0.12f, 0.1f, 0.1f);
    mesh.with(PALE_WOOD, Surface.WOOD).box(0, 0.30f, 0, 0.80f, 0.03f, 0.80f);
    mesh.with(DEITY[deity], Surface.CLOTH);
    for (final int side : new int[] {-1, 1}) {
      mesh.box(0, 0.33f, side * 0.39f, 0.80f, 0.06f, 0.012f);
      mesh.box(side * 0.39f, 0.33f, 0, 0.012f, 0.06f, 0.80f);
    }
    final House high = new House(0, 0.33f, 0, 0.48f, 0.48f, 0.24f, 0.26f, true);
    mesh.with(WARM_WALL, Surface.PLASTER).box(0, high.y(), 0, high.width(), high.wall(), high.depth());
    addWindows(high, 0.08f);
    mesh.with(TILE, Surface.TILES).pyramidRoof(high, 0.12f);
  }

  private void addTownHouse(int deity) {
    final House house = new House(0, 0, 0, 0.66f, 0.54f, 0.68f, 0.16f, true);
    mesh.with(WHITE_STONE, Surface.STONE).box(0, 0, 0, house.width() + 0.04f, 0.30f, house.depth() + 0.04f);
    mesh.with(WALL, Surface.PLASTER).box(0, 0.30f, 0, house.width(), house.wall() - 0.30f, house.depth());
    mesh.with(WHITE_STONE, Surface.STONE).box(0, 0.30f, 0, house.width() + 0.09f, 0.035f, house.depth() + 0.09f);
    final House ground = new House(0, 0, 0, house.width() + 0.04f, house.depth() + 0.04f, 0.3f, 0, true);
    for (int arch = -1; arch <= 1; arch++) {
      addArch(ground, false, 0.21f * arch, 0.12f, 0.15f);
    }
    addArch(ground, true, -0.12f, 0.12f, 0.15f);
    addArch(ground, true, 0.12f, 0.12f, 0.15f);
    addWindows(house, 0.43f);
    mesh.with(DEITY[deity], Surface.CLOTH);
    addPlate(false, house.depth() / 2 + 0.03f, 0, 0.25f, 0.2f, 0.06f, 0.015f);
    mesh.with(TILE, Surface.TILES).gableRoof(house, 0.07f, WALL);
  }

  /**
   * A dark round-headed opening with a rim of stone.
   */
  private void addArch(House house, boolean towardsX, float place, float width, float tall) {
    final float out = (towardsX ? house.x() + house.width() / 2 : house.z() + house.depth() / 2);
    final float middle = (towardsX ? house.z() : house.x()) + place;
    for (int layer = 0; layer < 2; layer++) {
      final float half = width / 2 + (layer == 0 ? 0.018f : 0);
      final float layerOut = out + 0.004f + 0.004f * layer;
      mesh.with(layer == 0 ? GREY_STONE : DARK);
      final int sides = 8;
      mesh.face(
          onSide(towardsX, layerOut, middle - half, house.y()),
          onSide(towardsX, layerOut, middle + half, house.y()),
          onSide(towardsX, layerOut, middle + half, house.y() + tall),
          onSide(towardsX, layerOut, middle - half, house.y() + tall));
      for (int side = 0; side < sides; side++) {
        final float from = FastMath.PI * side / sides;
        final float to = FastMath.PI * (side + 1) / sides;
        mesh.triangleFace(
            onSide(towardsX, layerOut, middle, house.y() + tall),
            onSide(
                towardsX, layerOut, middle + half * FastMath.cos(from), house.y() + tall + half * FastMath.sin(from)),
            onSide(towardsX, layerOut, middle + half * FastMath.cos(to), house.y() + tall + half * FastMath.sin(to)));
      }
    }
  }

  private static Vector3f onSide(boolean towardsX, float out, float along, float height) {
    // (against the clock as seen from outside)
    return towardsX ? at(out, height, -along) : at(along, height, out);
  }

  private void addRuin() {
    final float[][] stubs = {
      {-0.30f, -0.26f, 0.34f}, {-0.18f, -0.26f, 0.42f}, {-0.06f, -0.26f, 0.22f}, {0.10f, -0.26f, 0.12f},
      {0.26f, -0.26f, 0.26f}, {-0.30f, -0.12f, 0.20f}, {-0.30f, 0.04f, 0.28f}, {-0.30f, 0.20f, 0.14f},
      {0.30f, 0.02f, 0.10f}, {0.30f, 0.18f, 0.24f}, {0.14f, 0.26f, 0.12f}, {-0.14f, 0.26f, 0.08f}
    };
    mesh.with(SOOTY_WALL, Surface.PLASTER);
    for (final float[] stub : stubs) {
      final boolean along = Math.abs(stub[1]) > 0.25f;
      mesh.box(stub[0], -0.05f, stub[1], along ? 0.14f : 0.07f, stub[2] + 0.05f, along ? 0.07f : 0.16f);
    }
    mesh.with(CHARRED_WOOD, Surface.WOOD);
    mesh.bar(at(-0.26f, 0.36f, -0.22f), at(0.16f, 0.02f, 0.12f), 0.024f, 0.020f, 6);
    mesh.bar(at(-0.04f, 0.30f, -0.24f), at(0.06f, 0.02f, 0.24f), 0.022f, 0.018f, 6);
    mesh.bar(at(0.26f, 0.30f, -0.24f), at(-0.20f, 0.03f, 0.10f), 0.020f, 0.018f, 6);
    mesh.bar(at(0.28f, 0, 0.18f), at(0.24f, 0.46f, 0.14f), 0.022f, 0.012f, 6);
    mesh.with(RUBBLE, Surface.ROCK);
    mesh.ball(at(0.02f, 0, 0.02f), 0.20f, 0.07f, 0.17f, 9);
    mesh.ball(at(-0.16f, 0, 0.12f), 0.11f, 0.06f, 0.10f, 8);
  }

  // -- temples -------------------------------------------------------------------------------------------------------

  /**
   * A temple with columns all around and its front towards z.
   */
  private void addTemple(float x, float z, float width, float depth, float height, int roof) {
    mesh.with(WHITE_STONE, Surface.STONE);
    final float step = 0.035f;
    for (int stair = 0; stair < 3; stair++) {
      final float wider = 0.10f - 0.04f * stair;
      mesh.box(x, stair * step - 0.1f, z, width + wider, step + 0.1f, depth + wider);
    }
    final float floor = 3 * step;
    final float columns = height - floor - 0.08f;
    final House hall = new House(x, floor, z - 0.04f, width - 0.24f, depth - 0.32f, columns, 0, false);
    mesh.with(WARM_WALL, Surface.STONE).box(hall.x(), floor, hall.z(), hall.width(), columns, hall.depth());
    addDoor(hall, false, 0, 0.14f, columns * 0.8f);
    mesh.with(WHITE_STONE);
    final int across = Math.max(4, Math.round(width / 0.17f));
    final int along = Math.max(4, Math.round(depth / 0.17f));
    final float right = width / 2 - 0.045f;
    final float front = depth / 2 - 0.045f;
    for (int index = 0; index < across; index++) {
      final float place = x - right + 2 * right * index / (across - 1);
      addColumn(place, floor, z + front, columns);
      addColumn(place, floor, z - front, columns);
    }
    for (int index = 1; index < along - 1; index++) {
      final float place = z - front + 2 * front * index / (along - 1);
      addColumn(x + right, floor, place, columns);
      addColumn(x - right, floor, place, columns);
    }
    mesh.with(WHITE_STONE, Surface.STONE).box(x, floor + columns, z, width, 0.08f, depth);
    final House top = new House(x, floor, z, width, depth, columns + 0.08f, width * 0.24f, false);
    mesh.with(roof, Surface.TILES).gableRoof(top, 0.04f, WHITE_STONE);
  }

  private void addColumn(float x, float y, float z, float height) {
    mesh.with(WHITE_STONE);
    mesh.column(x, y, z, height - 0.02f, 0.027f, 0.022f, 8);
    mesh.box(x, y + height - 0.025f, z, 0.066f, 0.025f, 0.066f);
    mesh.box(x, y, z, 0.066f, 0.018f, 0.066f);
  }

  // -- walls and outbuildings, by their number in the original -------------------------------------------------------

  private void addPart(int number) {
    switch (number) {
      case 1 -> addFence(0, -1, 1, 0);
      case 2 -> addFence(-1, 0, 0, 1);
      case 3 -> addFence(-1, 0, 0, -1);
      case 4 -> addFence(1, 0, 0, 1);
      case 5 -> {
        addFenceLine(-0.5f, 0, -0.14f, 0);
        addFenceLine(0.14f, 0, 0.5f, 0);
        mesh.with(DARK_TILE, Surface.WOOD).box(0.10f, 0.02f, 0.1f, 0.02f, 0.26f, 0.2f);
      }
      case 6 -> addFence(-1, 0, 1, 0);
      case 7 -> {
        addFenceLine(0, 0.36f, 0, 0.5f);
        addFenceLine(0, -0.5f, 0, -0.36f);
        addHouse(new House(0, 0, 0, 0.5f, 0.62f, 0.32f, 0.17f, false), WALL, TILE);
      }
      case 8 -> {
        addFenceLine(0, 0.1f, 0, 0.5f);
        addHouse(new House(0, 0, -0.2f, 0.42f, 0.44f, 0.24f, 0.14f, true), WARM_WALL, TILE);
        addPot(0.1f, 0.12f);
        addPot(0.2f, 0.16f);
      }
      case 9 -> {
        addWalls(0, -1, 1, 0);
        addCube(-0.2f, 0.05f, 0.34f, 0.36f);
      }
      case 10 -> {
        addWalls(-1, 0, 0, 1);
        addCube(0.1f, -0.1f, 0.56f, 0.5f);
      }
      case 11 -> addWalls(-1, 0, 0, -1);
      case 12 -> {
        addWalls(1, 0, 0, 1);
        addWallLine(0.25f, 0, 0.25f, 0.25f, 0.2f);
      }
      case 13 -> {
        addWallLine(-0.5f, 0, -0.2f, 0, 0.3f);
        addWallLine(0.3f, 0, 0.5f, 0, 0.36f);
        addHouse(new House(-0.1f, 0, 0.12f, 0.3f, 0.26f, 0.2f, 0.12f, true), WALL, TILE);
      }
      case 14 -> {
        addWalls(-1, 0, 1, 0);
        addWallLine(0.2f, -0.3f, 0.2f, 0, 0.2f);
      }
      case 15 -> {
        addWallLine(0, 0.2f, 0, 0.5f, 0.36f);
        addWallLine(0, -0.5f, 0, -0.2f, 0.36f);
        mesh.with(PAVING, Surface.STONE).box(0, 0, 0, 0.9f, 0.012f, 0.36f);
      }
      case 16 -> {
        addWalls(0, -1, 0, 1);
        addHouse(new House(-0.08f, 0, -0.1f, 0.34f, 0.34f, 0.5f, 0.13f, true), WALL, DARK_TILE);
        addPot(0.2f, 0.12f);
        addPot(0.3f, 0.04f);
      }
      case 17 -> {
        addWalls(0, -1, 0, 1);
        addCube(-0.05f, -0.15f, 0.34f, 0.52f);
      }
      case 18 -> addHouse(new House(0, 0, 0, 0.46f, 0.42f, 0.36f, 0.2f, true), WALL, TILE);
      case 19 -> {
        addWalls(-1, 0, 0, -1);
        addHouse(new House(0.02f, 0, -0.08f, 0.62f, 0.4f, 0.32f, 0.18f, true), WALL, THATCH);
      }
      case 20 -> {
        addWalls(0, -1, 1, 0);
        addHouse(new House(-0.12f, 0, 0.08f, 0.4f, 0.4f, 0.3f, 0.06f, true), WALL, THATCH);
      }
      case 21 -> {
        addHouse(new House(0, 0, 0, 0.42f, 0.9f, 0.32f, 0.17f, false), WALL, TILE);
        addCypress(0.36f, 0.12f, 0.5f);
        addCypress(0.38f, -0.2f, 0.62f);
      }
      case 22 -> addArcade(true, 0.34f, THATCH);
      case 23 -> {
        final House house = new House(0, 0, 0, 0.6f, 0.6f, 0.3f, 0.26f, true);
        mesh.with(WALL, Surface.PLASTER).box(0, 0, 0, house.width(), house.wall(), house.depth());
        addWindows(house, 0.12f);
        mesh.with(TILE, Surface.TILES).pyramidRoof(house, 0.09f);
      }
      case 24 -> {
        addWalls(0, -1, 1, 0);
        addHouse(new House(0.08f, 0, -0.16f, 0.56f, 0.36f, 0.3f, 0.16f, true), WARM_WALL, TILE);
      }
      case 25 -> {
        addWalls(-1, 0, 0, 1);
        addHouse(new House(-0.08f, 0, 0.12f, 0.5f, 0.36f, 0.28f, 0.16f, true), WARM_WALL, TILE);
      }
      case 26 -> {
        addWalls(-1, 0, 0, -1);
        addHouse(new House(-0.1f, 0, -0.16f, 0.42f, 0.32f, 0.2f, 0.14f, true), WALL, TILE);
      }
      case 27 -> {
        addWalls(0, 1, 0, -1);
        addHouse(new House(0, 0, 0, 0.5f, 0.46f, 0.34f, 0.12f, true), WALL, TILE);
        final House tower = new House(-0.02f, 0.3f, -0.04f, 0.32f, 0.3f, 0.36f, 0.14f, true);
        mesh.with(WALL, Surface.PLASTER).box(tower.x(), tower.y(), tower.z(), 0.32f, 0.36f, 0.3f);
        addWindows(tower, 0.18f);
        mesh.with(TILE, Surface.TILES).pyramidRoof(tower, 0.06f);
        addPot(0.32f, 0.2f);
      }
      case 28 -> {
        addWallLine(-0.5f, -0.24f, 0.5f, -0.24f, 0.2f);
        addHouse(new House(0, 0, 0, 0.72f, 0.42f, 0.3f, 0.18f, true), WARM_WALL, TILE);
        addCypress(-0.4f, 0.26f, 0.5f);
      }
      case 29 -> {
        addWalls(-1, 0, 1, 0);
        addHouse(new House(0.16f, 0, -0.14f, 0.36f, 0.36f, 0.34f, 0.17f, false), WALL, TILE);
      }
      case 30 -> {
        addWallLine(0, 0, 0, 0.5f, 0.2f);
        addFenceLine(-0.2f, -0.45f, 0.24f, -0.45f);
        addFenceLine(-0.2f, -0.02f, 0.24f, -0.02f);
        addFenceLine(-0.2f, -0.45f, -0.2f, -0.02f);
        addFenceLine(0.24f, -0.45f, 0.24f, -0.02f);
      }
      case 31 -> {
        addWalls(0, -1, 0, 1);
        addHouse(new House(-0.02f, 0, 0, 0.5f, 0.42f, 0.3f, 0.18f, false), WALL, TILE);
        addCypress(-0.3f, 0.3f, 0.5f);
        addCypress(0.0f, 0.38f, 0.42f);
      }
      case 32 -> addCastleTower();
      case 33 -> addArcade(true, 0.62f, WHITE_STONE);
      case 34 -> addArcade(false, 0.62f, WHITE_STONE);
      default -> {}
    }
  }

  /**
   * A fence from the middle of the cell to two of its sides.
   */
  private void addFence(int firstX, int firstZ, int secondX, int secondZ) {
    addFenceLine(0, 0, firstX * 0.5f, firstZ * 0.5f);
    addFenceLine(0, 0, secondX * 0.5f, secondZ * 0.5f);
  }

  private void addFenceLine(float fromX, float fromZ, float toX, float toZ) {
    final float length = Math.abs(toX - fromX) + Math.abs(toZ - fromZ);
    final int posts = Math.max(1, Math.round(length / 0.085f));
    for (int post = 0; post < posts; post++) {
      final float part = (post + 0.5f) / posts;
      final float x = fromX + (toX - fromX) * part;
      final float z = fromZ + (toZ - fromZ) * part;
      final float tall = 0.30f + 0.03f * ((post * 7 + 3) % 5 - 2) / 2f;
      mesh.with(post % 2 == 0 ? WOOD : PALE_WOOD, Surface.WOOD);
      mesh.column(x, -0.05f, z, tall + 0.05f, 0.032f, 0.030f, 7);
      mesh.column(x, tall, z, 0.055f, 0.030f, 0.002f, 7);
    }
  }

  private void addWalls(int firstX, int firstZ, int secondX, int secondZ) {
    addWallLine(0, 0, firstX * 0.5f, firstZ * 0.5f, 0.2f);
    addWallLine(0, 0, secondX * 0.5f, secondZ * 0.5f, 0.2f);
  }

  private void addWallLine(float fromX, float fromZ, float toX, float toZ, float height) {
    final float thick = 0.07f;
    final float middleX = (fromX + toX) / 2;
    final float middleZ = (fromZ + toZ) / 2;
    final float width = Math.abs(toX - fromX) + thick;
    final float depth = Math.abs(toZ - fromZ) + thick;
    mesh.with(WALL, Surface.STONE).box(middleX, -0.05f, middleZ, width, height + 0.05f, depth);
    mesh.with(WHITE_STONE, Surface.STONE).box(middleX, height, middleZ, width + 0.025f, 0.025f, depth + 0.025f);
  }

  /**
   * A house with a flat roof.
   */
  private void addCube(float x, float z, float width, float height) {
    final House house = new House(x, 0, z, width, width, height, 0, true);
    mesh.with(WALL, Surface.PLASTER).box(x, 0, z, width, height, width);
    mesh.with(WARM_WALL, Surface.PLASTER).box(x, height, z, width + 0.03f, 0.03f, width + 0.03f);
    addOpening(house, true, 0, height * 0.5f, 0.07f, 0.09f);
    addDoor(house, false, 0, 0.1f, 0.2f);
  }

  private void addCypress(float x, float z, float height) {
    mesh.with(WOOD, Surface.WOOD).column(x, 0, z, 0.1f, 0.02f, 0.015f, 6);
    TreeModels.addCone(mesh, x, z, height);
  }

  /**
   * A long building or wall with three arches on both sides, along x or z.
   */
  private void addArcade(boolean alongX, float height, int top) {
    final float thick = height > 0.5f ? 0.26f : 0.42f;
    final House wall = new House(0, 0, 0, alongX ? 1 : thick, alongX ? thick : 1, height, 0, alongX);
    mesh.with(WALL, Surface.STONE).box(0, -0.05f, 0, wall.width(), height + 0.05f, wall.depth());
    mesh.with(top, Surface.STONE).box(0, height, 0, wall.width() + 0.05f, 0.05f, wall.depth() + 0.05f);
    for (int arch = -1; arch <= 1; arch++) {
      addArch(wall, !alongX, 0.31f * arch, 0.17f, height * 0.42f);
    }
  }

  private void addCastleTower() {
    final House low = new House(0, 0, 0, 0.94f, 0.94f, 0.72f, 0, true);
    mesh.with(WALL, Surface.STONE).box(0, -0.05f, 0, low.width(), low.wall() + 0.05f, low.depth());
    mesh.with(DARK_TILE, Surface.TILES);
    for (int gable = -1; gable <= 1; gable++) {
      addPlate(false, 0.47f, 0.27f * gable, 0.42f, 0.13f, 0.05f, 0.02f);
      addPlate(true, 0.47f, 0.27f * gable, 0.42f, 0.13f, 0.05f, 0.02f);
    }
    for (final int side : new int[] {-1, 1}) {
      mesh.with(WHITE_STONE, Surface.STONE);
      mesh.box(0, 0.72f, side * 0.46f, 1.02f, 0.12f, 0.09f);
      mesh.box(side * 0.46f, 0.72f, 0, 0.09f, 0.12f, 1.02f);
    }
    mesh.with(TILE, Surface.STONE).box(0, 0.722f, 0, 0.86f, 0.008f, 0.86f);
    final House high = new House(0, 0.72f, 0, 0.46f, 0.46f, 0.46f, 0.2f, true);
    mesh.with(WALL, Surface.STONE).box(0, high.y(), 0, high.width(), high.wall(), high.depth());
    addWindows(high, 0.25f);
    mesh.with(TILE, Surface.TILES).pyramidRoof(high, 0.09f);
  }
}
