package pop2.land3d;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState.FaceCullMode;
import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Node;
import com.jme3.texture.Texture2D;
import java.util.HashMap;
import java.util.Map;
import pop2.gfx.LandScene;
import pop2.logic.ObjectKind;
import pop2.logic.Position;

/**
 * Tidal waves: breakers that roll over the sea, with their spray and what they leave behind.
 *
 * <p>In the game a wave is a row of pieces side by side, each one cell wide. Here the pieces of a row join; towards its
 * ends the wave runs out.
 */
final class TidalWaves {

  /**
   * Then they repeat: the random values get coarse for large numbers.
   */
  private static final int DIFFERENT_DROPS = 4096;

  private static final float HEIGHT = 1.6f;

  /**
   * How far the water behind the crest is raised (cells). (BreakerMesh)
   */
  private static final float LENGTH = 3.1f;

  private static final float GROW_SECONDS = 0.6f;

  /**
   * The game has ended a piece: it goes on for so long while it breaks down.
   */
  private static final float BREAK_SECONDS = 0.45f;

  /**
   * Pieces belong to the same row up to this distance between their crests (cells).
   */
  private static final float SAME_ROW = 0.3f;

  /**
   * So many cells before its end a row begins to run out.
   */
  private static final int RUNNING_OUT = 2;

  private static final int CREST_FOAMS = 18;
  private static final int CREST_SPRAYS = 9;
  private static final int FOOT_FOAMS = 4;
  private static final int SPLASH_FOAMS = 9;
  private static final int SPLASH_SPRAYS = 9;

  /**
   * How far before the crest the thrown water comes down (cells).
   */
  private static final float FOOT = 1.15f;

  private final LandSurface surface;
  private final Fires fires;
  private final Material landMaterial;
  private final Material seaMaterial;
  private final Material material;
  private final InstanceGroup group;
  private final WaveTrail trail = new WaveTrail();
  private final Flotsam flotsam;
  private final Node node = new Node("tidal waves");
  private final Map<Integer, Piece> pieces = new HashMap<>();
  private LandScene.Area lastArea;
  private float time;

  /**
   * modelMaterial: that of the simple models.
   */
  TidalWaves(
      LandSurface surface,
      Fires fires,
      AssetManager assets,
      Texture2D noise,
      Vector3f toSun,
      Material landMaterial,
      Material seaMaterial,
      Material modelMaterial) {
    this.surface = surface;
    this.fires = fires;
    this.landMaterial = landMaterial;
    this.seaMaterial = seaMaterial;
    material = new Material(assets, "pop2/land3d/Wave.j3md");
    material.setTexture("Noise", noise);
    material.setVector3("ToSun", toSun);
    SeeThrough.applyTo(material);
    material.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
    group = new InstanceGroup("tidal waves", BreakerMesh.create(), material);
    group.setQueueBucket(Bucket.Transparent);
    group.setShadowMode(ShadowMode.Off);
    TransparentOrder.WAVES.applyTo(group);
    flotsam = new Flotsam(surface, modelMaterial);
    node.attachChild(group);
    node.attachChild(flotsam.getNode());
    landMaterial.setTexture("WaveTrail", trail.getTexture());
    seaMaterial.setTexture("WaveTrail", trail.getTexture());
  }

  Node getNode() {
    return node;
  }

  Material getMaterial() {
    return material;
  }

  static boolean isShown(LandScene.Body body) {
    return body.kind() == ObjectKind.TIDAL_WAVE;
  }

