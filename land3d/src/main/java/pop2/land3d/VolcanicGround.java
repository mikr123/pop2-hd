package pop2.land3d;

import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector4f;
import com.jme3.shader.VarType;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import pop2.gfx.LandScene;
import pop2.logic.ObjectKind;
import pop2.logic.Position;
import pop2.logic.Tile;

/**
 * Where the land is volcanic rock, lava or burnt soil. The game knows this for whole cells; here it becomes a map of
 * fine points with ragged edges and winding streams, for the shape of the land (getHeight) and for its shader
 * (Volcanic.glsllib).
 */
final class VolcanicGround {

  /**
   * (Also in Volcanic.glsllib.)
   */
  private static final int POINTS_PER_CELL = 8;

  private static final int SIDE = Position.MAP_CELLS * POINTS_PER_CELL + 1;
  private static final int CELLS = Position.MAP_CELLS;
  private static final int BYTES_PER_POINT = 4;

  /**
   * The level cells this near to the middle of a crater (cells) are its floor.
   */
  private static final float CRATER_RADIUS = 2.6f;

  /**
   * A slope is rock, too, with so many of its 8 neighbours.
   */
  private static final int ROCKS_AROUND_SLOPE = 5;

  /**
   * On land no higher than this the shapes of the rock grow with its height, so they never reach below the sea.
   */
  private static final float FULL_SHAPES_HEIGHT = 0.8f;

  /**
   * How high the flat top of basalt in the sea is shown, and how far from its middle line (cells) it slopes down into
   * the water.
   */
  static final float REEF_HEIGHT = 0.29f;

  private static final float REEF_FOOT = -0.2f;
  private static final float REEF_HALF_WIDTH = 0.33f;
  private static final float REEF_REACH = 0.62f;

  private static final float CHANGES_PER_SECOND = 7;
  private static final float CHANGE_SECONDS = 0.6f;
  private static final float HEATING_PER_SECOND = 1.6f;
  private static final float COOLING_PER_SECOND = 0.35f;

  /**
   * From the middle of a stream to its bank, and as far as its light reaches (cells).
   */
  private static final float STREAM_WIDTH = 0.38f;

  private static final float GLOW_REACH = 1.5f;

  private static final float VENT_RADIUS = 0.75f;

  /**
   * (Also in Land.frag.)
   */
  private static final int MOST_VOLCANOES = 4;

  /**
   * One value for each point.
   */
  private static final class Layer {

    private final float[] shown = new float[SIDE * SIDE];
    private final float[] wanted = new float[SIDE * SIDE];

    private float[] getShown() {
      return shown;
    }

    private float[] getWanted() {
      return wanted;
    }
  }

  /**
   * How streams wind: from which spot beside it a point takes its lava, and how wide a stream is there.
   */
  private final float[] windX = new float[SIDE * SIDE];

  private final float[] windZ = new float[SIDE * SIDE];
  private final float[] widths = new float[SIDE * SIDE];

  private final GroundMap grounds = new GroundMap();
  private final CraterSearch craterSearch = new CraterSearch(grounds);

  /**
   * Whether all corners of a cell have the same height, and what follows from that for a corner point: 0 beside level
   * ground, else 1.
   */
  private final boolean[] levelled = new boolean[CELLS * CELLS];

  private final float[] sloping = new float[LandScene.MAP_POINTS * LandScene.MAP_POINTS];
  private final float[] cellHeats = new float[CELLS * CELLS];
  private final Reefs reefs = new Reefs();
  private final boolean[] flowing = new boolean[CELLS * CELLS];

  private final Layer rise = new Layer();
  private final Layer lake = new Layer();
  private final Layer reef = new Layer();

  /**
   * Where the ground below that has the colour of rock: the coast it touches keeps its own.
   */
  private final Layer reefRock = new Layer();

  /**
   * The water that breaks on basalt.
   */
  private final Layer surf = new Layer();

  private final Layer rock = new Layer();

  /**
   * How far a place is from level ground (getSloping).
   */
  private final Layer steep = new Layer();

  private final Layer burnt = new Layer();
  private final List<Layer> layers = List.of(rise, lake, reef, reefRock, surf, rock, steep, burnt);
  private final float[] heats = new float[SIDE * SIDE];
  private final float[] glows = new float[SIDE * SIDE];

