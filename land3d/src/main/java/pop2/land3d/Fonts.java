package pop2.land3d;

import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import pop2.gfx.LandScene;
import pop2.logic.ObjectKind;
import pop2.logic.Position;
import pop2.logic.Tile;

/**
 * Baptismal fonts, whose water wins people over to the other deity: Font.glsllib draws the basin and its water, here
 * are the stones and plants around it and the light that rises when somebody steps in.
 */
final class Fonts {

  /**
   * Of the water (cells). (Also in Font.glsllib.)
   */
  static final float RADIUS = 0.335f;

  private static final int CELLS = Position.MAP_CELLS;
  private static final int BYTES_PER_CELL = 4;
  private static final float OPEN_SECONDS = 1.1f;
  private static final float CLOSE_SECONDS = 0.5f;
  private static final int PLANTS = 7;
  private static final int MOTES = 3;

  /**
   * How long the light of a conversion lasts at least, however fast the game runs.
   */
  private static final float SHINE_SECONDS = 1.6f;

  private static final float RINGS_PER_SECOND = 1.1f;
  private static final int RISING_LIGHTS = 14;
  private static final int DROPS = 12;

  private final LandSurface surface;
  private final Fires fires;
  private final Node node = new Node("fonts");
  private final List<InstanceGroup> rings = new ArrayList<>();
  private final InstanceGroup[] reeds = new InstanceGroup[2];
  private final InstanceGroup tufts;
  private final List<InstanceGroup> groups = new ArrayList<>();
  private final List<Vector4f> lights = new ArrayList<>();
  private final float[] open = new float[CELLS * CELLS];

  /**
   * How long it will still shine (seconds).
   */
  private final float[] shining = new float[CELLS * CELLS];

  private final ByteBuffer states = BufferUtils.createByteBuffer(BYTES_PER_CELL * CELLS * CELLS);
  private final Image stateImage = new Image(Image.Format.RGBA8, CELLS, CELLS, states, ColorSpace.Linear);
  private float time;

  Fonts(LandSurface surface, Fires fires, Material plantMaterial, Material landMaterial) {
    this.surface = surface;
    this.fires = fires;
    for (final WorldLook look : WorldLook.values()) {
      rings.add(createGroup("font", look.createFontRing(), plantMaterial));
    }
    for (int variant = 0; variant < reeds.length; variant++) {
      reeds[variant] = createGroup("font reeds", PlantModels.createReeds(variant), plantMaterial);
    }
    tufts = createGroup("font grass", PlantModels.createTuft(0, false), plantMaterial);
    final Texture2D stateTexture = new Texture2D(stateImage);
    stateTexture.setMagFilter(Texture.MagFilter.Nearest);
    stateTexture.setMinFilter(Texture.MinFilter.NearestNoMipMaps);
    landMaterial.setTexture("Fonts", stateTexture);
  }

  /**
   * The tile to draw as the ground of a cell: under a font that of the land around it, or every font in a field would
   * lie in a patch of meadow.
   */
  static int getGroundTile(int[] tiles, int cell) {
    if (tiles[cell] != Tile.FONT) {
      return tiles[cell];
    }
    final int x = cell % CELLS;
    final int y = cell / CELLS;
    int first = 0;
    int second = 0;
    for (int side = 0; side < 4; side++) {
      final int besideX = Math.clamp(x + (side == 0 ? -1 : side == 1 ? 1 : 0), 0, CELLS - 1);
      final int besideY = Math.clamp(y + (side == 2 ? -1 : side == 3 ? 1 : 0), 0, CELLS - 1);
      final int beside = tiles[CELLS * besideY + besideX];
      first += beside == Tile.FARMLAND_1 ? 1 : 0;
      second += beside == Tile.FARMLAND_2 ? 1 : 0;
    }
    if (Math.max(first, second) < 2 || first == second) {
      return Tile.GRASS;
    }
    return first > second ? Tile.FARMLAND_1 : Tile.FARMLAND_2;
  }

  private InstanceGroup createGroup(String name, Mesh mesh, Material material) {
    final InstanceGroup group = new InstanceGroup(name, mesh, material);
    group.setShadowMode(ShadowMode.CastAndReceive);
    node.attachChild(group);
    groups.add(group);
    return group;
  }

  Node getNode() {
    return node;
  }

  /**
   * The light that conversions throw on everything around: places and strengths.
   */
  List<Vector4f> getLights() {
    return lights;
  }