  void update(LandScene scene, boolean otherMap, float seconds) {
    time += seconds;
    material.setFloat("WaveTime", time);
    if (otherMap) {
      pieces.clear();
      trail.clear();
      flotsam.clear();
    }
    final boolean otherView = lastArea != null && !lastArea.equals(scene.area());
    for (final LandScene.Foot foot : scene.bodies()) {
      if (isShown(foot.body())) {
        note(foot, otherView);
      }
    }
    lastArea = scene.area();
    pieces.values().removeIf(piece -> !piece.isLeft(seconds));
    final Map<Long, Piece> places = new HashMap<>();
    pieces.values().forEach(piece -> places.put(piece.getRowKey(0), piece));
    trail.fade(seconds);
    group.clear();
    for (final Piece piece : pieces.values()) {
      show(piece, places, scene.area());
      addFoam(piece, scene.area());
      if (piece.takeNewCell()) {
        tearAway(scene, piece);
      }
    }
    group.finish();
    flotsam.update(scene.area(), this, seconds);
    if (trail.isVisible()) {
      trail.upload();
    }
    landMaterial.setBoolean("Flooded", trail.isVisible());
    seaMaterial.setBoolean("Flooded", trail.isVisible());
  }

  private void note(LandScene.Foot foot, boolean otherView) {
    final float heading = (float) foot.body().heading();
    final int wayX = Math.round(FastMath.sin(heading));
    final int wayZ = Math.round(FastMath.cos(heading));
    // (a piece runs exactly along the edge of its cells; between two ticks its place is moved sideways on the picture,
    // half of it along each axis of the map)
    final float beside = (float) (wayX == 0 ? foot.x() : foot.y());
    final int lane = Math.round(beside);
    final float along = (float) (wayX == 0 ? foot.y() : foot.x()) - (beside - lane);
    final Piece known = pieces.get(foot.body().id());
    if (known != null && known.isSame(wayX, wayZ, lane, along)) {
      known.follow(along);
      return;
    }
    final Piece piece = new Piece(wayX, wayZ, lane, along);
    // (where the view was moved to, the wave has long been there)
    piece.setStrength(otherView ? 1 : 0);
    pieces.put(foot.body().id(), piece);
  }

  private static boolean isWithin(LandScene.Area area, float x, float z) {
    return x > area.left() && x < area.right() && z > area.top() && z < area.bottom();
  }

  /**
   * The piece of the same row so many cells beside this one, or null.
   */
  private static Piece findBeside(Piece piece, Map<Long, Piece> places, int side) {
    for (int step = -1; step <= 1; step++) {
      final Piece other = places.get(piece.getRowKey(side) + step);
      if (other != null && Math.abs(other.getAlong() - piece.getAlong()) < SAME_ROW) {
        return other;
      }
    }
    return null;
  }

  /**
   * How far the row goes on to one side (-1 or 1) of a piece, in cells, as far as it matters. A piece that still grows
   * counts for less.
   */
  private static float measureRow(Piece piece, Map<Long, Piece> places, LandScene.Area area, int side) {
    float length = 0;
    for (int step = 1; step <= RUNNING_OUT; step++) {
      if (!isWithin(area, piece.getX(side * step), piece.getZ(side * step))) {
        return RUNNING_OUT;
      }
      final Piece other = findBeside(piece, places, side * step);
      if (other == null) {
        break;
      }
      length += other.getShownStrength();
    }
    return length;
  }

  private static float runOut(float toLeft, float toRight) {
    return Blend.smoothStep(0, RUNNING_OUT, Math.min(toLeft, toRight));
  }

  private void show(Piece piece, Map<Long, Piece> places, LandScene.Area area) {
    final float own = piece.getShownStrength();
    final float toLeft = measureRow(piece, places, area, -1);
    final float toRight = measureRow(piece, places, area, 1);
    piece.setShown(runOut(toLeft + 0.5f * own, toRight + 0.5f * own));
    group.add(
        piece.getX(0),
        0,
        piece.getZ(0),
        HEIGHT,
        piece.getWayX(),
        piece.getWayZ(),
        runOut(toLeft, toRight + own),
        runOut(toLeft + own, toRight),
        piece.getShown(),
        piece.getEnded() / BREAK_SECONDS,
        0,
        0,
        0,
        0,
        0,
        0);
    trail.add(piece.getX(0), piece.getZ(0), piece.getWayX(), piece.getWayZ(), Math.min(1, 1.6f * piece.getShown()));
  }

