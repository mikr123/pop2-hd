package pop2.land3d;

import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import pop2.gfx.LandScene;
import pop2.logic.Position;
import pop2.logic.Tile;

/**
 * Bushes, flowers, tufts of grass and stones on land that is free, and jars beside the doors of houses. The game knows
 * nothing of them: they are low enough to hide nobody, make room for whatever is built, and the trees of the game are
 * clearly taller.
 */
final class Plants {

  private static final int CELLS = Position.MAP_CELLS;
  private static final int VARIANTS = 2;
  private static final int SPOTS_PER_CELL = 3;

  /**
   * Below this height of the shape is beach.
   */
  private static final float BEACH = 0.30f;

  private static final float ON_FARMLAND = 0.6f;

  /**
   * So far away from the edges of the layers they stand, in cells.
   */
  private static final float ROOM_TO_EDGE = 0.13f;

  private static final float GROW_SECONDS = 1.6f;
  private static final float VANISH_SECONDS = 0.35f;

  /**
   * Smaller houses have nothing to put beside the door.
   */
  private static final int FIRST_WITH_JARS = 3;

  private enum Kind {

    BUSH,
    SHRUB,
    DAISIES,
    BOULDERS,
    TUFT,
    DRY_TUFT,
    REEDS,
    AGAVE,
    FERN,
    STONES,
    HOUSEHOLD;

    private Mesh createMesh(int variant) {
      return switch (this) {
        case BUSH -> PlantModels.createBush(variant);
        case SHRUB -> PlantModels.createShrub(variant);
        case DAISIES -> PlantModels.createDaisies(variant);
        case BOULDERS -> PlantModels.createBoulders(variant);
        case TUFT -> PlantModels.createTuft(variant, false);
        case DRY_TUFT -> PlantModels.createTuft(variant, true);
        case REEDS -> PlantModels.createReeds(variant);
        case AGAVE -> PlantModels.createAgave(variant);
        case FERN -> PlantModels.createFern(variant);
        case STONES -> PlantModels.createStones(variant);
        case HOUSEHOLD -> PlantModels.createHousehold(variant);
      };
    }

    private boolean isFlat() {
      return this == TUFT || this == DRY_TUFT;
    }
  }

  /**
   * How often something stands on one of the spots of a cell.
   */
  private record Share(Kind kind, float share) {
  }

  /**
   * By the number of the world type.
   */
  private static final List<List<Share>> GROWTH =
      List.of(
          List.of(
              new Share(Kind.SHRUB, 0.05f),
              new Share(Kind.DAISIES, 0.17f),
              new Share(Kind.BOULDERS, 0.05f),
              new Share(Kind.TUFT, 0.22f)),
          List.of(new Share(Kind.BUSH, 0.06f), new Share(Kind.STONES, 0.05f), new Share(Kind.DRY_TUFT, 0.20f)),
          List.of(new Share(Kind.AGAVE, 0.045f), new Share(Kind.STONES, 0.06f), new Share(Kind.DRY_TUFT, 0.12f)),
          List.of(
              new Share(Kind.FERN, 0.10f),
              new Share(Kind.REEDS, 0.09f),
              new Share(Kind.BUSH, 0.03f),
              new Share(Kind.STONES, 0.02f),
              new Share(Kind.TUFT, 0.20f)));

  private final LandSurface surface;
  private final Material material;
  private final Node node = new Node("plants");
  private final Map<Kind, InstanceGroup[]> groups = new EnumMap<>(Kind.class);

  /**
   * How far the plants of each cell are grown (0 to 1).
   */
  private final float[] grown = new float[CELLS * CELLS];

  Plants(LandSurface surface, Material material) {
    this.surface = surface;
    this.material = material;
    for (final Kind kind : Kind.values()) {
      final InstanceGroup[] ofKind = new InstanceGroup[VARIANTS];
      for (int variant = 0; variant < VARIANTS; variant++) {
        ofKind[variant] = createGroup(kind, variant);
      }
      groups.put(kind, ofKind);
    }
  }

  private InstanceGroup createGroup(Kind kind, int variant) {
    final InstanceGroup group = new InstanceGroup(kind.name(), kind.createMesh(variant), material);
    group.setShadowMode(kind.isFlat() ? ShadowMode.Receive : ShadowMode.CastAndReceive);
    node.attachChild(group);
    return group;
  }

  Node getNode() {
    return node;
  }

