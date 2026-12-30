package pop2.ui;

import static pop2.ui.OriginalScreen.HEIGHT;
import static pop2.ui.OriginalScreen.WIDTH;

import java.nio.file.Path;
import java.util.List;
import java.util.function.DoubleSupplier;
import pop2.gfx.CloseUp;
import pop2.gfx.Colour;
import pop2.gfx.Formats;
import pop2.gfx.FrameDrawing;
import pop2.gfx.HighRes;
import pop2.gfx.LandScene;
import pop2.gfx.LogicPoint;
import pop2.gfx.Picture;
import pop2.gfx.ViewRender;
import pop2.logic.Command;
import pop2.logic.Fixes;
import pop2.logic.Game;
import pop2.logic.GameRule;
import pop2.logic.GameState;
import pop2.logic.PaintTool;
import pop2.logic.Player;
import pop2.logic.Position;
import pop2.logic.World;
import pop2.sound.ViewRequests;
import pop2.text.Text;

/**
 * The screen on which the game is played: draws the close-up, the overview map, the icons, the buttons and the gauges,
 * and knows which part of the map is shown.
 *
 * <p>In the original's layout at 640 x 400: background DATA\HQAZ.DAT, the 8 x 8 close-up at (352, 126), the effect
 * icons of the chosen element, the lit buttons, the overview map with the cross, the mana gauges. Also the FULL SCREEN
 * layout (0xB33C = 0x18), the bigger table of VIEW LARGE / MAXIMUM (BigTableView) and the palette of the paint mode.
 */
public final class GameScreen {

  private final Game game;
  private final GameState gameState;
  private final World world;
  private final Path gameDir;

  private int pointer = 1;

  /**
   * The overview map and the FULL SCREEN panel.
   */
  private final OverviewMap overviewMap;

  private final NormalPanel panel;
  private final FullScreenPanel fullPanel;
  private final Colosseum colosseum;
  private final BigTableView bigTableView;
  private final WorldPictures pictures;
  private final MapView mapView;
  private final LandPainter painter;
  private final LandPicker picker;
  private final PointMark pointMark;
  private final PaintPaletteView paintPalette;
  private final DeveloperScene developerScene;
  private final MagnetAnimation magnets;

  /**
   * The 640 x 400 screen of the normal layout, and the canvas the game screen is drawn on (bigger with VIEW LARGE /
   * MAXIMUM).
   */
  private final Picture original = new Picture(WIDTH, HEIGHT);

  private Picture screen = original;

  private int hiScale = 1;
  private int fullScale = 1;
  private Picture hiOriginal;
  private Picture hiFull;

  private String message = "";

  /**
   * (key O, the program's own) The close-up outlined in white on the overview map of the normal layout.
   */
  private boolean showViewOutline;

  /**
   * The pointer is the system's mouse pointer (set by the window from pointerPicture()), not drawn into the picture.
   */
  private boolean systemPointer;

  /**
   * Mouse and tools (set by useInput).
   */
  private ScreenInput input;

  /**
   * Two-player game: computes the tick instead of Game.tick (null: Game.tick).
   */
  private Runnable tickRunner;

  /**
   * The sounds requested by the sprites drawn before the last tick (only when collectSounds).
   */
  private List<Integer> viewSounds = List.of();

  private boolean collectSounds;

  /**
   * The state before the last tick (only when captureBefore).
   */
  private byte[] beforeTick;

  private boolean captureBefore;

  /**
   * (command 106) NEW MAP asked for in the last ticks.
   */
  private int newMapRequests;

  /**
   * How the pictures of this frame are drawn (noted for the graphics card, in bands, or at once).
   */
  private FrameDrawing frameDrawing = FrameDrawing.DIRECT;

  /**
   * Font, requesters and the pictures of the panels (shared with App).
   */
  private final Ui ui;

  public GameScreen(Game game, Path gameDir) {
    this(game, gameDir, -1);
  }