  /**
   * So far from its crater come the bombs of a volcano (cells).
   */
  private static final float FARTHEST_BOMB = 13;

  /**
   * So long its last bombs are in the air.
   */
  private static final float BOMB_SECONDS = 5;

  private float sinceEruption = BOMB_SECONDS;

  private List<Crater> craters = List.of();

  private LandScene.Area lastArea;

  /**
   * The cells whose ground still changes, or null, and for how long.
   */
  private CornerArea changing;

  private float changeLeft;

  private final ByteBuffer pixels = BufferUtils.createByteBuffer(BYTES_PER_POINT * SIDE * SIDE);
  private final Image image = new Image(Image.Format.RGBA8, SIDE, SIDE, pixels, ColorSpace.Linear);
  private final Texture2D texture = new Texture2D(image);

  VolcanicGround() {
    getRows(new CornerArea(0, 0, CELLS, CELLS))
        .parallel()
        .forEach(
            row -> {
              final float z = (float) row / POINTS_PER_CELL;
              for (int column = 0; column < SIDE; column++) {
                final float x = (float) column / POINTS_PER_CELL;
                final int point = row * SIDE + column;
                windX[point] = x + 0.75f * (Crags.getNoise(0.9f * x + 5, 0.9f * z) - 0.5f);
                windZ[point] = z + 0.75f * (Crags.getNoise(0.9f * x, 0.9f * z + 70) - 0.5f);
                widths[point] = STREAM_WIDTH * (0.55f + 0.9f * Crags.getNoise(2.3f * x, 2.3f * z + 13));
              }
            });
    texture.setMagFilter(Texture.MagFilter.Bilinear);
    texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
    texture.setWrap(Texture.WrapMode.EdgeClamp);
  }

  /**
   * Whether the shaders draw this tile by the map, not with the original's picture.
   */
  static boolean isDrawn(int tile) {
    return tile == Tile.SCORCHED || tile == Tile.LAVA_CRATER || Tile.LAVA_ROCK <= tile && tile <= Tile.CRATER_EDGE_LAST;
  }

  /**
   * Red rock (level rock only half), green how hot the lava is, blue its light around it, alpha burnt soil on land and
   * surf around basalt on the water.
   */
  Texture2D getTexture() {
    return texture;
  }

  /**
   * Whether a bomb that comes down there now can be from a volcano.
   */
  boolean isInEruption(float x, float z) {
    return sinceEruption < BOMB_SECONDS
        && craters.stream().anyMatch(crater -> crater.middle().distance(new Vector2f(x, z)) < FARTHEST_BOMB);
  }

  Reefs getReefs() {
    return reefs;
  }

  List<Crater> getCraters() {
    return craters;
  }

  /**
   * Follows the scene; returns the cells where the land has another shape now, or null.
   */
  CornerArea update(LandScene scene, boolean anotherMap, float seconds) {
    if (anotherMap) {
      craters = List.of();
    }
    sinceEruption = craters.stream().anyMatch(Crater::open) ? 0 : sinceEruption + seconds;
    final boolean first = lastArea == null;
    reefs.advance(seconds);
    final CornerArea otherGround = findOtherGround(scene, anotherMap);
    if (otherGround != null) {
      // (the map as a whole is another one: nothing grows then)
      final boolean atOnce = first || (otherGround.right() - otherGround.left()) > 2 * Crags.MOUNTAIN_RADIUS;
      setWanted(otherGround);
      changing = changing == null ? otherGround : union(changing, otherGround);
      changeLeft = atOnce ? 0 : CHANGE_SECONDS;
      if (atOnce) {
        reefs.forgetBirths();
      }
    }
    final CornerArea otherHeat = updateHeat(scene, seconds);
    final CornerArea reshaped = changing;
    if (changing != null) {
      changeLeft -= seconds;
      approachWanted(changing, changeLeft <= 0 ? 1 : 1 - (float) Math.exp(-CHANGES_PER_SECOND * seconds));
      if (changeLeft <= 0) {
        changing = null;
      }
    }
    if (otherHeat != null) {
      paintHeat(otherHeat);
    }
    if (reshaped != null || otherHeat != null || first) {
      writePixels(first ? new CornerArea(0, 0, CELLS, CELLS) : union(reshaped, otherHeat));
      image.setUpdateNeeded();
    }
    lastArea = scene.area();
    return reshaped;
  }