  /**
   * The crest at a place across the way of a wave. (Wave.vert)
   *
   * @param high its height as a part of HEIGHT
   * @param topple how far it topples over (0 to 1)
   * @param bow how far it is before the straight line of the row (cells)
   * @param plunge how far the lip has come down to the foot (0 to 1)
   */
  private record Crest(float high, float topple, float bow, float plunge) {
  }

  private Crest findCrest(Piece piece, float side) {
    final float beside = piece.getLane() + 0.5f + side;
    final float number = 7 * piece.getWayX() + 13 * piece.getWayZ();
    final float swell =
        0.5f
            + 0.27f * FastMath.sin(0.85f * beside + number + 0.55f * time)
            + 0.23f * FastMath.sin(1.9f * beside - 1.3f * number - 0.40f * time);
    final float topple = Blend.smoothStep(0.02f, 0.30f, swell);
    final float arch = findArch(beside, number);
    final float middle = 1 - arch * arch;
    return new Crest(
        0.64f + 0.26f * swell + 0.24f * middle,
        topple,
        0.28f * FastMath.sin(0.47f * beside + 0.7f * number + 0.2f * time) + 0.16f * middle,
        topple * findPlunge(arch));
  }

  /**
   * Where in its arch a place is: 0 in the middle, -1 and 1 where the lip plunges down to the foot between two arches.
   * (WaveArches.glsllib)
   */
  private float findArch(float beside, float number) {
    final float even = (beside + 0.55f * FastMath.sin(0.8f * beside + number)) / 5.0f + 0.37f * number + 0.03f * time;
    return 2 * (even - FastMath.floor(even)) - 1;
  }

  private static float findPlunge(float arch) {
    final float side = Math.min(Math.abs(arch) / 0.97f, 1);
    return (1 - FastMath.sqrt(1 - 0.96f * side * side)) / 0.8f;
  }

  /**
   * The height of the water at a place: that of the wave behind and at its crest, else 0.
   */
  float getWaterHeight(float x, float z) {
    float height = 0;
    for (final Piece piece : pieces.values()) {
      final float fromX = x - piece.getX(0);
      final float fromZ = z - piece.getZ(0);
      final float side = piece.getWayX() == 0 ? fromX : fromZ;
      final float before = fromX * piece.getWayX() + fromZ * piece.getWayZ();
      if (Math.abs(side) <= 0.5f && before > -LENGTH && before < 0.8f) {
        final Crest crest = findCrest(piece, side);
        final float back = Blend.smoothStep(-LENGTH, 0.1f, before - crest.bow());
        final float face = 1 - Blend.smoothStep(0.1f, 0.5f, before - crest.bow());
        height = Math.max(height, HEIGHT * crest.high() * piece.getShown() * back * face);
      }
    }
    return height;
  }