  /**
   * fixedStyle 0-3: this graphics set for the whole run (--style), -1: the world type's.
   */
  public GameScreen(Game game, Path gameDir, int fixedStyle) {
    this.game = game;
    this.gameState = game.getGameState();
    this.world = game.getWorld();
    this.gameDir = gameDir;
    overviewMap = new OverviewMap(game);
    final byte[] exe = Formats.readFile(gameDir.resolve("POP2.EXE"));
    pictures = new WorldPictures(gameState, gameDir, fixedStyle);
    panel = new NormalPanel(game, pictures, exe);
    colosseum = new Colosseum(gameState, gameDir, exe, pictures.getBackgroundPixels());
    bigTableView = new BigTableView(world);
    mapView = new MapView(gameState, pictures, bigTableView);
    painter = new LandPainter(game, pictures, mapView);
    picker = new LandPicker(world, mapView, painter);
    pointMark = new PointMark(game, pictures, mapView, painter);
    developerScene = new DeveloperScene(world, pictures, mapView, painter, overviewMap);
    magnets = new MagnetAnimation(gameState, pictures, mapView);
    ui = new Ui(gameDir, exe, pictures.getPalette());
    fullPanel = new FullScreenPanel(ui, game, overviewMap);
    paintPalette = new PaintPaletteView(ui, gameState);
  }

  /**
   * The mouse and keyboard handling the screen asks for the mouse, the tool and the pointer.
   */
  public void useInput(ScreenInput screenInput) {
    input = screenInput;
  }

  /**
   * Pictures and palette of the world type 0xB386 (after a new level), or of the graphics set given with --style.
   */
  public void followWorldType() {
    if (pictures.followWorldType()) {
      takeOverPictures();
    }
  }

  /**
   * Another map is shown from now on.
   */
  void showOtherMap() {
    painter.countOtherMap();
    followWorldType();
  }

  private void takeOverPictures() {
    ui.setPalette(pictures.getPalette());
    if (pictures.isInHighRes()) {
      ui.setHiResOk(pictures.isUiInHighRes());
    }
    overviewMap.redraw();
  }

  /**
   * Hi-res pictures from now on (null: none).
   */
  void setHighRes(HighRes value) {
    pictures.setHighRes(value);
    takeOverPictures();
    ui.setHighRes(value);
  }

  /**
   * The drawing surface of the game screen: 640 x 400, or bigger with VIEW LARGE / MAXIMUM.
   */
  void setCanvas(int width, int height) {
    if (width != mapView.getCanvasWidth() || height != mapView.getCanvasHeight()) {
      mapView.setCanvas(width, height);
      screen = width == WIDTH && height == HEIGHT ? original : new Picture(width, height);
    }
  }

  /**
   * The canvas of FULL SCREEN: with hi-res pictures fullScale times as large inside.
   */
  private Picture getFullSurface() {
    final HighRes shown = pictures.getShownHighRes();
    if (shown == null) {
      return screen;
    }
    if (hiFull == null
        || hiFull.getScale() != fullScale
        || hiFull.getWidth() != mapView.getCanvasWidth()
        || hiFull.getHeight() != mapView.getCanvasHeight()) {
      hiFull = new Picture(mapView.getCanvasWidth(), mapView.getCanvasHeight(), fullScale, shown, true);
    }
    return hiFull;
  }

  /**
   * The 640 x 400 surface of the normal layout: with hi-res pictures hiScale times as large inside.
   */
  private Picture getLowResSurface() {
    final HighRes shown = pictures.getShownHighRes();
    if (shown == null) {
      return original;
    }
    if (hiOriginal == null || hiOriginal.getScale() != hiScale) {
      hiOriginal = new Picture(WIDTH, HEIGHT, hiScale, shown, true);
    }
    return hiOriginal;
  }

  int getHumanDeity() {
    return gameState.getScreen().getPlayedDeity();
  }

  private Player getHumanPlayer() {
    return gameState.getPlayer(getHumanDeity() == 2 ? 2 : 1);
  }