  private static CornerArea union(CornerArea first, CornerArea second) {
    if (first == null || second == null) {
      return first == null ? second : first;
    }
    return first.including(second.left(), second.top()).including(second.right(), second.bottom());
  }

  // -- rock and burnt soil -------------------------------------------------------------------------------------------

  static boolean isReef(LandScene scene, int cell) {
    return scene.tiles()[cell] == Tile.LAVA_ROCK && scene.levels()[cell] == 0;
  }

  private static Ground getGround(LandScene scene, int cell) {
    final int tile = scene.tiles()[cell];
    if (tile == Tile.LAVA_CRATER) {
      return Ground.LAVA;
    }
    if (isReef(scene, cell)) {
      return Ground.REEF;
    }
    if (tile == Tile.SCORCHED) {
      return Ground.BURNT;
    }
    // (where a deity takes a mountain down, slopes of grass appear in the middle of its rock; their tiles come before
    // flat grass)
    final boolean slope = tile > Tile.WATER && tile < Tile.GRASS;
    return isDrawn(tile) || slope && countRocksAround(scene, cell) >= ROCKS_AROUND_SLOPE
        ? Ground.ROCK
        : Ground.ORDINARY;
  }

  private static int countRocksAround(LandScene scene, int cell) {
    int rocks = 0;
    for (int y = cell / CELLS - 1; y <= cell / CELLS + 1; y++) {
      for (int x = cell % CELLS - 1; x <= cell % CELLS + 1; x++) {
        final int tile = MapCells.isInMap(x, y) ? scene.tiles()[y * CELLS + x] : 0;
        rocks += tile != Tile.SCORCHED && isDrawn(tile) ? 1 : 0;
      }
    }
    return rocks;
  }

  /**
   * Takes over the ground of the cells; returns those that a change reaches, or null.
   */
  private CornerArea findOtherGround(LandScene scene, boolean anotherMap) {
    CornerArea found = null;
    boolean otherCrater = anotherMap;
    boolean otherRock = false;
    for (int cell = 0; cell < grounds.getSize(); cell++) {
      final Ground ground = getGround(scene, cell);
      final boolean isLevel = isLevel(scene.heights(), cell);
      final boolean otherSlope = isLevel != levelled[cell] && countRocksAround(scene, cell) > 0;
      levelled[cell] = isLevel;
      final boolean otherReef = reefs.set(scene, cell, ground == Ground.REEF);
      if (ground == Ground.REEF && grounds.get(cell) != Ground.REEF && lastArea != null) {
        cellHeats[cell] = 1; // (it comes hot from the depth)
      }
      if (ground != grounds.get(cell) || otherSlope || otherReef) {
        final int x = cell % CELLS;
        final int y = cell / CELLS;
        found = found == null ? new CornerArea(x, y, x + 1, y + 1) : found.including(x, y).including(x + 1, y + 1);
        otherCrater |= ground == Ground.LAVA || grounds.get(cell) == Ground.LAVA;
        otherRock |= ground == Ground.ROCK && grounds.get(cell) != Ground.ROCK;
        grounds.set(cell, ground);
      }
    }
    final List<Crater> known = otherCrater ? craterSearch.findCraters(craters) : craters;
    final List<Vector2f> unseen =
        otherCrater || otherRock ? craterSearch.findUnseenMountains(known, scene.heights()) : List.of();
    final List<Crater> cratersNow =
        Stream.concat(unseen.stream().map(Crater::onMountain), known.stream())
            .map(crater -> crater.filled(scene.heights()))
            .toList();
    if (!cratersNow.equals(craters)) {
      craters = cratersNow;
      for (final Crater crater : craters) {
        final CornerArea top =
            new CornerArea(
                    (int) crater.middle().x,
                    (int) crater.middle().y,
                    (int) crater.middle().x + 1,
                    (int) crater.middle().y + 1)
                .grownBy((int) Crags.PEAK_RADIUS + 2);
        found = found == null ? top : found.including(top.left(), top.top()).including(top.right(), top.bottom());
      }
    }
    if (found != null) {
      findSlopes();
    }
    return found == null
        ? null
        : clampToMap(found.grownBy(otherCrater || !unseen.isEmpty() ? Crags.MOUNTAIN_RADIUS : 2));
  }

