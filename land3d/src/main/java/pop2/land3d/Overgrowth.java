package pop2.land3d;

import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.BitSet;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;
import pop2.gfx.LandScene;
import pop2.logic.ObjectKind;
import pop2.logic.Position;
import pop2.logic.Tile;

/**
 * What deities let grow: flowers, and the fungus that kills whoever steps into it. The game knows for whole cells where
 * they are and how far the fungus is; here they come up and wither bit by bit.
 */
final class Overgrowth {

  /**
   * How far the fungus of each of these tiles is grown.
   */
  private static final float[] FUNGUS_GROWN = {0.50f, 0.62f, 0.75f, 0.88f, 1, 0.80f, 0.40f};

  private static final int CELLS = Position.MAP_CELLS;
  private static final int FLOWER_VARIANTS = 2;

  /**
   * How many spores hover over a cell at a time, and what rises there now and then.
   */
  private static final int SPORES = 5;

  private static final float WISP_CELLS = 0.30f;

  private static final float GROW_SECONDS = 1.4f;
  private static final float VANISH_SECONDS = 0.5f;
  private static final float WITHER_SECONDS = 0.8f;

  /**
   * The last plants of a cell come up when it is grown so far.
   */
  private static final float LATEST_START = 0.5f;

  /**
   * Groups of flowers in a row of a cell, and so many rows.
   */
  private static final int GROUPS_IN_ROW = 3;

  private static final int GROUPS_OF_FUNGUS = 5;

  private enum Kind {

    POPPIES(FlowerModels::createPoppies, FLOWER_VARIANTS),
    CORNFLOWERS(FlowerModels::createCornflowers, FLOWER_VARIANTS),
    DAISIES(FlowerModels::createDaisies, FLOWER_VARIANTS),
    TULIPS(FlowerModels::createTulips, FLOWER_VARIANTS),
    CACTI(FlowerModels::createCacti, FLOWER_VARIANTS),
    TALL_FUNGUS(MushroomModels::createTall, MushroomModels.VARIANTS),
    FUNGUS_GROUP(MushroomModels::createGroup, MushroomModels.VARIANTS);

    private final IntFunction<Mesh> model;
    private final int variants;

    Kind(IntFunction<Mesh> model, int variants) {
      this.model = model;
      this.variants = variants;
    }

    private IntFunction<Mesh> getModel() {
      return model;
    }

    private int getVariants() {
      return variants;
    }
  }

  /**
   * Which flowers grow, by the number of the world type; a kind that is there twice is twice as frequent.
   */
  private static final List<List<Kind>> FLOWERS_OF_WORLD =
      List.of(
          List.of(Kind.POPPIES, Kind.POPPIES, Kind.CORNFLOWERS, Kind.CORNFLOWERS, Kind.DAISIES),
          List.of(Kind.TULIPS),
          List.of(Kind.CACTI),
          List.of(Kind.CORNFLOWERS, Kind.CORNFLOWERS, Kind.POPPIES));

  private final LandSurface surface;
  private final Fires fires;
  private final Captives captives;
  private final Node node = new Node("overgrowth");
  private final Map<Kind, InstanceGroup[]> groups = new EnumMap<>(Kind.class);
  private float time;
  private final float[] flowers = new float[CELLS * CELLS];
  private final float[] fungus = new float[CELLS * CELLS];
  private final float[] withered = new float[CELLS * CELLS];
  private final ByteBuffer pixels = BufferUtils.createByteBuffer(CELLS * CELLS);
  private final Image image = new Image(Image.Format.Luminance8, CELLS, CELLS, pixels, ColorSpace.Linear);

  Overgrowth(LandSurface surface, Fires fires, Captives captives, Material plantMaterial, Material landMaterial) {
    this.surface = surface;
    this.fires = fires;
    this.captives = captives;
    for (final Kind kind : Kind.values()) {
      final InstanceGroup[] ofKind = new InstanceGroup[kind.getVariants()];
      for (int variant = 0; variant < kind.getVariants(); variant++) {
        ofKind[variant] = new InstanceGroup(kind.name(), kind.getModel().apply(variant), plantMaterial);
        ofKind[variant].setShadowMode(ShadowMode.CastAndReceive);
        node.attachChild(ofKind[variant]);
      }
      groups.put(kind, ofKind);
    }
    final Texture2D texture = new Texture2D(image);
    texture.setMagFilter(Texture.MagFilter.Bilinear);
    texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
    texture.setWrap(Texture.WrapMode.EdgeClamp);
    landMaterial.setTexture("Fungus", texture);
  }