  /**
   * otherMap: everything is to be there at once.
   */
  void update(LandScene scene, boolean otherMap, float seconds) {
    time += seconds;
    lights.clear();
    groups.forEach(InstanceGroup::clear);
    for (final LandScene.Foot foot : scene.bodies()) {
      if (foot.body().kind() == ObjectKind.CONVERTED) {
        final int cell = CELLS * (int) foot.y() + (int) foot.x();
        shining[cell] = shining[cell] > 0 ? Math.max(shining[cell], 0.5f * SHINE_SECONDS) : SHINE_SECONDS;
      }
    }
    final LandScene.Area area = scene.area();
    states.clear();
    for (int cell = 0; cell < CELLS * CELLS; cell++) {
      final boolean font = scene.tiles()[cell] == Tile.FONT;
      open[cell] =
          otherMap
              ? font ? 1 : 0
              : FastMath.saturate(open[cell] + (font ? seconds / OPEN_SECONDS : -seconds / CLOSE_SECONDS));
      shining[cell] = otherMap || !font ? 0 : Math.max(0, shining[cell] - seconds);
      final int x = cell % CELLS;
      final int z = cell / CELLS;
      if (open[cell] == 0) {
        states.putInt(0);
        continue;
      }
      final float shine = Math.min(1, 2 * shining[cell] / SHINE_SECONDS);
      final float turns = time * RINGS_PER_SECOND;
      states
          .put(Blend.toByte(FastMath.sqrt(open[cell])))
          .put(Blend.toByte(turns - FastMath.floor(turns)))
          .put(Blend.toByte(shine))
          .put((byte) 0);
      if (x >= area.left() && x < area.right() && z >= area.top() && z < area.bottom()) {
        addSurroundings(scene.worldType(), x, z, open[cell]);
        addLight(x, z, open[cell], shine);
      }
    }
    states.flip();
    stateImage.setUpdateNeeded();
    groups.forEach(InstanceGroup::finish);
  }

  private void addSurroundings(int worldType, int cellX, int cellZ, float grown) {
    // (the stones come up out of the ground around the water)
    final float risen = Blend.smoothStep(0.25f, 1, grown);
    put(
        rings.get(worldType),
        cellX + 0.5f,
        cellZ + 0.5f,
        new Vector3f(1, risen, 1),
        0.12f * (risen - 1),
        FastMath.TWO_PI * Scatter.get(cellX, cellZ, 60));
    for (int plant = 0; plant < PLANTS; plant++) {
      // (at the back and at the sides; in front they would hide the water)
      final float angle = 2.0f + (plant + 0.8f * Scatter.get(cellX, cellZ, 61 + plant)) * 3.9f / PLANTS;
      final float away = 0.45f + 0.03f * Scatter.get(cellX, cellZ, 71 + plant);
      final float share = Scatter.get(cellX, cellZ, 81 + plant);
      final boolean behind = FastMath.cos(angle) + FastMath.sin(angle) < -0.4f;
      final float size = (behind ? 0.62f + 0.3f * share : 0.7f) * risen;
      put(
          behind ? reeds[plant % reeds.length] : tufts,
          cellX + 0.5f + away * FastMath.cos(angle),
          cellZ + 0.5f + away * FastMath.sin(angle),
          new Vector3f(size, size, size),
          0,
          40 * share);
    }
  }

  private void put(InstanceGroup group, float x, float z, Vector3f size, float above, float heading) {
    group.add(x, surface.getHeight(x, z) + above, z, heading, size.x, size.y, 0, 0, 1, 1, 1, 0, 0, 0, 0, 0);
  }

  private void addLight(int cellX, int cellZ, float strength, float shine) {
    final Vector3f middle = new Vector3f(cellX + 0.5f, surface.getHeight(cellX + 0.5f, cellZ + 0.5f), cellZ + 0.5f);
    final float own = Scatter.get(cellX, cellZ, 91);
    for (int mote = 0; mote < MOTES; mote++) {
      addMote(middle, own + 0.37f * mote, 0.16f, 0.35f, 0.030f, 0.55f * strength);
    }
    if (shine == 0) {
      return;
    }
    fires.addBlessing(middle, 0.30f, 1.15f, shine);
    for (int mote = 0; mote < RISING_LIGHTS; mote++) {
      addMote(middle, own + 0.618f * mote, 0.75f, 1.05f, 0.045f, shine);
    }
    for (int drop = 0; drop < DROPS; drop++) {
      final float turns = 1.6f * time + 0.618f * drop;
      final float age = turns - FastMath.floor(turns);
      final float angle = 2.4f * drop + 1.7f * FastMath.floor(turns);
      final float away = 0.07f + 0.22f * age;
      final float high = 1.15f * age * (1 - age) - 0.03f;
      fires.addDrop(middle.add(away * FastMath.cos(angle), high, away * FastMath.sin(angle)), 0.030f, age);
    }
    lights.add(new Vector4f(middle.x, middle.y + 0.35f, middle.z, 0.55f * shine));
  }

  /**
   * A point of light that rises from the water.
   */
  private void addMote(Vector3f middle, float share, float perSecond, float height, float size, float strength) {
    final float turns = perSecond * time + share;
    final float age = turns - FastMath.floor(turns);
    final float angle = 23 * share + 1.3f * time * perSecond + 5 * FastMath.floor(turns);
    final float away = 0.05f + 0.18f * (0.5f + 0.5f * FastMath.sin(11 * share + 3 * FastMath.floor(turns)));
    final float brightness = strength * FastMath.sin(FastMath.PI * age);
    fires.addMote(
        middle.add(away * FastMath.cos(angle), height * age, away * FastMath.sin(angle)), size, brightness, 31 * share);
  }
}
