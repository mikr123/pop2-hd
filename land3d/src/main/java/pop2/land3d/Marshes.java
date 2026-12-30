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
import java.util.EnumMap;
import java.util.Map;
import pop2.gfx.LandScene;
import pop2.logic.Position;
import pop2.logic.Tile;

/**
 * The swamps a deity lets the land sink into: Marsh.glsllib draws the water and the mud, here is what grows and rots
 * there, the gas that bubbles up and the lights that lure people into it.
 */
final class Marshes {

  private static final int TILES = 4;
  private static final int CELLS = Position.MAP_CELLS;
  private static final int BYTES_PER_CELL = 4;
  private static final float SINK_SECONDS = 1.8f;
  private static final float DRY_SECONDS = 0.8f;

  /**
   * In this part of its time a bubble swells; then it bursts and leaves a ring. (Also in Marsh.glsllib.)
   */
  private static final float SWELLS = 0.55f;

  private static final int REEDS = 4;
  private static final float LIGHT_CELLS = 0.30f;

  /**
   * How much of the cells has one of these.
   */
  private static final float STUMPS = 0.20f;

  private static final float LOGS = 0.34f;
  private static final float BONES = 0.46f;

  private enum Kind {

    REEDS,
    OTHER_REEDS,
    STUMP,
    OTHER_STUMP,
    BONES,
    LOG,
    BUBBLE;

    private Mesh createMesh() {
      return switch (this) {
        case REEDS -> PlantModels.createReeds(0);
        case OTHER_REEDS -> PlantModels.createReeds(1);
        case STUMP -> MarshModels.createStump(0);
        case OTHER_STUMP -> MarshModels.createStump(1);
        case BONES -> MarshModels.createBones();
        case LOG -> MarshModels.createLog();
        case BUBBLE -> MarshModels.createBubble();
      };
    }
  }

  private final LandSurface surface;
  private final Fires fires;
  private final Node node = new Node("marshes");
  private final Map<Kind, InstanceGroup> groups = new EnumMap<>(Kind.class);
  private final float[] sunk = new float[CELLS * CELLS];
  private final ByteBuffer depths = BufferUtils.createByteBuffer(CELLS * CELLS);
  private final Image depthImage = new Image(Image.Format.Luminance8, CELLS, CELLS, depths, ColorSpace.Linear);
  private final ByteBuffer bubbles = BufferUtils.createByteBuffer(BYTES_PER_CELL * CELLS * CELLS);
  private final Image bubbleImage = new Image(Image.Format.RGBA8, CELLS, CELLS, bubbles, ColorSpace.Linear);
  private float time;

  Marshes(LandSurface surface, Fires fires, Material plantMaterial, Material landMaterial) {
    this.surface = surface;
    this.fires = fires;
    for (final Kind kind : Kind.values()) {
      final InstanceGroup group = new InstanceGroup(kind.name(), kind.createMesh(), plantMaterial);
      group.setShadowMode(kind == Kind.BUBBLE ? ShadowMode.Receive : ShadowMode.CastAndReceive);
      node.attachChild(group);
      groups.put(kind, group);
    }
    final Texture2D depthTexture = new Texture2D(depthImage);
    depthTexture.setMagFilter(Texture.MagFilter.Bilinear);
    depthTexture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
    depthTexture.setWrap(Texture.WrapMode.EdgeClamp);
    landMaterial.setTexture("Marshes", depthTexture);
    final Texture2D bubbleTexture = new Texture2D(bubbleImage);
    bubbleTexture.setMagFilter(Texture.MagFilter.Nearest);
    bubbleTexture.setMinFilter(Texture.MinFilter.NearestNoMipMaps);
    landMaterial.setTexture("MarshBubbles", bubbleTexture);
  }

  /**
   * Whether this class and the shader of the land draw a tile, not the original's picture.
   */
  static boolean isDrawn(int tile) {
    return tile >= Tile.SWAMP && tile < Tile.SWAMP + TILES;
  }

  Node getNode() {
    return node;
  }

  /**
   * otherMap: everything is to be there at once.
   */
  void update(LandScene scene, boolean otherMap, float seconds) {
    time += seconds;
    groups.values().forEach(InstanceGroup::clear);
    final LandScene.Area area = scene.area();
    depths.clear();
    bubbles.clear();
    for (int cell = 0; cell < CELLS * CELLS; cell++) {
      final boolean marsh = isDrawn(scene.tiles()[cell]);
      sunk[cell] =
          otherMap
              ? marsh ? 1 : 0
              : FastMath.saturate(sunk[cell] + (marsh ? seconds / SINK_SECONDS : -seconds / DRY_SECONDS));
      depths.put((byte) Math.round(255 * sunk[cell]));
      final int x = cell % CELLS;
      final int z = cell / CELLS;
      if (sunk[cell] > 0 && x >= area.left() && x < area.right() && z >= area.top() && z < area.bottom()) {
        addGrowth(x, z, Blend.smoothStep(0.45f, 1, sunk[cell]));
        addLight(x, z, sunk[cell]);
        addBubble(x, z, sunk[cell]);
      } else {
        bubbles.putInt(0);
      }
    }
    depths.flip();
    bubbles.flip();
    depthImage.setUpdateNeeded();
    bubbleImage.setUpdateNeeded();
    groups.values().forEach(InstanceGroup::finish);
  }