  // -- drawing ----------------------------------------------------------------------
  public Picture draw() {
    for (final Picture surface : new Picture[] {original, screen, hiOriginal, hiFull}) {
      if (surface != null) {
        surface.beginFrame(frameDrawing); // noted (graphics card, bands) or drawn at once
      }
    }
    if (mapView.isFullScreen()) {
      return drawFullScreen();
    }
    final BigTable table = mapView.getBigTable();
    final Picture target =
        table == null
            ? getLowResSurface()
            : bigTableView.getLowResSurface(table, original, pictures.getShownHighRes(), fullScale);
    target.copy(pictures.getBackground(), 0, 0, 0, 0, WIDTH, HEIGHT);
    // (01BA:28EA) the earth walls in front of the close-up (on the bigger table: at its corners)
    final int[][] walls =
        table != null || painter.isIn3d()
            ? new int[0][]
            : new int[][] {
              {mapView.getOriginX(), mapView.getOriginY() + 8, 256, 128},
              {mapView.getOriginX() + 8, mapView.getOriginY() + 8, 384, 512}
            };
    for (final int[] wall : walls) {
      final int rows = 16 * world.getPointHeight(wall[0], wall[1]) - 1;
      if (rows > 0) {
        final int top = 64 - rows;
        target.copy(pictures.getBackground(), wall[3], 205 + top, wall[2], 270 + top, 128, rows);
      }
    }
    panel.drawIcons(target, getHumanPlayer());
    if (table == null) {
      painter.drawCells(target, MapView.CELLS, MapView.ANCHOR_X, MapView.ANCHOR_Y);
    }
    overviewMap.draw(target, OverviewMap.NORMAL_X, OverviewMap.NORMAL_Y, pictures.getPalette());
    if (showViewOutline) {
      drawViewOutline(target, table);
    }
    // (01BA:1A7A) the cross on the map at cell (x0 + 3, y0 + 3)
    final int crossX = mapView.getOriginX() + 3;
    final int crossY = mapView.getOriginY() + 3;
    if (pictures.getGameData().isDrawable(79)) {
      target.blit(
          pictures.getGameData().getSprites().get(79), 2 * (4 + 64 + crossX - crossY), 2 * (4 + (crossX + crossY) / 2));
    }
    drawCrowd(target, table);
    if (!gameState.getProgress().isPaintMode()) {
      colosseum.drawFigure(target, pictures.getGameData());
    } else if (table == null) {
      paintPalette.draw(target, WIDTH); // (01BA:577E) the paint palette instead of the figure
    }
    panel.drawGauges(target, getHumanPlayer());
    updateViewFlags();
    if (table != null) {
      return drawBigTable(target, table);
    }
    drawPointers(target);
    return target;
  }

  /**
   * The picture of the bigger table: the static parts (sky, edges, pit), the dynamic parts copied from the 640 x 400
   * screen drawn without land (map, colosseum, panels with icons and gauges), the palette of the paint mode, scaled by
   * k; then the earth walls at the front corners, the land (k n x k n cells, 1:1), the point mark and the pointer.
   */
  private Picture drawBigTable(Picture lowRes, BigTable table) {
    final HighRes shown = pictures.getShownHighRes();
    if (shown != null) {
      final Picture canvas =
          bigTableView.composeFine(
              table,
              lowRes,
              pictures.getBackground(),
              shown,
              fullScale,
              mapView.getCanvasWidth(),
              mapView.getCanvasHeight());
      canvas.continueFrame(frameDrawing); // the rest in bands or on the graphics card
      paintPalette.draw(canvas.view(BigTableView.getFrameFineness(table, fullScale)), table.getWidth());
      return drawBigTableRest(table, canvas);
    }
    final Picture frame = bigTableView.composeFrame(table, lowRes, pictures.getBackground());
    paintPalette.draw(frame, table.getWidth()); // (over the colosseum, at the right edge)
    BigTableView.scaleFrame(table, frame, screen, mapView.getCanvasWidth());
    screen.continueFrame(frameDrawing); // the rest in bands or on the graphics card
    return drawBigTableRest(table, screen);
  }

  /**
   * The bigger table after its frame: earth walls, land, point mark, pointer.
   */
  private Picture drawBigTableRest(BigTable table, Picture canvas) {
    final TableOrigin origin = mapView.getTableOrigin(table);
    if (!painter.isIn3d()) { // (the land in 3D has walls of its own, as high as it is just then)
      bigTableView.drawWalls(table, origin, canvas, pictures.getBackground());
    }
    final CloseUp view = new CloseUp(mapView.getOriginX(), mapView.getOriginY(), origin.anchorX(), origin.anchorY());
    final LandScene.Area area =
        new LandScene.Area(
            Math.max(0, origin.cellX()),
            Math.max(0, origin.cellY()),
            Math.min(Position.MAP_CELLS, origin.cellX() + table.getLandCells()),
            Math.min(Position.MAP_CELLS, origin.cellY() + table.getLandCells()));
    painter.drawLand(canvas, view, view, mapView.getViewCells(), area);
    drawPointers(canvas);
    return canvas;
  }