  /**
   * Foam and drops. They have no memory: where one is follows from the time and its number.
   */
  private void addFoam(Piece piece, LandScene.Area area) {
    if (piece.getShown() < 0.05f) {
      return;
    }
    final boolean atLand = getGround(piece, FOOT + 0.3f) > 0.03f;
    final int kinds = CREST_FOAMS + CREST_SPRAYS + FOOT_FOAMS + (atLand ? SPLASH_FOAMS + SPLASH_SPRAYS : 0);
    for (int index = 0; index < kinds; index++) {
      final float passed = time * (0.9f + 0.5f * getRandom(index, 3)) + index * 0.618034f + 0.37f * piece.getLane();
      final float age = passed - FastMath.floor(passed);
      final int number = index + kinds * (int) (passed % 100) + 131 * piece.getLane();
      final float side = getRandom(number, 4) - 0.5f;
      final Crest crest = findCrest(piece, side);
      final float top = HEIGHT * crest.high() * piece.getShown();
      final float chance = getRandom(number, 5);
      final int kind = index - CREST_FOAMS;
      if (index < CREST_FOAMS) { // (tumbles down before the face)
        final float size = (0.08f + 0.14f * chance) * (0.45f + 0.55f * crest.topple() + 0.60f * crest.plunge());
        if (index % 2 == 0) { // (drips from the edge of the lip: BreakerMesh, Wave.vert)
          final float edge = 0.95f - 0.74f * crest.plunge() - 0.35f * (1 - crest.topple());
          final float reach = crest.bow() + 0.25f + 0.45f * crest.topple() + 0.42f * crest.plunge() + 0.10f * age;
          final float up = top * edge + 0.10f * (0.5f - chance) - 0.45f * age * age;
          put(piece, area, side, reach, up, 0.75f * size * (1.0f - 0.3f * age), age, number, true);
        } else { // (where the lip has plunged they cover the whole fall)
          final float fallen = Math.min(1, crest.plunge() * (0.2f + 0.8f * getRandom(number, 6)) + 0.3f * age);
          final float reach = crest.bow() + 0.08f + 0.50f * crest.topple() + 0.52f * crest.topple() * fallen;
          final float up = top * (1.0f - (0.30f + 0.60f * crest.plunge()) * fallen) + 0.10f * (chance - 0.3f);
          put(piece, area, side, reach, up, size * (0.8f + 0.5f * age), age, number, true);
        }
      } else if (kind < CREST_SPRAYS) { // (torn off by the wind, it stays behind)
        final float up = top * 0.98f + 0.32f * age * (1 - 0.6f * age) + 0.05f;
        put(piece, area, side, crest.bow() + 0.2f - 0.7f * age, up, 0.11f + 0.20f * chance, age, number, false);
      } else if (kind < CREST_SPRAYS + FOOT_FOAMS) {
        final float reach = crest.bow() + FOOT - 0.25f + 0.45f * age;
        put(piece, area, side, reach, 0.05f + 0.10f * age, 0.10f + 0.12f * chance, age, number, true);
      } else { // (thrown up where it hits the land)
        final boolean foam = kind < CREST_SPRAYS + FOOT_FOAMS + SPLASH_FOAMS;
        final float speed = (foam ? 2.3f : 3.4f) + 2.2f * getRandom(number, 8);
        final float up = 0.15f + speed * age * (1 - 0.85f * age);
        final float size = foam ? 0.14f + 0.20f * chance : 0.18f + 0.26f * chance;
        put(piece, area, side, FOOT - 0.2f + 0.45f * age * getRandom(number, 7), up, size, age, number, foam);
      }
    }
  }

  private void put(
      Piece piece,
      LandScene.Area area,
      float side,
      float before,
      float up,
      float size,
      float age,
      int number,
      boolean foam) {
    final float x = piece.getX(side) + before * piece.getWayX();
    final float z = piece.getZ(side) + before * piece.getWayZ();
    if (!isWithin(area, x, z)) {
      return;
    }
    final Vector3f place = new Vector3f(x, Math.max(Math.max(0, surface.getHeight(x, z)), up), z);
    final float shown = size * (0.4f + 0.6f * piece.getShown());
    if (foam) {
      fires.addFoam(place, shown, age, 7.31f * number);
    } else {
      fires.addSpray(place, shown, age, 7.31f * number);
    }
  }

  private float getGround(Piece piece, float before) {
    return surface.getHeight(piece.getX(0) + before * piece.getWayX(), piece.getZ(0) + before * piece.getWayZ());
  }

  private void tearAway(LandScene scene, Piece piece) {
    final float x = piece.getX(0) + 0.5f * piece.getWayX();
    final float z = piece.getZ(0) + 0.5f * piece.getWayZ();
    if (surface.getHeight(x, z) > 0.03f && isWithin(scene.area(), x, z)) {
      final Vector2f speed = new Vector2f(piece.getWayX(), piece.getWayZ()).multLocal(Math.abs(piece.getSpeed()));
      flotsam.tearAway(scene, x, z, speed, isSettled(scene, (int) x, (int) z));
    }
  }