  private void addGrowth(int cellX, int cellZ, float grown) {
    if (grown == 0) {
      return;
    }
    for (int reed = 0; reed < REEDS; reed++) {
      final int number = 420 + 4 * reed;
      // (at the back, where they hide nobody)
      final float along = (reed + 0.15f + 0.7f * Scatter.get(cellX, cellZ, number)) / REEDS;
      final float aside = 0.10f + 0.16f * Scatter.get(cellX, cellZ, number + 1);
      final boolean left = Scatter.get(cellX, cellZ, 419) < 0.5f;
      final float share = Scatter.get(cellX, cellZ, number + 2);
      if (share < 0.62f) {
        put(
            share < 0.31f ? Kind.REEDS : Kind.OTHER_REEDS,
            cellX + (left ? aside : along),
            cellZ + (left ? along : aside),
            grown * (0.75f + 0.6f * share),
            40 * share);
      }
    }
    final float choice = Scatter.get(cellX, cellZ, 400);
    final float x = cellX + 0.38f + 0.2f * Scatter.get(cellX, cellZ, 401);
    final float z = cellZ + 0.38f + 0.2f * Scatter.get(cellX, cellZ, 402);
    if (choice < STUMPS) {
      put(choice < STUMPS / 2 ? Kind.STUMP : Kind.OTHER_STUMP, x, z, 1.15f * grown, 50 * choice);
    } else if (choice < LOGS) {
      put(Kind.LOG, x, z, 1.1f * grown, 50 * choice);
    } else if (choice < BONES) {
      put(Kind.BONES, x, z, 1.15f * grown, 50 * choice);
    }
  }

  private void put(Kind kind, float x, float z, float size, float heading) {
    groups.get(kind).add(x, surface.getHeight(x, z) - 0.03f, z, heading, size, size, 0, 0, 1, 1, 1, 0, 0, 0, 0, 0);
  }

  /**
   * A will-o'-the-wisp that wanders over the water and goes out now and then.
   */
  private void addLight(int cellX, int cellZ, float strength) {
    final float share = Scatter.get(cellX, cellZ, 440);
    if (share > LIGHT_CELLS) {
      return;
    }
    final float own = 90 * share;
    final float burning = strength * FastMath.saturate(0.75f + 0.9f * FastMath.sin(0.55f * time + own));
    if (burning > 0) {
      final float x = cellX + 0.5f + 0.42f * FastMath.sin(0.31f * time + own) + 0.12f * FastMath.sin(1.1f * time);
      final float z = cellZ + 0.5f + 0.42f * FastMath.cos(0.23f * time + 2 * own) + 0.12f * FastMath.cos(0.9f * time);
      final float high = 0.42f + 0.10f * FastMath.sin(0.8f * time + own);
      fires.addMarshLight(new Vector3f(x, surface.getHeight(x, z) + high, z), 0.17f, burning, own);
    }
  }

  /**
   * One place after the other where gas comes up.
   */
  private void addBubble(int cellX, int cellZ, float strength) {
    final float share = Scatter.get(cellX, cellZ, 450);
    final float turns = time * (0.24f + 0.16f * share) + 19 * share;
    final float age = turns - FastMath.floor(turns);
    final int number = 451 + 2 * ((int) turns % 40);
    final float inX = 0.32f + 0.36f * Scatter.get(cellX, cellZ, number);
    final float inZ = 0.32f + 0.36f * Scatter.get(cellX, cellZ, number + 1);
    bubbles.put(Blend.toByte(inX)).put(Blend.toByte(inZ)).put(Blend.toByte(age)).put(Blend.toByte(strength));
    if (age < SWELLS && strength == 1) {
      final float swollen = age / SWELLS;
      final float size = (0.045f + 0.035f * share) * FastMath.sqrt(swollen);
      final float x = cellX + inX;
      final float z = cellZ + inZ;
      groups
          .get(Kind.BUBBLE)
          .add(
              x,
              surface.getHeight(x, z) - 0.55f * size * (1 - swollen),
              z,
              0,
              size,
              size * (0.8f + 0.25f * swollen),
              0,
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
}