  private void drawPointers(Picture target) {
    pointMark.draw(target, picker.pick(input.getMouseX(), input.getMouseY()));
    if (game.getResult() == null && input.isActive()) {
      drawPointer(target); // (on the other screens and the result requester: their own pointer)
    }
  }

  /**
   * The FULL SCREEN layout (0xB33C = 0x18): a black screen (01BA:CC6A), the big close-up (01BA:255C: block of cell (i,
   * j) relative to (x0, y0) at (320 + 32 (i - j), 64 + 16 (i + j) - 16 h), figures 2 pixels higher), on the left the
   * panel of EMSICON1 pictures (01BA:55B4): four pieces, the 6 effects of the chosen element, a 64 x 64 map of heights
   * (one pixel per cell), the cross of the close-up on it, the mana gauges of all 36 effects (2A47:16C7) and the lit
   * buttons (2A47:0F5B). No colosseum.
   */
  private Picture drawFullScreen() {
    final Picture target = getFullSurface();
    target.fill(Colour.BLACK);
    // (on a bigger canvas, more cells around the same anchor)
    final CloseUp view =
        new CloseUp(mapView.getOriginX(), mapView.getOriginY(), mapView.getFullAnchorX(), mapView.getFullAnchorY());
    final CloseUp objectView = view.raise(2);
    painter.drawLand(
        target,
        view,
        objectView,
        mapView.getViewCells(),
        new LandScene.Area(0, 0, Position.MAP_CELLS, Position.MAP_CELLS));
    updateViewFlags();
    // on a bigger canvas the panel is drawn on its own picture and scaled by a whole factor, so it does
    // not shrink on big screens; behind it black (its gaps), below it the land
    final int panelScale = mapView.getPanelScale();
    if (mapView.isBigCanvas()) {
      target.fill(Colour.BLACK, 0, 0, 64 * panelScale, 400 * panelScale);
    }
    final Picture side =
        panelScale == 1
            ? target
            : target.isHighRes() ? target.view(target.getScale() * panelScale) : new Picture(96, 400);
    if (side != target && !side.isHighRes()) {
      side.fill(Colour.BLACK, 0, 0, 64, 400);
    }
    fullPanel.draw(
        side,
        pictures.getGameData(),
        pictures.getPalette(),
        getHumanDeity(),
        getHumanPlayer(),
        mapView.getOriginX(),
        mapView.getOriginY(),
        input.getTool());
    if (side != target && !side.isHighRes()) { // (the cross on the map may reach a little beyond the panel)
      target.blitScaled(side, 0, 0, 96 * panelScale, 400 * panelScale);
    }
    // the original has no colosseum here and so no paint palette (bug list point 68); correction 68
    // draws it at its usual place (the top right corner)
    if (Fixes.isActive(68)) {
      paintPalette.draw(target, mapView.getCanvasWidth());
    } else {
      paintPalette.hide();
    }
    drawPointers(target);
    return target;
  }

  /**
   * The spectators in the colosseum, composed in colour numbers over the background.
   */
  private void drawCrowd(Picture target, BigTable table) {
    int mouseX = input.getMouseX();
    int mouseY = input.getMouseY();
    if (table != null) { // (the mouse over the bigger picture -> 640 x 400)
      final ScreenPoint point = mapView.getShownScreenPoint(table, 2 * mouseX, 2 * mouseY);
      mouseX = point != null ? point.x() / 2 : 0;
      mouseY = point != null ? point.y() / 2 : 0;
    }
    colosseum.drawCrowd(target, pictures.getPalette(), mouseX, mouseY);
  }