  private static boolean isSettled(LandScene scene, int cellX, int cellZ) {
    for (int z = Math.max(0, cellZ - 1); z <= Math.min(Position.MAP_CELLS - 1, cellZ + 1); z++) {
      for (int x = Math.max(0, cellX - 1); x <= Math.min(Position.MAP_CELLS - 1, cellX + 1); x++) {
        if (scene.settlements()[z * Position.MAP_CELLS + x] > 0) {
          return true;
        }
      }
    }
    return false;
  }

  private static float getRandom(int number, int which) {
    return Scatter.get(number % DIFFERENT_DROPS, which);
  }

  private static final class Piece {

    private static final int STEPS_PER_CELL = 4;

    private final int wayX;
    private final int wayZ;

    /**
     * The cells it runs along: their number across its way.
     */
    private final int lane;

    /**
     * Its place on the map's axis that it runs along.
     */
    private float along;

    private float speed;
    private float moved;
    private float strength;

    /**
     * How strong the wave is in its middle.
     */
    private float shown;

    /**
     * The last cell that takeNewCell told of.
     */
    private int cell;

    /**
     * Whether the game still tells of it, and for how long it has not.
     */
    private boolean told = true;

    private float ended;

    Piece(int wayX, int wayZ, int lane, float along) {
      this.wayX = wayX;
      this.wayZ = wayZ;
      this.lane = lane;
      this.along = along;
      cell = (int) Math.floor(along);
    }

    /**
     * (The game uses the record of a piece that has ended for the next one.)
     */
    private boolean isSame(int otherWayX, int otherWayZ, int otherLane, float otherAlong) {
      return wayX == otherWayX && wayZ == otherWayZ && lane == otherLane && Math.abs(along - otherAlong) < 1;
    }

    void follow(float newAlong) {
      moved = newAlong - along;
      along = newAlong;
      told = true;
    }

    boolean takeNewCell() {
      final int now = (int) Math.floor(along);
      final boolean other = now != cell;
      cell = now;
      return other;
    }

    /**
     * Moves it on by itself when the game has ended it; false when nothing of it is left.
     */
    private boolean isLeft(float seconds) {
      if (told) {
        ended = 0;
        strength = Math.min(1, strength + seconds / GROW_SECONDS);
        if (seconds > 0) {
          speed += (moved / seconds - speed) * Math.min(1, 5 * seconds);
        }
      } else {
        ended += seconds;
        along += speed * seconds;
      }
      told = false;
      moved = 0;
      return ended < BREAK_SECONDS;
    }

    private float getShownStrength() {
      return Blend.smoothStep(0, 1, strength) * (1 - Blend.smoothStep(0, 1, ended / BREAK_SECONDS));
    }

    /**
     * Where its crest is, so many cells to the side of its middle.
     */
    private float getX(float side) {
      return wayX == 0 ? lane + 0.5f + side : along;
    }

    private float getZ(float side) {
      return wayX == 0 ? along : lane + 0.5f + side;
    }

    /**
     * Finds pieces by their row and lane; the numbers of rows near each other follow each other.
     */
    private long getRowKey(int side) {
      final int way = 2 * wayX + wayZ + 2;
      return ((long) way * 100 + lane + side + 10) * 1000 + Math.round(along * STEPS_PER_CELL) + 100;
    }

    private int getWayX() {
      return wayX;
    }

    private int getWayZ() {
      return wayZ;
    }

    private int getLane() {
      return lane;
    }

    private float getAlong() {
      return along;
    }

    private float getSpeed() {
      return speed;
    }

    private void setStrength(float strength) {
      this.strength = strength;
    }

    private float getShown() {
      return shown;
    }

    private void setShown(float shown) {
      this.shown = shown;
    }

    private float getEnded() {
      return ended;
    }
  }
}