  private static boolean isLevel(int[] heights, int cell) {
    final int corner = cell / CELLS * LandScene.MAP_POINTS + cell % CELLS;
    final int height = heights[corner];
    return heights[corner + 1] == height
        && heights[corner + LandScene.MAP_POINTS] == height
        && heights[corner + LandScene.MAP_POINTS + 1] == height;
  }

  private void findSlopes() {
    Arrays.fill(sloping, 1);
    for (int cell = 0; cell < levelled.length; cell++) {
      if (levelled[cell] && !isInCrater(cell)) {
        final int corner = cell / CELLS * LandScene.MAP_POINTS + cell % CELLS;
        sloping[corner] = 0;
        sloping[corner + 1] = 0;
        sloping[corner + LandScene.MAP_POINTS] = 0;
        sloping[corner + LandScene.MAP_POINTS + 1] = 0;
      }
    }
  }

  private boolean isInCrater(int cell) {
    final Vector2f middle = new Vector2f(cell % CELLS + 0.5f, cell / CELLS + 0.5f);
    return craters.stream().anyMatch(crater -> crater.open() && crater.middle().distance(middle) < CRATER_RADIUS);
  }

  /**
   * How much of the rock's shapes a place may have. Level ground gets none, and neither do its edges: a deity who takes
   * a mountain down has to see which land is level and how high it is.
   */
  private float getSloping(float x, float z) {
    final int column = Math.min((int) x, CELLS - 1);
    final int row = Math.min((int) z, CELLS - 1);
    final int corner = row * LandScene.MAP_POINTS + column;
    final float partX = x - column;
    final float partZ = z - row;
    return (1 - partZ) * ((1 - partX) * sloping[corner] + partX * sloping[corner + 1])
        + partZ
            * ((1 - partX) * sloping[corner + LandScene.MAP_POINTS]
                + partX * sloping[corner + LandScene.MAP_POINTS + 1]);
  }

  private static CornerArea clampToMap(CornerArea area) {
    return area.within(new CornerArea(0, 0, CELLS, CELLS));
  }

  private Crater findNearestCrater(float x, float z) {
    Crater nearest = null;
    float best = Crags.MOUNTAIN_RADIUS;
    for (final Crater crater : craters) {
      final float away = crater.getDistance(x, z);
      if (away < best) {
        best = away;
        nearest = crater;
      }
    }
    return nearest;
  }

  private static IntStream getRows(CornerArea area) {
    return IntStream.rangeClosed(area.top() * POINTS_PER_CELL, area.bottom() * POINTS_PER_CELL);
  }

  private void setWanted(CornerArea area) {
    getRows(area)
        .parallel()
        .forEach(
            row -> {
              for (int column = area.left() * POINTS_PER_CELL; column <= area.right() * POINTS_PER_CELL; column++) {
                setWanted(row * SIDE + column, (float) column / POINTS_PER_CELL, (float) row / POINTS_PER_CELL);
              }
            });
  }

  private void setWanted(int point, float x, float z) {
    // (from a spot a little beside it: ragged edges)
    final float besideX = x + 0.9f * (Crags.getNoise(1.7f * x, 1.7f * z) - 0.5f);
    final float besideZ = z + 0.9f * (Crags.getNoise(1.7f * x + 40, 1.7f * z) - 0.5f);
    final float rocky = Blend.smoothStep(0.25f, 0.65f, getShare(besideX, besideZ, Ground.ROCK));
    rock.getWanted()[point] = rocky;
    burnt.getWanted()[point] = Blend.smoothStep(0.15f, 0.75f, getShare(besideX, besideZ, Ground.BURNT));
    final float fromReef = reefs.getDistance(x, z) + 0.08f * (Crags.getNoise(3.1f * x, 3.1f * z) - 0.5f);
    reef.getWanted()[point] = 1 - Blend.smoothStep(REEF_HALF_WIDTH, REEF_REACH, fromReef);
    surf.getWanted()[point] = 1 - Blend.smoothStep(0.50f, 1.40f, reefs.getDistance(x, z));
    if (surf.getWanted()[point] > 0) {
      surf.getWanted()[point] *= Math.max(0, 1 - 2 * reefs.getCoastShare(x, z));
    }
    reefRock.getWanted()[point] =
        reef.getWanted()[point] * Blend.smoothStep(0.10f, 0.40f, getShare(besideX, besideZ, Ground.REEF));
    lake.getWanted()[point] = 0;
    final float slopes = getSloping(x, z);
    steep.getWanted()[point] = slopes;
    if (rocky == 0) {
      rise.getWanted()[point] = 0;
      return;
    }
    final Crater crater = findNearestCrater(x, z);
    if (crater == null) {
      rise.getWanted()[point] = rocky * slopes * Crags.getRise(x, z);
      return;
    }
    final float fromX = x - crater.middle().x;
    final float fromZ = z - crater.middle().y;
    final float rim = crater.open() ? Crags.getRim(fromX, fromZ) : 0;
    lake.getWanted()[point] = crater.open() ? rocky * Crags.getLake(fromX, fromZ, x, z) : 0;
    rise.getWanted()[point] =
        rocky
            * (slopes * (Crags.getRiseAround(fromX, fromZ, x, z) + crater.peak() * Crags.getPeak(fromX, fromZ)) + rim);
  }