  /**
   * The game's pointer (HPOINTER, by the tool), its top left corner at the mouse.
   */
  private void drawPointer(Picture target) {
    final PaintTool paintTool = gameState.getScreen().getPaintTool();
    if (gameState.getProgress().isPaintMode() && paintTool != null) {
      // (01BA:2193) the paint tool follows the mouse
      for (final ViewRender.Draw draw :
          ViewRender.sequenceDraws(
              pictures.getGameData(), paintTool.getSequence(), new LogicPoint(input.getMouseX(), input.getMouseY()))) {
        target.blit(pictures.getGameData().getSprites().get(draw.sprite()), draw.x(), draw.y());
      }
    }
    pointer = input.choosePointer(gameState.getProgress().getShortTick(), pointer);
    final Picture picture = getPointerPicture();
    if (picture != null && !systemPointer) {
      target.blit(picture, 2 * input.getMouseX(), 2 * input.getMouseY());
    }
  }

  /**
   * The pointer shown at the last draw() (null: none), its top left corner at the mouse.
   */
  Picture getPointerPicture() {
    return game.getResult() == null ? pictures.getPointer(pointer) : null;
  }

  /**
   * The overview map is drawn anew in full (after a new level or a loaded game).
   */
  public void redrawMap() {
    overviewMap.redraw();
  }

  /**
   * The arrow of the requesters and the deity screen (HPOINTER 1).
   */
  Picture getArrowPointer() {
    return pictures.getPointer(1);
  }

  Path getGameDir() {
    return gameDir;
  }

  /**
   * (key O) The outline of the close-up on the overview map: the original's 8 x 8 cells or the cells of the bigger
   * table, white, one point thick.
   */
  private void drawViewOutline(Picture target, BigTable table) {
    final int cellX;
    final int cellY;
    final int cells;
    if (table == null) {
      cellX = mapView.getOriginX();
      cellY = mapView.getOriginY();
      cells = MapView.CELLS;
    } else {
      final TableOrigin origin = mapView.getTableOrigin(table);
      cellX = origin.cellX();
      cellY = origin.cellY();
      cells = table.getLandCells();
    }
    final int[][] corners = {
      OverviewMap.getCornerPoint(cellX, cellY),
      OverviewMap.getCornerPoint(cellX + cells, cellY),
      OverviewMap.getCornerPoint(cellX + cells, cellY + cells),
      OverviewMap.getCornerPoint(cellX, cellY + cells)
    };
    target.drawPolygonOutline(Colour.WHITE, corners, 1);
  }

  /**
   * What the close-up shows, ORed into the deities' land rules (where the human may change the land).
   */
  void updateViewFlags() {
    final int[] flags = ViewRender.getViewLandFlags(pictures.getGameData(), gameState, mapView.getViewCells());
    for (int deity = 1; deity <= 2; deity++) {
      gameState.getPlayer(deity).addLandRule(flags[deity]);
    }
  }

  // -- input ------------------------------------------------------------------------

  /**
   * (01BA:401B) May the human change the land at the point?
   */
  boolean isLandAllowed(int pointX, int pointY) {
    if (gameState.getProgress().isPaintMode()) {
      return true;
    }
    final int landBits = getHumanPlayer().getLandRule();
    if (GameRule.RAISE_LOWER_ANYWHERE_ON_MAP.isIn(landBits)) {
      return true;
    }
    return GameRule.RAISE_LOWER_ANYWHERE_AT_SEA_LEVEL.isIn(landBits) && world.getPointHeight(pointX, pointY) <= 0;
  }

  /**
   * (01BA:401B) The bit "anywhere" of the human's land rule (or the paint mode).
   */
  boolean isLandAllowedAnywhere() {
    return gameState.getProgress().isPaintMode()
        || GameRule.RAISE_LOWER_ANYWHERE_ON_MAP.isIn(getHumanPlayer().getLandRule());
  }