  /**
   * Whether this class and the shader of the land draw a tile, not the original's picture.
   */
  static boolean isDrawn(int tile) {
    return tile == Tile.FLOWERS || isFungus(tile);
  }

  /**
   * Whether who walks there dies: neither in the youngest fungus nor in what is left of the oldest.
   */
  static boolean isDeadly(int tile) {
    return tile > Tile.YOUNG_FUNGUS && tile <= Tile.FUNGUS_LAST;
  }

  static boolean isFungus(int tile) {
    return tile >= Tile.YOUNG_FUNGUS && tile < Tile.YOUNG_FUNGUS + FUNGUS_GROWN.length;
  }

  Node getNode() {
    return node;
  }

  /**
   * otherMap: everything is to be there at once.
   */
  void update(LandScene scene, ScorchedGround scorched, boolean otherMap, float seconds) {
    time += seconds;
    pixels.clear();
    for (int cell = 0; cell < CELLS * CELLS; cell++) {
      grow(cell, scene.tiles()[cell], otherMap ? Float.MAX_VALUE : seconds);
      pixels.put((byte) Math.round(255 * fungus[cell]));
    }
    pixels.flip();
    image.setUpdateNeeded();
    groups.values().forEach(ofKind -> Arrays.stream(ofKind).forEach(InstanceGroup::clear));
    final BitSet walled = findWalled(scene);
    final LandScene.Area area = scene.area();
    for (int z = Math.max(0, area.top()); z < Math.min(CELLS, area.bottom()); z++) {
      for (int x = Math.max(0, area.left()); x < Math.min(CELLS, area.right()); x++) {
        final int cell = CELLS * z + x;
        final boolean built = scene.settlements()[cell] > 0 || walled.get(cell);
        if (flowers[cell] > 0 && !built && !scorched.isBurnt(x + 0.5f, z + 0.5f)) {
          addFlowers(FLOWERS_OF_WORLD.get(scene.worldType()), x, z);
        }
        if (fungus[cell] > 0) {
          addFungus(x, z);
        }
      }
    }
    groups.values().forEach(ofKind -> Arrays.stream(ofKind).forEach(InstanceGroup::finish));
  }

  /**
   * The cells with walls and outbuildings of settlements, which flowers would grow through.
   */
  private static BitSet findWalled(LandScene scene) {
    final BitSet walled = new BitSet(CELLS * CELLS);
    scene.bodies().stream()
        .map(LandScene.Foot::body)
        .filter(body -> body.kind() == ObjectKind.NONE)
        .forEach(body -> walled.set(body.id()));
    return walled;
  }

  private void grow(int cell, int tile, float seconds) {
    flowers[cell] = approach(flowers[cell], tile == Tile.FLOWERS ? 1 : 0, seconds);
    if (isFungus(tile)) {
      withered[cell] = tile < Tile.FUNGUS_LAST ? 0 : Math.min(1, withered[cell] + seconds / WITHER_SECONDS);
    }
    fungus[cell] = approach(fungus[cell], isFungus(tile) ? FUNGUS_GROWN[tile - Tile.YOUNG_FUNGUS] : 0, seconds);
  }

  private static float approach(float grown, float goal, float seconds) {
    return goal > grown
        ? Math.min(goal, grown + seconds / GROW_SECONDS)
        : Math.max(goal, grown - seconds / VANISH_SECONDS);
  }

  /**
   * How large a plant is when its cell is grown so far; chance decides whether it comes early or late.
   */
  private static float getSize(float grown, float chance) {
    final float start = LATEST_START * chance;
    return Blend.smoothStep(0, 1, (grown - start) / (1 - start));
  }

  private void addFlowers(List<Kind> kinds, int cellX, int cellZ) {
    for (int group = 0; group < GROUPS_IN_ROW * GROUPS_IN_ROW; group++) {
      final int number = 100 + 5 * group;
      final float x =
          cellX + (group % GROUPS_IN_ROW + 0.15f + 0.7f * Scatter.get(cellX, cellZ, number)) / GROUPS_IN_ROW;
      final float z =
          cellZ + (group / GROUPS_IN_ROW + 0.15f + 0.7f * Scatter.get(cellX, cellZ, number + 1)) / GROUPS_IN_ROW;
      final Kind kind = kinds.get((int) (kinds.size() * Scatter.get(cellX, cellZ, number + 2)));
      final float chance = Scatter.get(cellX, cellZ, number + 3);
      put(kind, x, z, (0.85f + 0.35f * chance) * getSize(flowers[CELLS * cellZ + cellX], chance), chance, 0);
    }
  }