  /**
   * How much of the ground around a place is of a kind; every rock counts as rock.
   */
  private float getShare(float x, float z, Ground kind) {
    final int column = (int) Math.floor(x - 0.5f);
    final int row = (int) Math.floor(z - 0.5f);
    final float partX = x - 0.5f - column;
    final float partZ = z - 0.5f - row;
    return (1 - partZ) * ((1 - partX) * grounds.count(column, row, kind) + partX * grounds.count(column + 1, row, kind))
        + partZ
            * ((1 - partX) * grounds.count(column, row + 1, kind) + partX * grounds.count(column + 1, row + 1, kind));
  }

  private void approachWanted(CornerArea area, float share) {
    getRows(area)
        .parallel()
        .forEach(
            row -> {
              for (final Layer layer : layers) {
                for (int column = area.left() * POINTS_PER_CELL; column <= area.right() * POINTS_PER_CELL; column++) {
                  final int point = row * SIDE + column;
                  layer.getShown()[point] += share * (layer.getWanted()[point] - layer.getShown()[point]);
                }
              }
            });
  }

  /**
   * The height of the land at a place of the map where it would be `height` without rock.
   */
  float getHeight(float x, float z, float height) {
    float raised = height + lookUp(rise.getShown(), x, z) * FastMath.clamp(height / FULL_SHAPES_HEIGHT, 0, 1);
    final float inLake = lookUp(lake.getShown(), x, z);
    final Crater crater = inLake > 0 ? findNearestCrater(x, z) : null;
    if (crater != null) {
      raised += inLake * (crater.lakeHeight() - raised);
    }
    final float inSea = lookUp(reef.getShown(), x, z);
    return inSea == 0 ? raised : Math.max(raised, REEF_FOOT + inSea * (REEF_HEIGHT - REEF_FOOT));
  }

  /**
   * How much of a place is rock, 0 to 1.
   */
  float getRock(float x, float z) {
    return lookUp(rock.getShown(), x, z);
  }

  private static float lookUp(float[] values, float x, float z) {
    final float pointX = x * POINTS_PER_CELL;
    final float pointZ = z * POINTS_PER_CELL;
    final int column = Math.min((int) pointX, SIDE - 2);
    final int row = Math.min((int) pointZ, SIDE - 2);
    final int index = row * SIDE + column;
    final float partX = pointX - column;
    final float back = values[index] + (values[index + 1] - values[index]) * partX;
    final float front = values[index + SIDE] + (values[index + SIDE + 1] - values[index + SIDE]) * partX;
    return back + (front - back) * (pointZ - row);
  }

  // -- lava ----------------------------------------------------------------------------------------------------------