  /**
   * paths: the cells with a path of a settlement (Paths.findCells). otherMap: everything is to be there at once.
   */
  void update(LandScene scene, byte[] paths, ScorchedGround scorched, boolean otherMap, float seconds) {
    groups.values().forEach(ofKind -> Arrays.stream(ofKind).forEach(InstanceGroup::clear));
    final LandScene.Area area = scene.area();
    for (int z = Math.max(0, area.top()); z < Math.min(CELLS, area.bottom()); z++) {
      for (int x = Math.max(0, area.left()); x < Math.min(CELLS, area.right()); x++) {
        final int cell = CELLS * z + x;
        final boolean free = isFree(scene, paths, cell) && !scorched.isBurnt(x + 0.5f, z + 0.5f);
        final float change = free ? seconds / GROW_SECONDS : -seconds / VANISH_SECONDS;
        grown[cell] = otherMap ? free ? 1 : 0 : FastMath.saturate(grown[cell] + change);
        if (grown[cell] > 0) {
          addPlants(scene, x, z);
        }
        final int size = scene.settlements()[cell] - 1;
        if (size >= FIRST_WITH_JARS) {
          addHousehold(scene, x, z, size);
        }
      }
    }
    groups.values().forEach(ofKind -> Arrays.stream(ofKind).forEach(InstanceGroup::finish));
  }

  private static boolean isFree(LandScene scene, byte[] paths, int cell) {
    final int tile = scene.tiles()[cell];
    return (tile == Tile.GRASS || tile == Tile.FARMLAND_1 || tile == Tile.FARMLAND_2)
        && scene.settlements()[cell] == 0
        && paths[cell] == 0;
  }

  private void addPlants(LandScene scene, int cellX, int cellZ) {
    final List<Share> growth = GROWTH.get(scene.worldType());
    final boolean likeFreeLand =
        scene.tiles()[CELLS * cellZ + cellX] == Tile.GRASS || WorldLook.of(scene.worldType()).isWithOwnFields();
    // (some corners of the land are lush, others bare)
    final float lush = (0.35f + 1.3f * Scatter.get(cellX / 3, cellZ / 3, 20)) * (likeFreeLand ? 1 : ON_FARMLAND);
    for (int spot = 0; spot < SPOTS_PER_CELL; spot++) {
      final int number = 30 + 10 * spot;
      final float x = cellX + 0.1f + 0.8f * Scatter.get(cellX, cellZ, number);
      final float z = cellZ + 0.1f + 0.8f * Scatter.get(cellX, cellZ, number + 1);
      final Kind kind = choose(growth, Scatter.get(cellX, cellZ, number + 2) / lush);
      if (kind != null && surface.getShapeHeight(x, z) > BEACH) {
        final float size = (0.8f + 0.45f * Scatter.get(cellX, cellZ, number + 3)) * grown[CELLS * cellZ + cellX];
        put(kind, x, z, size, Scatter.get(cellX, cellZ, number + 4));
      }
    }
  }

  private static Kind choose(List<Share> growth, float chance) {
    float left = chance;
    for (final Share share : growth) {
      left -= share.share();
      if (left < 0) {
        return share.kind();
      }
    }
    return null;
  }

  /**
   * Beside the door or gate, close to the wall.
   */
  private void addHousehold(LandScene scene, int cellX, int cellZ, int size) {
    final boolean ring = Paths.isRinged(size);
    final int front = cellZ + (ring ? 2 : 1);
    if (front >= CELLS
        || scene.settlements()[CELLS * front + cellX] != 0
        || scene.levels()[CELLS * front + cellX] != scene.levels()[CELLS * cellZ + cellX]) {
      return;
    }
    final float x = cellX + 0.5f + (Scatter.get(cellX, cellZ, 11) < 0.5f ? 0.24f : -0.42f);
    final float z = front + (ring ? 0.13f : 0.10f);
    put(Kind.HOUSEHOLD, x, z, 1, Scatter.get(cellX, cellZ, 12));
  }

  /**
   * chance: decides the variant and how it is turned.
   */
  private void put(Kind kind, float x, float z, float size, float chance) {
    final Vector3f place = surface.keepOffEdge(x, z, ROOM_TO_EDGE);
    groups.get(kind)[(int) (chance * VARIANTS) % VARIANTS].add(
        place.x, place.y, place.z, 40 * chance, size, size, 0, 0, 1, 1, 1, 0, 0, 0, 0, 0);
  }
}