  /**
   * One in the middle, small ones around it. Where the fungus swallows somebody, most of them make room.
   */
  private void addFungus(int cellX, int cellZ) {
    final int cell = CELLS * cellZ + cellX;
    final float room = 1 - captives.getFeeding(cell);
    final float chance = Scatter.get(cellX, cellZ, 150);
    final float x = cellX + 0.42f + 0.16f * Scatter.get(cellX, cellZ, 151);
    final float z = cellZ + 0.42f + 0.16f * Scatter.get(cellX, cellZ, 152);
    put(Kind.TALL_FUNGUS, x, z, room * (0.88f + 0.28f * chance) * getSize(fungus[cell], 0), chance, withered[cell]);
    for (int group = 0; group < GROUPS_OF_FUNGUS; group++) {
      final int number = 160 + 4 * group;
      final float angle =
          FastMath.TWO_PI * (group + chance + 0.5f * Scatter.get(cellX, cellZ, number)) / GROUPS_OF_FUNGUS;
      final float away = 0.29f + 0.12f * Scatter.get(cellX, cellZ, number + 1);
      final float own = Scatter.get(cellX, cellZ, number + 2);
      final boolean behind = FastMath.cos(angle) + FastMath.sin(angle) < -0.9f;
      final float groupX = cellX + 0.5f + away * FastMath.cos(angle);
      final float groupZ = cellZ + 0.5f + away * FastMath.sin(angle);
      put(
          Kind.FUNGUS_GROUP,
          groupX,
          groupZ,
          (behind ? 1 - captives.getFeeding(groupX, groupZ) : room) * (0.8f + 0.5f * own) * getSize(fungus[cell], own),
          own,
          withered[cell]);
    }
    addAir(cellX, cellZ, fungus[cell] * (1 - withered[cell]), room);
  }

  /**
   * Spores and thin smoke, and the light around what glows.
   */
  private void addAir(int cellX, int cellZ, float strength, float room) {
    final float ground = surface.getHeight(cellX + 0.5f, cellZ + 0.5f);
    fires.addGlimmer(
        new Vector3f(cellX + 0.5f, ground + 0.32f, cellZ + 0.5f),
        0.62f,
        0.11f * strength * room,
        Scatter.get(cellX, cellZ, 199));
    for (int spore = 0; spore < SPORES; spore++) {
      final int number = 200 + 4 * spore;
      final float share = Scatter.get(cellX, cellZ, number);
      if (share > strength) {
        continue;
      }
      final float turns = time * (0.10f + 0.08f * share) + share * 17;
      final float age = turns - (float) Math.floor(turns);
      final float sway = 0.08f * FastMath.sin(1.3f * time + 40 * share);
      fires.addSpore(
          new Vector3f(
              cellX + Scatter.get(cellX, cellZ, number + 1) + sway,
              ground + 0.12f + 0.85f * age,
              cellZ + Scatter.get(cellX, cellZ, number + 2) - sway),
          0.030f + 0.026f * share,
          age,
          10 * share);
    }
    final float chance = Scatter.get(cellX, cellZ, 240);
    if (chance < WISP_CELLS * strength) {
      final float turns = 0.17f * time + 31 * chance;
      final float age = turns - (float) Math.floor(turns);
      fires.addWisp(
          new Vector3f(cellX + 0.5f, ground + 0.45f + 0.60f * age, cellZ + 0.5f),
          0.20f + 0.16f * age,
          age,
          50 * chance);
    }
  }

  /**
   * chance: decides the variant and how it is turned.
   */
  private void put(Kind kind, float x, float z, float size, float chance, float dead) {
    if (size > 0) {
      groups.get(kind)[(int) (chance * 10) % kind.getVariants()].add(
          x,
          surface.getHeight(x, z),
          z,
          40 * chance,
          size * (1 - 0.25f * dead),
          size * (1 - 0.35f * dead),
          0.55f * dead,
          0.62f * dead,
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
}