  /**
   * Lets the cells with lava grow hot and the others cool down; returns the cells it can be seen on, or null.
   */
  private CornerArea updateHeat(LandScene scene, float seconds) {
    Arrays.fill(flowing, false);
    for (final LandScene.Foot foot : scene.bodies()) {
      if (foot.body().kind() == ObjectKind.LAVA) {
        flowing[MapCells.clamp((int) foot.y()) * CELLS + MapCells.clamp((int) foot.x())] = true;
      }
    }
    CornerArea changed = null;
    boolean craterChanged = false;
    final LandScene.Area area = scene.area();
    // (the game only tells of the lava in the cells shown)
    for (int y = Math.max(0, area.top()); y < Math.min(CELLS, area.bottom()); y++) {
      for (int x = Math.max(0, area.left()); x < Math.min(CELLS, area.right()); x++) {
        final int cell = y * CELLS + x;
        final float wanted = flowing[cell] || grounds.get(cell) == Ground.LAVA ? 1 : 0;
        if (cellHeats[cell] != wanted) {
          final boolean seenBefore =
              lastArea != null
                  && x >= lastArea.left()
                  && y >= lastArea.top()
                  && x < lastArea.right()
                  && y < lastArea.bottom();
          final float heated = Math.min(1, cellHeats[cell] + HEATING_PER_SECOND * seconds);
          final float cooled = Math.max(0, cellHeats[cell] - COOLING_PER_SECOND * seconds);
          cellHeats[cell] = !seenBefore ? wanted : wanted == 1 ? heated : cooled;
          craterChanged |= findNearestCrater(x + 0.5f, y + 0.5f) != null;
          changed =
              changed == null ? new CornerArea(x, y, x + 1, y + 1) : changed.including(x, y).including(x + 1, y + 1);
        }
      }
    }
    return changed == null ? null : clampToMap(changed.grownBy(craterChanged ? Crags.VEIN_RADIUS + 1 : 3));
  }

  private void paintHeat(CornerArea area) {
    getRows(area).parallel().forEach(row -> paintHeat(row, area));
  }

  private void paintHeat(int row, CornerArea area) {
    final int start = row * SIDE;
    Arrays.fill(heats, start + area.left() * POINTS_PER_CELL, start + area.right() * POINTS_PER_CELL + 1, 0);
    Arrays.fill(glows, start + area.left() * POINTS_PER_CELL, start + area.right() * POINTS_PER_CELL + 1, 0);
    final CornerArea reached = clampToMap(area.grownBy(2));
    final int rowCell = row / POINTS_PER_CELL;
    for (int y = Math.max(reached.top(), rowCell - 3); y < Math.min(reached.bottom(), rowCell + 3); y++) {
      for (int x = reached.left(); x < reached.right(); x++) {
        if (cellHeats[y * CELLS + x] > 0) {
          paintStreams(x, y, row, area);
        }
      }
    }
    for (final Crater crater : craters) {
      if (crater.open()) {
        paintCrater(crater, row, area);
      }
    }
  }

  private void paintStreams(int x, int y, int row, CornerArea area) {
    final boolean besideHot = getCellHeat(x + 1, y) > 0;
    final boolean belowHot = getCellHeat(x, y + 1) > 0;
    paintStream(x, y, x, y, row, area);
    // (to each neighbour once)
    paintStream(x, y, x + 1, y, row, area);
    paintStream(x, y, x, y + 1, row, area);
    // (streams side by side join, but for some islands between them)
    if (!besideHot && !belowHot || besideHot && belowHot && Crags.getNoise(1.7f * x, 2.3f * y) > 0.35f) {
      paintStream(x, y, x + 1, y + 1, row, area);
    }
    if (getCellHeat(x - 1, y) == 0 && !belowHot) {
      paintStream(x, y, x - 1, y + 1, row, area);
    }
  }

  /**
   * The heat of its hottest cell. (A stream that only passes does not count, or it would relight a cold crater.)
   */
  private float getCraterHeat(Vector2f middle) {
    float heat = 0;
    for (int y = (int) middle.y - 1; y <= (int) middle.y + 1; y++) {
      for (int x = (int) middle.x - 1; x <= (int) middle.x + 1; x++) {
        if (MapCells.isInMap(x, y) && (!flowing[y * CELLS + x] || grounds.get(y * CELLS + x) == Ground.LAVA)) {
          heat = Math.max(heat, getCellHeat(x, y));
        }
      }
    }
    return heat;
  }

  private float getCellHeat(int x, int y) {
    return MapCells.isInMap(x, y) ? cellHeats[y * CELLS + x] : 0;
  }

