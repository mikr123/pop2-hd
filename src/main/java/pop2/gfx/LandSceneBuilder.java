package pop2.gfx;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntBinaryOperator;
import java.util.function.Predicate;
import pop2.gfx.LandScene.Foot;
import pop2.logic.Cell;
import pop2.logic.Effect;
import pop2.logic.Figure;
import pop2.logic.GameObject;
import pop2.logic.GameState;
import pop2.logic.LandMap;
import pop2.logic.ObjectState;
import pop2.logic.Position;
import pop2.logic.WindFront;
import pop2.logic.World;

/**
 * Collects a LandScene while the cells of a close-up are gone through.
 */
public final class LandSceneBuilder {

  /**
   * Steps to find the ground under a figure on its way; each at least halves the error, as a level is the most the land
   * rises over the diagonal of a cell.
   */
  private static final int GROUND_STEPS = 4;

  private final GameData gameData;
  private final GameState gameState;
  private final CloseUp view;
  private final int[] heights = new int[LandScene.MAP_POINTS * LandScene.MAP_POINTS];
  private final List<LandScene.Standing> pictures = new ArrayList<>();
  private final List<Foot> bodies = new ArrayList<>();
  private final Predicate<LandScene.Body> modelled;

  /**
   * modelled: what the engine shows by itself.
   */
  public LandSceneBuilder(
      GameData gameData, GameState gameState, World world, CloseUp view, Predicate<LandScene.Body> modelled) {
    this.gameData = gameData;
    this.gameState = gameState;
    this.view = view;
    this.modelled = modelled;
    for (int y = 0; y < LandScene.MAP_POINTS; y++) {
      for (int x = 0; x < LandScene.MAP_POINTS; x++) {
        heights[y * LandScene.MAP_POINTS + x] = world.getPointHeight(x, y);
      }
    }
  }

  /**
   * The pictures of one cell and where each of them stands. objectView: the close-up they were placed with, which may
   * lie a little higher than that of the land.
   */
  public void addPictures(List<ViewRender.Draw> draws, List<Foot> feet, CloseUp objectView) {
    final int raised = view.anchorY() - objectView.anchorY();
    Foot given = null;
    Foot onGround = null;
    boolean isModelled = false;
    for (int index = 0; index < draws.size(); index++) {
      final ViewRender.Draw draw = draws.get(index);
      final Picture picture = gameData.getSprites().get(draw.sprite());
      final int rows = draw.visibleRows() < 0 ? picture.getHeight() : Math.min(draw.visibleRows(), picture.getHeight());
      if (rows > 0 && picture.getWidth() > 0) {
        if (feet.get(index) != given) { // (all parts of an object share theirs)
          given = feet.get(index);
          onGround = findGround(given, raised);
          isModelled = modelled.test(given.body());
          if (isModelled) {
            bodies.add(onGround);
          }
        }
        if (!isModelled) {
          pictures.add(new LandScene.Standing(picture, draw.x(), draw.y(), rows, onGround));
        }
      }
    }
  }

  /**
   * Something without a picture of its own, if the engine has a model of it.
   */
  public void addBody(Foot foot, CloseUp objectView) {
    if (modelled.test(foot.body())) {
      bodies.add(findGround(foot, view.anchorY() - objectView.anchorY()));
    }
  }

  /**
   * Smooth movement shifts a figure on the picture only: the place of the map in its column whose ground appears in its
   * row.
   */
  private Foot findGround(Foot given, int raised) {
    final double difference = given.x() - given.y();
    double sum = given.x() + given.y();
    for (int step = 0; step < GROUND_STEPS; step++) {
      final double level = getLevel((sum + difference) / 2, (sum - difference) / 2);
      final double shown = LandScene.getRow(view, (sum + difference) / 2, (sum - difference) / 2, level);
      sum += (given.groundY() + raised - shown) / 16;
    }
    return new Foot((sum + difference) / 2, (sum - difference) / 2, given.groundY() + raised, given.body());
  }

  private double getLevel(double x, double y) {
    return getLevel((pointX, pointY) -> heights[pointY * LandScene.MAP_POINTS + pointX], x, y);
  }

  /**
   * The level of a place on the map between its corner points.
   */
  public static double getLevel(IntBinaryOperator pointHeights, double x, double y) {
    final double mapX = Math.max(0, Math.min(Position.MAP_CELLS, x));
    final double mapY = Math.max(0, Math.min(Position.MAP_CELLS, y));
    final int cellX = Math.min((int) mapX, Position.MAP_CELLS - 1);
    final int cellY = Math.min((int) mapY, Position.MAP_CELLS - 1);
    final double partX = mapX - cellX;
    final double partY = mapY - cellY;
    final double back =
        pointHeights.applyAsInt(cellX, cellY) * (1 - partX) + pointHeights.applyAsInt(cellX + 1, cellY) * partX;
    final double front =
        pointHeights.applyAsInt(cellX, cellY + 1) * (1 - partX) + pointHeights.applyAsInt(cellX + 1, cellY + 1) * partX;
    return back * (1 - partY) + front * partY;
  }

  /**
   * What stands on the cell for good, as LandScene.settlements tells it.
   */
  private static int findSettlement(Cell cell) {
    int found = cell.getSettlementPart() == 0 ? 0 : LandScene.TAKEN;
    GameObject object = cell.getFirstObject();
    for (int seen = 0; object.isExisting() && seen < CellObjects.LONGEST_CHAIN; seen++) {
      switch (object.getKind()) {
        case SETTLEMENT -> {
          final ObjectState state = object instanceof Figure figure ? figure.getState() : ObjectState.NONE;
          return state == ObjectState.RUIN || state == ObjectState.NEUTRAL_RUIN
              ? LandScene.TAKEN
              : object.getSubtype() + 1;
        }
        case TREE, ROCK, BURNING_TREE, WALL_PIECE, WALL_RUBBLE -> found = LandScene.TAKEN;
        default -> {
          // (whoever walks by takes no room)
        }
      }
      object = object.getNextInCell();
    }
    return found;
  }

  private Map<Integer, WindFront> findWinds() {
    final Map<Integer, WindFront> winds = new HashMap<>();
    int number = 0;
    for (final Effect effect : gameState.getEffects()) {
      final WindFront front = effect.getWindFront();
      if (front != null) {
        winds.put(number, front);
      }
      number++;
    }
    return winds;
  }

  /**
   * The scene for a picture of the given size.
   */
  public LandScene build(LandScene.Area area, int width, int height, LandLook look, int mapNumber) {
    final LandMap land = gameState.getLandMap();
    final int[] tiles = new int[Position.MAP_CELLS * Position.MAP_CELLS];
    final int[] levels = new int[tiles.length];
    final int[] settlements = new int[tiles.length];
    for (int number = 0; number < tiles.length; number++) {
      tiles[number] = land.getCell(number).getTile();
      levels[number] = land.getCell(number).getLevel();
      settlements[number] = findSettlement(land.getCell(number));
    }
    return new LandScene(
        gameData,
        gameState.getLevel().getWorldType(),
        look,
        view,
        mapNumber,
        area,
        width,
        height,
        heights,
        tiles,
        levels,
        settlements,
        List.copyOf(pictures),
        List.copyOf(bodies),
        findWinds());
  }
}
