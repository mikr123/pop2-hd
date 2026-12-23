package pop2.ui;

import java.util.ArrayList;
import java.util.List;
import pop2.gfx.Colour;
import pop2.gfx.Picture;
import pop2.logic.Cell;
import pop2.logic.CodeTable;
import pop2.logic.Figure;
import pop2.logic.Game;
import pop2.logic.GameRule;
import pop2.logic.GameState;
import pop2.logic.LandRect;
import pop2.logic.ObjectFlag;
import pop2.logic.ObjectKind;
import pop2.logic.ObjectState;
import pop2.logic.Position;
import pop2.logic.ScreenLayout;
import pop2.logic.SpecialCode;
import pop2.logic.Table;
import pop2.logic.Tile;
import pop2.logic.World;

/**
 * The small map of the whole land on the game screen: shows the land (its kinds or, with CARTOG and in FULL SCREEN, its
 * heights) and the figures as blinking dots. The land is kept as a picture and only the changed parts are drawn again.
 * On the game screen at (47, 67).
 */
final class OverviewMap {

  /**
   * The map of the normal layout: cell (x, y) at (8, 8) + 2 (64 + x - y, (x + y) >> 1).
   */
  static final int NORMAL_X = 8;

  static final int NORMAL_Y = 8;

  /**
   * A word of the map dot colours holds the colour number as its remainder.
   */
  private static final int DOT_COLOURS = 16;

  /**
   * The dot colours by kind: walker 0, settlement 2, fighting 4, with the plague 6 (+ 1 on odd ticks).
   */
  private static final int DOT_WALKER = 0;

  private static final int DOT_SETTLEMENT = 2;
  private static final int DOT_FIGHTING = 4;
  private static final int DOT_PLAGUE = 6;

  private static final int CELLS = Position.MAP_CELLS;

  private final Game game;
  private final GameState gameState;
  private final World world;

  /**
   * The land drawn so far (256 x 128).
   */
  private final Picture land = new Picture(4 * CELLS, 2 * CELLS);

  /**
   * The FULL SCREEN map put together (one point per cell), then drawn as one picture.
   */
  private final Picture points = new Picture(CELLS, CELLS);

  /**
   * The whole land is to be drawn anew.
   */
  private boolean redrawAll = true;

  /**
   * The land shows heights (else land kinds).
   */
  private boolean heights;

  /**
   * A figure as it appears on the overview map: a dot on its cell in the colour of its deity.
   */
  record MapDot(int x, int y, int colour) {
  }

  OverviewMap(Game game) {
    this.game = game;
    this.gameState = game.getGameState();
    this.world = game.getWorld();
  }

  /**
   * The whole land is drawn anew at the next picture (world type changed, a new level).
   */
  void redraw() {
    redrawAll = true;
  }

  /**
   * Where the corner of cell (x, y) lies on the map of the normal layout (640 x 400 points).
   */
  static int[] getCornerPoint(int x, int y) {
    return new int[] {NORMAL_X + (CELLS + x - y) * 2, NORMAL_Y + Math.floorDiv(x + y, 2) * 2};
  }

  /**
   * (01BA:56AF) The height of a cell on the maps: its level, one more unless the tile lies flat.
   */
  private static int getMapHeight(int level, int tile) {
    return level + (Tile.isFlatOnMap(tile) ? 0 : 1);
  }

  /**
   * The table of the height colours of a tile on the maps.
   */
  private static Table getHeightColourTable(int tile) {
    return Tile.isLava(tile) ? Table.LAVA_HEIGHT_COLOUR : Table.HEIGHT_COLOUR;
  }

  private static int getColour(int[] palette, int number) {
    return number < palette.length ? palette[number] : Colour.BLACK;
  }

  /**
   * The palette number of a cell's height colour.
   */
  private int getHeightColour(Cell mapCell) {
    final int tile = mapCell.getTile();
    return game.getObjectSimulation()
        .getGameTables()
        .getEntry(getHeightColourTable(tile), getMapHeight(mapCell.getLevel(), tile));
  }