  /**
   * What a row of points gets of the lava from the middle of a cell to that of another one, if there is lava, too.
   */
  private void paintStream(int fromX, int fromY, int toX, int toY, int row, CornerArea area) {
    final float fromHeat = getCellHeat(fromX, fromY);
    final float toHeat = getCellHeat(toX, toY);
    if (toHeat == 0 || row < (fromY - 1) * POINTS_PER_CELL || row > (toY + 2) * POINTS_PER_CELL) {
      return;
    }
    final int left = Math.max(area.left(), Math.min(fromX, toX) - 1);
    final int right = Math.min(area.right(), Math.max(fromX, toX) + 2);
    final float wayX = toX - fromX;
    final float wayZ = toY - fromY;
    final float square = Math.max(1, wayX * wayX + wayZ * wayZ);
    for (int column = left * POINTS_PER_CELL; column <= right * POINTS_PER_CELL; column++) {
      final int point = row * SIDE + column;
      final float besideX = windX[point] - fromX - 0.5f;
      final float besideZ = windZ[point] - fromY - 0.5f;
      final float part = FastMath.clamp((besideX * wayX + besideZ * wayZ) / square, 0, 1);
      final float away = FastMath.sqrt(FastMath.sqr(besideX - part * wayX) + FastMath.sqr(besideZ - part * wayZ));
      final float heat = fromHeat + (toHeat - fromHeat) * part;
      heats[point] = Math.max(heats[point], heat * (1 - away / widths[point]));
      final float light = Math.max(0, 1 - away / GLOW_REACH);
      glows[point] = Math.max(glows[point], heat * light * light);
    }
  }

  /**
   * The lake, the veins in the rock around it and the glow of the vents.
   */
  private void paintCrater(Crater crater, int row, CornerArea area) {
    final Vector2f middle = crater.middle();
    final float z = (float) row / POINTS_PER_CELL;
    final float reach = Crags.VEIN_RADIUS;
    if (Math.abs(z - middle.y) > reach) {
      return;
    }
    final float full = getCraterHeat(middle);
    final List<Vector2f> vents = crater.getVents();
    final int left = Math.max(area.left(), (int) (middle.x - reach));
    final int right = Math.min(area.right(), (int) (middle.x + reach) + 1);
    for (int column = left * POINTS_PER_CELL; column <= right * POINTS_PER_CELL; column++) {
      final float x = (float) column / POINTS_PER_CELL;
      final int point = row * SIDE + column;
      final float fromX = x - middle.x;
      final float fromZ = z - middle.y;
      final float vein = Crags.getVein(fromX, fromZ, x, z);
      float glow = Math.max(0.60f * vein, 1 - FastMath.sqrt(fromX * fromX + fromZ * fromZ) / 3.2f);
      for (final Vector2f vent : vents) {
        final float away = FastMath.sqrt(FastMath.sqr(vent.x - x) + FastMath.sqr(vent.y - z));
        glow = Math.max(glow, 1 - away / VENT_RADIUS);
      }
      heats[point] = Math.max(heats[point], full * Crags.getLakeHeat(fromX, fromZ, x, z));
      glows[point] = Math.max(glows[point], full * rock.getShown()[point] * glow);
    }
  }

  /**
   * Tells the shader of the land from where the ridges run down.
   */
  void show(Material landMaterial) {
    final Vector4f[] middles = Stream.generate(Vector4f::new).limit(MOST_VOLCANOES).toArray(Vector4f[]::new);
    final int count = Math.min(MOST_VOLCANOES, craters.size());
    for (int index = 0; index < count; index++) {
      final Vector2f middle = craters.get(craters.size() - 1 - index).middle();
      middles[index].set(middle.x, middle.y, 0, 0);
    }
    landMaterial.setInt("VolcanoCount", count);
    landMaterial.setParam("Volcanoes", VarType.Vector4Array, middles);
  }

  private void writePixels(CornerArea area) {
    getRows(area)
        .parallel()
        .forEach(
            row -> {
              for (int column = area.left() * POINTS_PER_CELL; column <= area.right() * POINTS_PER_CELL; column++) {
                final int point = row * SIDE + column;
                final int start = BYTES_PER_POINT * point;
                pixels.put(
                    start,
                    Blend.toByte(
                        Math.max(
                            rock.getShown()[point] * (0.5f + 0.5f * steep.getShown()[point]),
                            reefRock.getShown()[point])));
                pixels.put(start + 1, Blend.toByte(heats[point]));
                pixels.put(start + 2, Blend.toByte(glows[point]));
                pixels.put(start + 3, Blend.toByte(Math.max(burnt.getShown()[point], surf.getShown()[point])));
              }
            });
  }
}
