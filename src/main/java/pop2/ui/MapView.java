package pop2.ui;

import static pop2.ui.OriginalScreen.HEIGHT;
import static pop2.ui.OriginalScreen.WIDTH;

import java.util.ArrayList;
import java.util.List;
import pop2.gfx.ViewRender;
import pop2.logic.CellPoint;
import pop2.logic.GameState;
import pop2.logic.Position;
import pop2.logic.ScreenLayout;

/**
 * Which part of the map the game screen shows, in which layout, and where on the canvas it lies.
 */
final class MapView {

  /**
   * The close-up of the original's layout: so many cells in each direction, block (i, j) at the anchor + (32 (i - j),
   * 16 (i + j)).
   */
  static final int CELLS = 8;

  static final int ANCHOR_X = 352;
  static final int ANCHOR_Y = 126;

  private final GameState gameState;
  private final WorldPictures pictures;
  private final BigTableView bigTableView;

  /**
   * The cell of the close-up's top corner.
   */
  private int originX;

  private int originY;
  private int canvasWidth = WIDTH;
  private int canvasHeight = HEIGHT;

  /**
   * The developer view (Tab): a bigger close-up on the whole window, with so many cells.
   */
  private boolean developerView;

  private int size = CELLS;

  MapView(GameState gameState, WorldPictures pictures, BigTableView bigTableView) {
    this.gameState = gameState;
    this.pictures = pictures;
    this.bigTableView = bigTableView;
    followGame();
  }

  /**
   * The close-up where the game has its own.
   */
  void followGame() {
    placeAt(gameState.getScreen().getViewX(), gameState.getScreen().getViewY());
  }

  int getOriginX() {
    return originX;
  }

  void setOriginX(int originX) {
    this.originX = originX;
  }

  int getOriginY() {
    return originY;
  }

  void setOriginY(int originY) {
    this.originY = originY;
  }

  /**
   * The close-up of the original's size with its top corner at this cell, as far as the map allows.
   */
  void placeAt(int cellX, int cellY) {
    originX = clampOrigin(cellX);
    originY = clampOrigin(cellY);
  }

  /**
   * The close-up of the original's size moved by so many cells, kept on the map.
   */
  void scroll(int cellsX, int cellsY) {
    placeAt(originX + cellsX, originY + cellsY);
  }

  int getCanvasWidth() {
    return canvasWidth;
  }

  int getCanvasHeight() {
    return canvasHeight;
  }

  /**
   * The size of the game screen's surface: 640 x 400, or bigger with VIEW LARGE / MAXIMUM.
   */
  void setCanvas(int width, int height) {
    canvasWidth = width;
    canvasHeight = height;
  }

  int getSize() {
    return size;
  }

  boolean isDeveloperView() {
    return developerView;
  }

  /**
   * Switches the developer view with so many cells on, or back to the original's close-up; the middle stays.
   */
  void setDeveloperView(boolean on, int cells) {
    final int middleX = originX + getBorder();
    final int middleY = originY + getBorder();
    developerView = on;
    size = on ? cells : CELLS;
    moveTo(middleX - getBorder(), middleY - getBorder());
  }

  /**
   * How many cells the close-up shows on each side beyond the original's, which lies in its middle.
   */
  int getBorder() {
    return (size - CELLS) / 2;
  }

  private static int clampOrigin(int value) {
    return Math.max(0, Math.min(Position.MAP_CELLS - CELLS, value));
  }

  boolean isBigCanvas() {
    return canvasWidth != WIDTH || canvasHeight != HEIGHT;
  }

  /**
   * Whole scale factor of the FULL SCREEN panel: 1 on 640 x 400, on bigger canvases height / 400.
   */
  int getPanelScale() {
    return isBigCanvas() ? Math.max(1, canvasHeight / 400) : 1;
  }

  /**
   * Where cell (x0, y0) of FULL SCREEN is drawn: (320, 64) on 640 x 400, on a bigger canvas in the middle of its width
   * and as far below the top as there.
   */
  int getFullAnchorX() {
    return canvasWidth / 2;
  }