  /**
   * The map with its top left corner at (mapX, mapY), two points per cell, with the figure dots (they go onto the
   * target only and last one frame).
   */
  void draw(Picture target, int mapX, int mapY, int[] palette) {
    final boolean showHeights =
        !gameState.getScreen().isLayout(ScreenLayout.NORMAL) || gameState.getSpecialCodes().isOn(SpecialCode.CARTOG);
    final List<LandRect> rectangles = new ArrayList<>();
    if (showHeights != heights) {
      heights = showHeights; // (heights or land kinds: the map is drawn anew)
      land.fill(0);
      redrawAll = true;
    }
    if (redrawAll) {
      rectangles.add(new LandRect(0, 0, CELLS - 1, CELLS - 1));
      redrawAll = false;
    } else {
      rectangles.addAll(world.getChangedRects());
    }
    world.getChangedRects().clear();
    for (final LandRect rectangle : rectangles) {
      for (int y = rectangle.top(); y <= rectangle.bottom(); y++) {
        for (int x = rectangle.left(); x <= rectangle.right(); x++) {
          final Cell mapCell = gameState.getLandMap().getCell(y * CELLS + x);
          final int number =
              heights
                  ? getHeightColour(mapCell)
                  : game.getObjectSimulation().getGameTables().getEntry(Table.MAP_COLOUR, mapCell.getTile());
          land.fill(getColour(palette, number), (CELLS + x - y) * 2, ((x + y) / 2) * 2, 2, 2);
        }
      }
    }
    target.blit(land, mapX, mapY);
    for (final MapDot dot : getDots()) {
      target.fill(
          getColour(palette, dot.colour()),
          mapX + (CELLS + dot.x() - dot.y()) * 2,
          mapY + ((dot.x() + dot.y()) / 2) * 2,
          2,
          2);
    }
  }

  /**
   * (01BA:56AF, 01BA:7C33) The FULL SCREEN map: one point per cell in its height colour, the figure dots on top.
   */
  void drawPoints(Picture target, int[] palette) {
    // put together in a picture of its own and drawn at once: one drawing instead of 4096
    // single points (the same points when all colours are opaque; else point by point as before)
    final int[] pointPixels = points.getPixelsToChange();
    boolean opaque = true;
    for (int cellIndex = 0; cellIndex < CELLS * CELLS; cellIndex++) {
      pointPixels[cellIndex] = getColour(palette, getHeightColour(gameState.getLandMap().getCell(cellIndex)));
      opaque &= Colour.isOpaque(pointPixels[cellIndex]);
    }
    final List<MapDot> dots = getDots();
    for (final MapDot dot : dots) {
      final int colour = getColour(palette, dot.colour());
      opaque &= Colour.isOpaque(colour) && 0 <= dot.x() && dot.x() < CELLS && 0 <= dot.y() && dot.y() < CELLS;
      if (opaque) {
        pointPixels[dot.y() * CELLS + dot.x()] = colour;
      }
    }
    if (opaque) {
      target.blit(points, 0, 0);
      return;
    }
    for (int cellIndex = 0; cellIndex < CELLS * CELLS; cellIndex++) {
      target.setPixel(
          cellIndex % CELLS,
          cellIndex / CELLS,
          getColour(palette, getHeightColour(gameState.getLandMap().getCell(cellIndex))));
    }
    for (final MapDot dot : dots) {
      target.setPixel(dot.x(), dot.y(), getColour(palette, dot.colour()));
    }
  }

  /**
   * Figures as blinking dots on the map (01BA:7B51-7C45): colour word from a code-segment table (0x2CD6) by owner, kind
   * and odd/even tick.
   */
  private List<MapDot> getDots() {
    final List<MapDot> dots = new ArrayList<>();
    final int human = gameState.getScreen().getHumanDeity();
    final int options = gameState.getLevel().getRules(human);
    final int oddTick = gameState.getProgress().getShortTick() % 2;
    for (final Figure object : gameState.getFigures()) {
      final int owner = object.getOwner();
      final ObjectState state = object.getState();
      if (owner == 0
          || (!object.isKind(ObjectKind.WALKER) && !object.isKind(ObjectKind.SETTLEMENT))
          || state == ObjectState.RUIN) {
        continue;
      }
      if (GameRule.OPPONENTS_DOTS_HIDDEN.isIn(options) && owner != human) {
        continue;
      }
      final int kindOffset =
          object.isFlag(ObjectFlag.OVERLAY)
              ? DOT_PLAGUE
              : state == ObjectState.SETTLEMENT
                  ? DOT_SETTLEMENT
                  : state == ObjectState.ATTACK || state == ObjectState.DEFEND ? DOT_FIGHTING : DOT_WALKER;
      final int colourWord =
          game.getObjectSimulation().getGameTables().getEntry(CodeTable.MAP_DOT_COLOURS, owner, kindOffset + oddTick);
      if (colourWord < 0) {
        continue;
      }
      final int x = object.getCellX();
      final int y = object.getCellY();
      if (x < CELLS && y < CELLS) {
        dots.add(new MapDot(x, y, colourWord % DOT_COLOURS));
      }
    }
    return dots;
  }
}