  /**
   * One game tick as the program does it: the close-up's origin for the logic, the turning papal magnets, the tick, the
   * corner heights.
   */
  public void step() {
    if (game.getResult() != null) {
      return; // (the level has ended)
    }
    // (the original's 8 x 8 close-up sits in the middle of the bigger developer view)
    gameState
        .getScreen()
        .setView(mapView.getOriginX() + mapView.getBorder(), mapView.getOriginY() + mapView.getBorder());
    if (!mapView.isDeveloperView()) {
      input.beforeTick(); // cloud, held left button (not in the developer view)
    }
    if (tickRunner == null) {
      magnets.step(); // (changes the game for the magnets in view only: not in a two-player game)
    }
    gameState.getScreen().tick();
    // all cells seen request their sounds (as drawn before the tick)
    viewSounds =
        collectSounds
            ? ViewRequests.collectRequests(
                gameState,
                pictures.getGameData(),
                mapView.isDeveloperView() ? null : mapView.getViewCells(),
                !mapView.isFullScreen() && !gameState.getProgress().isPaintMode())
            : List.of();
    // the state before the tick, for the problem reports (after the screen's own changes)
    beforeTick = captureBefore ? gameState.toSavedGame() : null;
    if (tickRunner == null) {
      game.tick(false);
    } else {
      tickRunner.run(); // (two-player game: the session computes the tick, perhaps after going back)
    }
    world.updateHeightsFromCells(0, 0, Position.MAP_CELLS, Position.MAP_CELLS); // effects change cells directly
    for (final Command request : game.takePaintRequests()) {
      if (request == Command.LANDSCAPE) {
        nextWorldType();
      } else {
        newMapRequests++; // (command 106: App builds the new map)
      }
    }
  }

  void setTickRunner(Runnable runner) {
    tickRunner = runner;
  }

  /**
   * (01BA:52C7, command 122) The next world type: 0xB386 + 1, after 3 back to 0; pictures and land rules follow.
   */
  private void nextWorldType() {
    final int worldType = game.nextWorldType();
    followWorldType();
    message = Text.format("msg.landscape", worldType);
  }

  /**
   * The original's game speed: at most 72.8 / GAME SPEED (0xB3AC) ticks per second.
   */
  public double getTickRate(double ticksPerSecond) {
    final int gameSpeed = gameState.getProgress().getSpeed();
    return gameSpeed != 0 ? Math.min(ticksPerSecond, 72.8 / gameSpeed) : ticksPerSecond;
  }

  Game getGame() {
    return game;
  }

  GameState getGameState() {
    return gameState;
  }

  void setHiScale(int hiScale) {
    this.hiScale = hiScale;
  }

  void setFullScale(int fullScale) {
    this.fullScale = fullScale;
  }

  public String getMessage() {
    return message;
  }

  void setMessage(String message) {
    this.message = message;
  }

  void setShowViewOutline(boolean showViewOutline) {
    this.showViewOutline = showViewOutline;
  }

  public void setSystemPointer(boolean systemPointer) {
    this.systemPointer = systemPointer;
  }

  /**
   * The cell of the close-up's top corner.
   */
  public int getOriginX() {
    return mapView.getOriginX();
  }

  public void setOriginX(int originX) {
    mapView.setOriginX(originX);
  }

  public int getOriginY() {
    return mapView.getOriginY();
  }

  public void setOriginY(int originY) {
    mapView.setOriginY(originY);
  }

  public int getWaterStep() {
    return painter.getWaterStep();
  }

  public void setWaterStep(int waterStep) {
    painter.setWaterStep(waterStep);
  }

  public void setBloomClock(DoubleSupplier bloomClock) {
    painter.setBloomClock(bloomClock);
  }

  WorldPictures getPictures() {
    return pictures;
  }

  MapView getMapView() {
    return mapView;
  }

  LandPainter getPainter() {
    return painter;
  }

  LandPicker getPicker() {
    return picker;
  }

  PaintPaletteView getPaintPalette() {
    return paintPalette;
  }

  DeveloperScene getDeveloperScene() {
    return developerScene;
  }

  Ui getUi() {
    return ui;
  }

  void setFrameDrawing(FrameDrawing frameDrawing) {
    this.frameDrawing = frameDrawing;
  }

  List<Integer> getViewSounds() {
    return viewSounds;
  }

  void setCollectSounds(boolean collectSounds) {
    this.collectSounds = collectSounds;
  }

  byte[] getBeforeTick() {
    return beforeTick;
  }

  void setBeforeTick(byte[] beforeTick) {
    this.beforeTick = beforeTick;
  }

  void setCaptureBefore(boolean captureBefore) {
    this.captureBefore = captureBefore;
  }

  int getNewMapRequests() {
    return newMapRequests;
  }

  void setNewMapRequests(int newMapRequests) {
    this.newMapRequests = newMapRequests;
  }
}