  int getFullAnchorY() {
    return 64 + (canvasHeight - 400) / 2;
  }

  /**
   * The bigger table for the canvas, or null (640 x 400, FULL SCREEN). Built at canvas / k (k = whole factor, height /
   * 400) and scaled by k; the land is drawn 1:1 (k n x k n cells).
   */
  BigTable getBigTable() {
    if (developerView || isFullScreen() || !isBigCanvas()) {
      return null;
    }
    return bigTableView.getTable(
        canvasWidth, canvasHeight, pictures.getWorldType(), pictures.getBackground().getPixels());
  }

  /**
   * The cell at the back corner of the bigger table, so that the original's 8 x 8 close-up lies in its middle, and the
   * anchor of cell (ox, oy) on the canvas.
   */
  TableOrigin getTableOrigin(BigTable table) {
    return BigTableView.getOrigin(table, originX, originY);
  }

  /**
   * A point of the canvas (hi-res) -> the point of the 640 x 400 screen shown there when it is a panel or an island,
   * else null.
   */
  ScreenPoint getShownScreenPoint(BigTable table, int x, int y) {
    return BigTableView.getShownScreenPoint(table, x, y);
  }

  /**
   * 0xB33C: 8 the normal layout, 0x18 FULL SCREEN.
   */
  int getLayout() {
    return gameState.getScreen().getLayoutCode();
  }

  /**
   * Is the original's normal layout shown (not FULL SCREEN)?
   */
  boolean isNormalLayout() {
    return getLayout() == ScreenLayout.NORMAL.getCode();
  }

  boolean isFullScreen() {
    return !developerView && getLayout() == ScreenLayout.FULL_SCREEN.getCode();
  }

  /**
   * The cells the close-up shows (and the original draws): FULL SCREEN 18 x 2 lines of 10 (01BA:255C), else 8 x 8.
   */
  List<CellPoint> getViewCells() {
    if (developerView) { // (the developer view: all its cells)
      return ViewRender.getViewCells(originX, originY, size);
    }
    if (isFullScreen()) {
      return getFullCells();
    }
    final BigTable table = getBigTable();
    if (table != null) { // the bigger table: all its cells
      final TableOrigin origin = getTableOrigin(table);
      return ViewRender.getViewCells(origin.cellX(), origin.cellY(), table.getLandCells());
    }
    return ViewRender.getViewCells(originX, originY, CELLS);
  }

  /**
   * The cells of the FULL SCREEN close-up: the original's 18 x 2 lines of 10 (01BA:255C) on 640 x 400; on a bigger
   * canvas every cell whose block can reach it, back to front.
   */
  private List<CellPoint> getFullCells() {
    if (!isBigCanvas()) {
      return ViewRender.getFullViewCells(originX, originY);
    }
    final int anchorX = getFullAnchorX();
    final int anchorY = getFullAnchorY();
    final List<CellPoint> cells = new ArrayList<>();
    for (int sum = -Math.floorDiv(anchorY, 16) - 3; sum < Math.floorDiv(canvasHeight - anchorY, 16) + 9; sum++) {
      for (int difference = -Math.floorDiv(anchorX, 32) - 2;
          difference < Math.floorDiv(canvasWidth - anchorX, 32) + 2;
          difference++) {
        if ((sum + difference) % 2 != 0) {
          continue;
        }
        cells.add(
            new CellPoint(originX + Math.floorDiv(sum + difference, 2), originY + Math.floorDiv(sum - difference, 2)));
      }
    }
    return cells;
  }

  /**
   * The close-up's corner moved to cell (x, y), kept on the map.
   */
  void moveTo(int x, int y) {
    final int limit = Position.MAP_CELLS - size;
    originX = Math.max(0, Math.min(limit, x));
    originY = Math.max(0, Math.min(limit, y));
  }
}
