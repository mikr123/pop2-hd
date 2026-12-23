package pop2.ui;

import static pop2.ui.OriginalScreen.HEIGHT;
import static pop2.ui.OriginalScreen.WIDTH;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import pop2.gfx.CellObjects;
import pop2.gfx.CellPlace;
import pop2.gfx.CloseUp;
import pop2.gfx.Colour;
import pop2.gfx.Formats;
import pop2.gfx.GameData;
import pop2.gfx.HighRes;
import pop2.gfx.LogicPoint;
import pop2.gfx.Picture;
import pop2.gfx.PixelOffset;
import pop2.gfx.ScreenFormats;
import pop2.gfx.ViewRender;
import pop2.logic.Bits;
import pop2.logic.Cell;
import pop2.logic.CellPoint;
import pop2.logic.CodeTable;
import pop2.logic.Command;
import pop2.logic.ExeSegment;
import pop2.logic.ExeTable;
import pop2.logic.Game;
import pop2.logic.GameObject;
import pop2.logic.GameRule;
import pop2.logic.GameState;
import pop2.logic.GameTables;
import pop2.logic.ObjectKind;
import pop2.logic.PaintTool;
import pop2.logic.Player;
import pop2.logic.Position;
import pop2.logic.ScenarioEvent;
import pop2.logic.ScreenLayout;
import pop2.logic.Sequence;
import pop2.logic.Table;
import pop2.logic.TileFlag;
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

  /**
   * A sequence's entries are 4 bytes long (sprite word, offsets).
   */
  private static final int SEQUENCE_ENTRY_SIZE = 4;

  /**
   * The cross of the close-up sits on a 16-pixel grid of lo-res x below 512.
   */
  private static final int CROSS_GRID = 16;

  private static final int CROSS_COLUMNS = 32;

  /**
   * Fields of a record of Table.PANEL_GAUGES and Table.FULL_SCREEN_GAUGES.
   */
  private static final int GAUGE_X = 0;

  private static final int GAUGE_Y = 1;
  private static final int GAUGE_COLOUR = 2;

  /**
   * The corners of the cell marked under the mouse (records of Table.CORNER_MARKS): all four, or on the front edges of
   * the close-up only some of them.
   */
  private static final int[] CORNERS_ALL = {0, 1, 2, 3};

  private static final int[] CORNERS_FRONT_Y = {0, 1};

  private static final int[] CORNERS_FRONT_X = {0, 3};

  private static final int[] CORNERS_FRONT_BOTH = {0};

  static final int VIEW_ANCHOR_X = 352;
  static final int VIEW_ANCHOR_Y = 126; // GAME_VIEW_ANCHOR: block (i, j) at anchor + (32 (i - j), 16 (i + j))
  private static final int N = 64;
  private static final int VIEW_CELLS = 8;

  /**
   * The developer view's overview map at (10, 10).
   */
  private static final int DEVELOPER_MAP_X = 10;

  private static final int DEVELOPER_MAP_Y = 10;

  private final Game game;
  private final GameState gameState;
  private final World world;
  private final Path gameDir;
  private final byte[] exe;
  private final byte[] bgIdx;

  /**
   * The pointers HPOINTER in the palette of the world type, and the one shown.
   */
  private final List<Picture> pointers = new ArrayList<>();

  private int pointer = 1;
  private final int[] iconOfSlot = new int[36];
  private final List<int[]> gauges = new ArrayList<>();
  private int style = -1;
  private final int fixedStyle;
  private GameData gameData;
  private int[] palette;
  private Picture background;
  private final List<Picture> icons = new ArrayList<>();

  /**
   * The overview map, the corner point under the mouse, the FULL SCREEN panel.
   */
  private final OverviewMap overviewMap;

  private final PointPicker picker;
  private final FullScreenPanel fullPanel;
  private final Colosseum colosseum;
  private final BigTableView bigTableView;

  /**
   * The 640 x 400 screen of the normal layout, and the canvas the game screen is drawn on (bigger with VIEW LARGE /
   * MAXIMUM).
   */
  private final Picture original = new Picture(WIDTH, HEIGHT);

  private Picture screen = original;

  /**
   * Hi-res pictures (null: none), how many inner points per point the 640 x 400 screen is drawn with (as large as it
   * appears, at most 4), and the surfaces (kept between pictures).
   */
  private HighRes highRes;

  /**
   * The hi-res pictures are shown (the switch HIGH RES); registered stay their pictures either way.
   */
  private boolean highResShown = true;

  private int hiScale = 1;
  private int fullScale = 1;
  private Picture hiOriginal;
  private Picture hiFull;
  private int canvasWidth = WIDTH;
  private int canvasHeight = HEIGHT;

  /**
   * Close-up origin (cell of the top corner) and the water animation step.
   */
  private int originX;

  private int originY;
  private int waterStep;

  private String message = "";

  /**
   * Draw the pointer and the mark of the point under the mouse into the picture.
   */
  private boolean showPointer = true;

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
   * Font, requesters and the pictures of the panels (shared with App).
   */
  private final Ui ui;

  /**
   * The paint palette as drawn last (null: not shown).
   */
  private Requester paintRequester;

  /**
   * The scenario editor of the paint palette.
   */
  private final ScenarioEditor scenario;

  public GameScreen(Game game, Path gameDir) {
    this(game, gameDir, -1);
  }

  /**
   * fixedStyle 0-3: this graphics set for the whole run (--style), -1: the world type's.
   */
  public GameScreen(Game game, Path gameDir, int fixedStyle) {
    this.fixedStyle = fixedStyle;
    this.game = game;
    this.gameState = game.getGameState();
    this.world = game.getWorld();
    this.gameDir = gameDir;
    overviewMap = new OverviewMap(game);
    picker = new PointPicker(world);
    exe = Formats.readFile(gameDir.resolve("POP2.EXE"));
    final int codeBase = ExeSegment.CODE.getFileOffset(exe);
    for (int slot = 0; slot < Table.EFFECT_SLOTS; slot++) {
      // (entry / 6 + 1 = EMSICONS sprite)
      iconOfSlot[slot] = ExeTable.getEntry(exe, codeBase, CodeTable.ICON_OF_SLOT, slot) / 6 + 1;
    }
    // 01BA:58D0: the mana gauges beside the effect icons, (x, y, colour) in lo-res units
    gauges.addAll(List.of(game.getObjectSimulation().getGameTables().getRecords(Table.PANEL_GAUGES)));
    bgIdx = ScreenFormats.loadPlanar(gameDir.resolve("DATA").resolve("HQAZ.DAT"), WIDTH, HEIGHT);
    colosseum = new Colosseum(gameState, gameDir, exe, bgIdx);
    bigTableView = new BigTableView(world);
    final int viewX = gameState.getScreen().getViewX();
    final int viewY = gameState.getScreen().getViewY();
    originX = clampOrigin(viewX);
    originY = clampOrigin(viewY);
    followWorldType();
    ui = new Ui(gameDir, exe, palette);
    fullPanel = new FullScreenPanel(ui, game, overviewMap);
    scenario = new ScenarioEditor(gameState);
  }

  /**
   * The mouse and keyboard handling the screen asks for the mouse, the tool and the pointer.
   */
  public void useInput(ScreenInput screenInput) {
    input = screenInput;
  }

  static int clampOrigin(int value) {
    return Math.max(0, Math.min(N - VIEW_CELLS, value));
  }

  /**
   * Pictures and palette of the world type 0xB386 (after a new level), or of the graphics set given with --style.
   */
  public void followWorldType() {
    final int worldType = fixedStyle >= 0 ? fixedStyle : gameState.getLevel().getWorldType() % GameTables.WORLD_TYPES;
    if (worldType == style) {
      return;
    }
    style = worldType;
    final Path dataDir = gameDir.resolve("DATA");
    gameData = new GameData(gameDir, worldType);
    palette = Formats.loadHPalette(dataDir.resolve("HQAZ0" + worldType + ".PAL"));
    background = Picture.fromIndexed(bgIdx, 640, 400, palette);
    if (ui != null) {
      ui.setPalette(palette);
    }
    icons.clear();
    for (final Formats.Indexed sprite :
        Formats.loadHSprites(dataDir.resolve("EMSICONS.DAT"), dataDir.resolve("EMSICONS.TAB"))) {
      icons.add(
          sprite.pixels() == null
              ? null
              : Picture.fromIndexed(sprite.pixels(), sprite.width(), sprite.height(), palette));
    }
    pointers.clear();
    for (final Formats.Indexed sprite :
        Formats.loadHPointers(dataDir.resolve("HPOINTER.DAT"), dataDir.resolve("HPOINTER.TAB"))) {
      pointers.add(
          sprite.pixels() == null
              ? null
              : Picture.fromIndexed(sprite.pixels(), sprite.width(), sprite.height(), palette));
    }
    overviewMap.redraw();
    if (highRes != null) {
      registerHighRes(worldType);
    }
  }

  /**
   * Hi-res pictures from now on (null: none).
   */
  void setHighRes(HighRes value) {
    highRes = value;
    style = -1;
    followWorldType();
    ui.setHighRes(value);
  }

  /**
   * The names of the hi-res versions of the world type's pictures.
   */
  private void registerHighRes(int worldType) {
    final String world = worldType + "_" + HighRes.getWorlds()[worldType];
    highRes.register(background, "screens/game_background_" + world + "_640x400.png");
    for (int index = 0; index < gameData.getBlocks().size(); index++) {
      highRes.register(gameData.getBlocks().get(index), String.format("blocks_%s/block_%04d.png", world, index));
    }
    for (int index = 0; index < gameData.getSprites().size(); index++) {
      highRes.register(gameData.getSprites().get(index), String.format("sprites_%s/spr_%04d.png", world, index));
    }
    // colour 6 is that of world type 0: the hi-res pictures of the user interface have its colours, pictures with
    // colour 6 keep the original elsewhere
    final boolean hiResUiOk = Colour.rgbOf(palette[6]) == Colour.rgbOf(Colour.of(140, 132, 0));
    if (ui != null) {
      ui.setHiResOk(hiResUiOk);
    }
    final List<Formats.Indexed> iconSprites =
        Formats.loadHSprites(
            gameDir.resolve("DATA").resolve("EMSICONS.DAT"), gameDir.resolve("DATA").resolve("EMSICONS.TAB"));
    for (int index = 0; index < icons.size(); index++) {
      if (hiResUiOk || !isUsingColour6(iconSprites.get(index))) {
        highRes.register(icons.get(index), String.format("icons_panel/icons_%04d.png", index));
      }
    }
    final List<Formats.Indexed> pointerSprites =
        Formats.loadHPointers(
            gameDir.resolve("DATA").resolve("HPOINTER.DAT"), gameDir.resolve("DATA").resolve("HPOINTER.TAB"));
    for (int index = 0; index < pointers.size(); index++) {
      if (hiResUiOk || !isUsingColour6(pointerSprites.get(index))) {
        highRes.register(pointers.get(index), String.format("pointers/ptr_%04d.png", index));
      }
    }
  }

  /**
   * Does the picture use colour 6? (its hi-res version has the colour of world type 0)
   */
  private static boolean isUsingColour6(Formats.Indexed sprite) {
    if (sprite == null || sprite.pixels() == null) {
      return false;
    }
    for (final byte value : sprite.pixels()) {
      if (value == 6) {
        return true;
      }
    }
    return false;
  }

  /**
   * The canvas of FULL SCREEN: with hi-res pictures fullScale times as large inside.
   */
  private Picture getFullSurface() {
    final HighRes shown = getShownHighRes();
    if (shown == null) {
      return screen;
    }
    if (hiFull == null
        || hiFull.getScale() != fullScale
        || hiFull.getWidth() != canvasWidth
        || hiFull.getHeight() != canvasHeight) {
      hiFull = new Picture(canvasWidth, canvasHeight, fullScale, shown, true);
    }
    return hiFull;
  }

  /**
   * The 640 x 400 surface of the normal layout: with hi-res pictures hiScale times as large inside.
   */
  private Picture getLowResSurface() {
    final HighRes shown = getShownHighRes();
    if (shown == null) {
      return original;
    }
    if (hiOriginal == null || hiOriginal.getScale() != hiScale) {
      hiOriginal = new Picture(WIDTH, HEIGHT, hiScale, shown, true);
    }
    return hiOriginal;
  }

  int getHumanDeity() {
    final int deity = gameState.getScreen().getHumanDeity();
    return deity == 0 ? 1 : deity;
  }

  /**
   * The drawing surface of the game screen: 640 x 400, or bigger with VIEW LARGE / MAXIMUM.
   */
  void setCanvas(int width, int height) {
    if (width != canvasWidth || height != canvasHeight) {
      canvasWidth = width;
      canvasHeight = height;
      screen = width == WIDTH && height == HEIGHT ? original : new Picture(width, height);
    }
  }

  private boolean isBigCanvas() {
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
    return bigTableView.getTable(canvasWidth, canvasHeight, style, background.getPixels());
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
      return ViewRender.getViewCells(originX, originY, viewSize);
    }
    if (isFullScreen()) {
      return getFullCells();
    }
    final BigTable table = getBigTable();
    if (table != null) { // the bigger table: all its cells
      final TableOrigin origin = getTableOrigin(table);
      return ViewRender.getViewCells(origin.cellX(), origin.cellY(), table.getLandCells());
    }
    return ViewRender.getViewCells(originX, originY, VIEW_CELLS);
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
    if (isFullScreen()) {
      return drawFullScreen();
    }
    final BigTable table = getBigTable();
    final Picture target =
        table == null
            ? getLowResSurface()
            : bigTableView.getLowResSurface(table, original, getShownHighRes(), fullScale);
    target.copy(background, 0, 0, 0, 0, WIDTH, HEIGHT);
    // (01BA:28EA) the earth walls in front of the close-up (on the bigger table: at its corners)
    final int[][] walls =
        table != null
            ? new int[0][]
            : new int[][] {{originX, originY + 8, 256, 128}, {originX + 8, originY + 8, 384, 512}};
    for (final int[] wall : walls) {
      final int rows = 16 * world.getPointHeight(wall[0], wall[1]) - 1;
      if (rows > 0) {
        final int top = 64 - rows;
        target.copy(background, wall[3], 205 + top, wall[2], 270 + top, 128, rows);
      }
    }
    // the effects of the chosen element (0xB366 = 2 x group): 5 icons from (54, 304)
    final Player player = getHumanPlayer();
    final int group = gameState.getScreen().getSelectedElement();
    for (int iconIndex = 0; iconIndex < 5; iconIndex++) {
      final int slot = 6 * group + iconIndex;
      final int icon = player.isEffectGiven(slot) ? iconOfSlot[slot] : 1;
      blitIcon(target, icon, 54 + 32 * iconIndex, 304 + 16 * iconIndex);
    }
    // (01BA:6450) the chosen element and the deity's behaviour, lit
    blitIcon(target, 32 + group, 2 * (43 + 16 * group), 2 * (137 + 8 * group));
    final int[] lit = // icon, x, y
        switch (player.getBehaviour()) {
          case GO_TO_MAGNET -> new int[] {38, 207, 189};
          case SETTLE -> new int[] {39, 223, 181};
          case FIGHT -> new int[] {40, 239, 173};
          case JOIN -> new int[] {41, 255, 165};
          case NONE -> null;
        };
    if (lit != null) {
      blitIcon(target, lit[0], 2 * lit[1], 2 * lit[2]);
    }
    if (table == null) {
      drawView(target);
    }
    overviewMap.draw(target, OverviewMap.NORMAL_X, OverviewMap.NORMAL_Y, palette);
    if (showViewOutline) {
      drawViewOutline(target, table);
    }
    // (01BA:1A7A) the cross on the map at cell (x0 + 3, y0 + 3)
    final int crossX = originX + 3;
    final int crossY = originY + 3;
    if (gameData.isDrawable(79)) {
      target.blit(gameData.getSprites().get(79), 2 * (4 + 64 + crossX - crossY), 2 * (4 + (crossX + crossY) / 2));
    }
    drawCrowd(target, table);
    paintRequester = null;
    if (gameState.getProgress().isPaintMode()) {
      if (table == null) {
        paintRequester = drawPaint(target, WIDTH); // (01BA:577E) the paint palette instead of the figure
      }
    } else {
      colosseum.drawFigure(target, gameData);
    }
    drawGauges(target, player);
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
    final HighRes shown = getShownHighRes();
    if (shown != null) {
      final Picture canvas =
          bigTableView.composeFine(table, lowRes, background, shown, fullScale, canvasWidth, canvasHeight);
      canvas.continueFrame(frameDrawing); // the rest in bands or on the graphics card
      paintRequester = null;
      if (gameState.getProgress().isPaintMode()) {
        paintRequester = drawPaint(canvas.view(BigTableView.getFrameFineness(table, fullScale)), table.getWidth());
      }
      return drawBigTableRest(table, canvas);
    }
    final Picture frame = bigTableView.composeFrame(table, lowRes, background);
    paintRequester = null;
    if (gameState.getProgress().isPaintMode()) {
      paintRequester = drawPaint(frame, table.getWidth()); // (the palette over the colosseum, at the right edge)
    }
    BigTableView.scaleFrame(table, frame, screen, canvasWidth);
    screen.continueFrame(frameDrawing); // the rest in bands or on the graphics card
    return drawBigTableRest(table, screen);
  }

  /**
   * The bigger table after its frame: earth walls, land, point mark, pointer.
   */
  private Picture drawBigTableRest(BigTable table, Picture canvas) {
    final TableOrigin origin = getTableOrigin(table);
    bigTableView.drawWalls(table, origin, canvas, background);
    beginGlow();
    final CloseUp view = new CloseUp(originX, originY, origin.anchorX(), origin.anchorY());
    for (final CellPoint cell : getViewCells()) { // the land
      if (0 <= cell.x() && cell.x() < N && 0 <= cell.y() && cell.y() < N) {
        drawCell(canvas, view.getPlace(cell.x(), cell.y()));
      }
    }
    applyGlow(canvas);
    drawPointers(canvas);
    return canvas;
  }

  private void drawCell(Picture target, CellPlace place) {
    drawCell(target, place, place);
  }

  /**
   * One cell of a close-up: its block and, at a place of their own, the settlement part and the objects.
   */
  private void drawCell(Picture target, CellPlace place, CellPlace objectPlace) {
    final Cell cell = gameState.getLandMap().getCell(place.y() * N + place.x());
    final int blockX = place.getBlockX();
    final int blockY = place.getBlockY(cell.getLevel());
    final int iconIndex = ViewRender.getDisplayBlock(cell, place, waterStep);
    if (iconIndex < gameData.getBlocks().size()) {
      target.blit(gameData.getBlocks().get(iconIndex), blockX, blockY);
    }
    final List<ViewRender.Glow> glow = bloomOn ? new ArrayList<>() : null;
    final ViewRender.Extras extras = new ViewRender.Extras(glow, getGlowHome(), smoothShift, flagPhase);
    final List<ViewRender.Draw> draws = new CellObjects(gameData, gameState, objectPlace, null, extras).findDraws();
    for (final ViewRender.Draw draw : draws) {
      ViewRender.drawPart(target, gameData.getSprites().get(draw.sprite()), draw);
    }
    if (bloomOn) { // the glowing parts of the cell: a lava-crater tile, the glowing objects
      if (iconIndex < gameData.getBlocks().size()
          && TileFlag.LAVA_CRATER.isIn(gameData.getTileClassBits(cell.getTile()))) {
        bloom.addGlowingPart("lava", gameData.getBlocks().get(iconIndex), blockX, blockY, -1);
      }
      for (final ViewRender.Glow part : glow) {
        bloom.addGlowingPart(
            part.kind(),
            gameData.getSprites().get(part.draw().sprite()),
            part.draw().x(),
            part.draw().y(),
            part.draw().visibleRows());
      }
    }
  }

  private void drawPointers(Picture target) {
    if (showPointer) {
      drawPointCursor(target);
      if (game.getResult() == null && input.isActive()) {
        drawPointer(target); // (on the other screens and the result requester: their own pointer)
      }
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
    final CloseUp view = new CloseUp(originX, originY, getFullAnchorX(), getFullAnchorY());
    final CloseUp objectView = view.raise(2);
    beginGlow();
    for (final CellPoint cell : getViewCells()) {
      if (0 <= cell.x() && cell.x() < N && 0 <= cell.y() && cell.y() < N) {
        drawCell(target, view.getPlace(cell.x(), cell.y()), objectView.getPlace(cell.x(), cell.y()));
      }
    }
    applyGlow(target);
    updateViewFlags();
    // on a bigger canvas the panel is drawn on its own picture and scaled by a whole factor, so it does
    // not shrink on big screens; behind it black (its gaps), below it the land
    final int panelScale = getPanelScale();
    if (isBigCanvas()) {
      target.fill(Colour.BLACK, 0, 0, 64 * panelScale, 400 * panelScale);
    }
    final Picture panel =
        panelScale == 1
            ? target
            : target.isHighRes() ? target.view(target.getScale() * panelScale) : new Picture(96, 400);
    if (panel != target && !panel.isHighRes()) {
      panel.fill(Colour.BLACK, 0, 0, 64, 400);
    }
    fullPanel.draw(panel, gameData, palette, getHumanDeity(), getHumanPlayer(), originX, originY, input.getTool());
    if (panel != target && !panel.isHighRes()) { // (the cross on the map may reach a little beyond the panel)
      final int[] targetPixels = target.getPixelsToChange();
      for (int y = 0; y < 400 * panelScale && y < canvasHeight; y++) {
        for (int x = 0; x < 96 * panelScale && x < canvasWidth; x++) {
          final int pixel = panel.getPixels()[(y / panelScale) * 96 + x / panelScale];
          if (pixel != 0) {
            targetPixels[y * canvasWidth + x] = pixel;
          }
        }
      }
    }
    // the original has no colosseum here and so no paint palette (bug list point 68); correction 68
    // draws it at its usual place (the top right corner)
    paintRequester = null;
    if (gameState.getProgress().isPaintMode() && pop2.logic.Fixes.isActive(68)) {
      paintRequester = drawPaint(target, canvasWidth);
    }
    drawPointers(target);
    return target;
  }

  /**
   * A palette moved so that it ends at x = right (a bigger canvas): same text, other column.
   */
  private static Requester alignRight(Requester requester, int right) {
    return right == WIDTH ? requester : requester.atRight(right);
  }

  /**
   * (125C:08CA) The palette of the paint mode at column 17, line 0: the tools BLUE MAN, RED MAN, TREE, ROCK (mark on
   * while 0xB340 = 2, 4, 6, 8), the mana of both deities (arrows: +/- 8000), LANDSCAPE and NEW MAP; with correction 67
   * also the scenario editor's rows: entry n of the list at 0x4FDA (tick, command, x, y; "DONE" = already executed,
   * before the list index 0xB33A).
   */
  private Requester drawPaint(Picture target, int right) {
    final PaintTool tool = gameState.getScreen().getPaintTool();
    final boolean[] toggles = new boolean[PaintTool.values().length];
    for (int index = 0; index < toggles.length; index++) {
      toggles[index] = tool == PaintTool.values()[index];
    }
    if (!pop2.logic.Fixes.isActive(67)) {
      final Requester requester = alignRight(ui.getRequester("paint"), right);
      ui.drawRequester(target, requester, Ui.Values.NONE.withToggles(toggles));
      return requester;
    }
    final Requester requester = alignRight(ui.getRequester("paint_scen"), right);
    final ScenarioEvent event = scenario.getEvent();
    final int[] values = {event.getTick(), event.getCommandCode(), event.getX(), event.getY()};
    final ScenarioEditor.Field field = scenario.getField();
    final String[] inputs = new String[values.length];
    for (int index = 0; index < values.length; index++) {
      inputs[index] = field != null && field.ordinal() == index ? scenario.getText() : String.valueOf(values[index]);
    }
    final int focus = field != null ? field.ordinal() : -1;
    final boolean done = scenario.isDone();
    ui.drawRequester(
        target,
        requester,
        Ui.Values.NONE
            .withToggles(toggles)
            .withFields(scenario.getEntry() + (done ? " DONE" : ""))
            .withInputs(focus, inputs));
    return requester;
  }

  /**
   * The spectators in the colosseum, composed in colour numbers over the background.
   */
  private void drawCrowd(Picture target, BigTable table) {
    int mouseX = input.getMouseX();
    int mouseY = input.getMouseY();
    if (table != null) { // (the mouse over the bigger picture -> 640 x 400)
      final ScreenPoint point = getShownScreenPoint(table, 2 * mouseX, 2 * mouseY);
      mouseX = point != null ? point.x() / 2 : 0;
      mouseY = point != null ? point.y() / 2 : 0;
    }
    colosseum.drawCrowd(target, palette, mouseX, mouseY);
  }

  /**
   * (01BA:18AE) The mark of the point under the mouse: the cross (EMSSPR 0x1DA = picture 79) at lo-res (0xB374 & 0x1F0
   * - 3, 0xB376 + 1) and 4 pixels of colour 5 at the corners of the cell whose top corner is the point (table 2A47:0E0D
   * by the tile's shape: the four corners in turn). On the front edges (point 8 or more beyond the close-up's origin)
   * only 2 or 1 of them.
   */
  private void drawPointCursor(Picture target) {
    final PickedPoint point = pickPoint(input.getMouseX(), input.getMouseY());
    if (point == null || point.screenY() == 0) {
      return;
    }
    final int pointX = point.x();
    final int pointY = point.y();
    final int screenY = point.screenY();
    int x = CROSS_GRID * Math.floorMod(Math.floorDiv(point.screenX(), CROSS_GRID), CROSS_COLUMNS);
    int edgeX = VIEW_CELLS;
    int edgeY = VIEW_CELLS;
    int referenceX = originX;
    int referenceY = originY;
    if (isBigCanvas()) {
      // a bigger canvas: the original columns would wrap beyond lo-res x 511; the cross sits on the left edge
      // of the column of points instead; the front edge is the map's edge
      final int columns = getFullAnchorX() / 2 + 16;
      x = columns + 16 * Math.floorDiv(point.screenX() - columns, 16);
      edgeX = N - originX;
      edgeY = N - originY;
    }
    final BigTable table = isNormalLayout() ? getBigTable() : null;
    if (table != null) {
      // the bigger table: the columns of points start at A - 16 S as in the original
      final int firstColumn = (table.getScale() * table.getVertexX()) / 2 - 16 * table.getLandCells();
      x = firstColumn + 16 * Math.floorDiv(point.screenX() - firstColumn, 16);
      final TableOrigin origin = getTableOrigin(table);
      referenceX = origin.cellX();
      referenceY = origin.cellY();
      edgeX = table.getLandCells();
      edgeY = table.getLandCells();
    }
    if (gameData.isDrawable(79)) {
      target.blit(gameData.getSprites().get(79), 2 * (x - 3), 2 * (screenY + 1));
    }
    final int tile = gameState.getLandMap().getCellAtPoint(pointX, pointY).getTile();
    final int[] cornerMarks = game.getObjectSimulation().getGameTables().getRecords(Table.CORNER_MARKS)[tile % 16];
    // (the original walks the byte offsets 0, 4, 8, 12 packed in 0x0C080400, on the front edges 0x400, 0xC00 or 0)
    final boolean frontY = pointY - referenceY >= edgeY;
    final boolean frontX = pointX - referenceX >= edgeX;
    final int[] corners =
        frontX ? frontY ? CORNERS_FRONT_BOTH : CORNERS_FRONT_X : frontY ? CORNERS_FRONT_Y : CORNERS_ALL;
    final int cornerY = screenY + 3;
    for (final int corner : corners) {
      int markX = x + cornerMarks[2 * corner];
      final int markY = cornerY + cornerMarks[2 * corner + 1];
      if (markX >= canvasWidth / 2) {
        markX = canvasWidth / 2 - 1;
      }
      if (0 <= markX && 0 <= markY && markY < canvasHeight / 2) {
        target.fill(palette[5], 2 * markX, 2 * markY, 2, 2);
      }
    }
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
              gameData, paintTool.getSequence(), new LogicPoint(input.getMouseX(), input.getMouseY()))) {
        target.blit(gameData.getSprites().get(draw.sprite()), draw.x(), draw.y());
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
    return game.getResult() == null && pointer < pointers.size() ? pointers.get(pointer) : null;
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
    return pointers.size() > 1 ? pointers.get(1) : null;
  }

  /**
   * The 16 colours of the world type shown.
   */
  int[] getPalette() {
    return palette;
  }

  Path getGameDir() {
    return gameDir;
  }

  private void blitIcon(Picture target, int icon, int x, int y) {
    if (icon >= 0 && icon < icons.size() && icons.get(icon) != null) {
      target.blit(icons.get(icon), x, y);
    }
  }

  /**
   * A square close-up of size x size cells, with the bloom.
   */
  private void drawCells(Picture target, int size, CloseUp view) {
    beginGlow();
    for (final CellPoint cell : ViewRender.getViewCells(originX, originY, size)) {
      drawCell(target, view.getPlace(cell.x(), cell.y()));
    }
    applyGlow(target);
  }

  private void drawView(Picture target) {
    drawCells(target, VIEW_CELLS, new CloseUp(originX, originY, VIEW_ANCHOR_X, VIEW_ANCHOR_Y));
  }

  // -- bloom and smooth movement (extensions) ----------------------------------------------------------

  /**
   * The bloom (null: not with --original / --no-bloom), switched on (BLOOM), its clock in seconds (the lava's pulse);
   * smooth movement: the screen offsets of the moving records (null: none) and the flags' picture by the clock (null:
   * by the tick).
   */
  private final pop2.gfx.Bloom bloom = new pop2.gfx.Bloom();

  private boolean bloomOn;
  private java.util.function.DoubleSupplier bloomClock = () -> System.nanoTime() / 1e9;
  private java.util.Map<GameObject, PixelOffset> smoothShift;
  private Integer flagPhase;

  private void beginGlow() {
    if (bloomOn) {
      bloom.beginPicture(gameState.getProgress().getShortTick());
    }
  }

  private void applyGlow(Picture target) {
    if (bloomOn) {
      bloom.applyGlow(target, bloomClock.getAsDouble());
    }
  }

  /**
   * The deity whose settlements glow softly: the human.
   */
  private int getGlowHome() {
    final int human = gameState.getScreen().getHumanDeity();
    return human != 0 ? human : 1;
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
      cellX = originX;
      cellY = originY;
      cells = VIEW_CELLS;
    } else {
      final TableOrigin origin = getTableOrigin(table);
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

  private int getColour(int number) {
    return number < palette.length ? palette[number] : Colour.BLACK;
  }

  private void drawGauges(Picture target, Player player) {
    final int human = getHumanDeity();
    final long mana = player.getMana();
    for (int iconIndex = 0; iconIndex < gauges.size(); iconIndex++) {
      if (!player.isEffectGiven(iconIndex)) {
        continue;
      }
      final long cost = iconIndex != 0 ? game.getEffects().calculateCost(gameState, human, iconIndex) : 0;
      final long rows = FullScreenPanel.getGaugeMarks(mana, cost);
      final int[] gauge = gauges.get(iconIndex);
      for (int mark = 0; mark < rows; mark++) {
        target.fill(getColour(gauge[GAUGE_COLOUR]), 2 * gauge[GAUGE_X], 2 * (gauge[GAUGE_Y] - mark), 2, 2);
      }
    }
  }

  /**
   * What the close-up shows, ORed into the deities' land rules (where the human may change the land).
   */
  void updateViewFlags() {
    final int[] flags = ViewRender.getViewLandFlags(gameData, gameState, getViewCells());
    for (int deity = 1; deity <= 2; deity++) {
      gameState.getPlayer(deity).addLandRule(flags[deity]);
    }
  }

  // -- input ------------------------------------------------------------------------
  /**
   * (01BA:1DE9) The corner point under the mouse (lo-res), as the original finds it: the column of points from the
   * mouse x, then from its front point backwards the first point whose screen y (with its height) lies above the mouse.
   * Null when the mouse is not over the land.
   */
  PickedPoint pickPoint(int mouseX, int mouseY) {
    final int layoutSize = getLayout();
    if (!isNormalLayout() && isBigCanvas()) {
      return picker.pickBig(
          mouseX, mouseY, getPanelScale(), getFullAnchorX(), getFullAnchorY(), canvasHeight, originX, originY);
    }
    final BigTable table = isNormalLayout() ? getBigTable() : null;
    if (table != null) {
      return pickBigTable(table, mouseX, mouseY);
    }
    // (A, B the anchors 01BA:1799 / 179B: 0xC0 / 0x48 normal, 0xB0 / -0x58 FULL SCREEN; S = 0xB33C)
    final boolean normalLayout = layoutSize == ScreenLayout.NORMAL.getCode();
    final int columnAnchor = normalLayout ? PointPicker.NORMAL_COLUMN_ANCHOR : PointPicker.FULL_COLUMN_ANCHOR;
    final int rowAnchor = normalLayout ? PointPicker.NORMAL_ROW_ANCHOR : PointPicker.FULL_ROW_ANCHOR;
    return picker.pickColumn(
        mouseX,
        mouseY,
        layoutSize,
        columnAnchor,
        rowAnchor,
        originX - (layoutSize / 2 - 4),
        originY - (layoutSize / 2 - 4),
        !normalLayout);
  }

  /**
   * The point under the mouse on the bigger table: the original's rule with the anchors of the bigger table (A = lo-res
   * x of its back corner, B = its y + 5 + 4, S = its cells); none over the panels and islands.
   */
  private PickedPoint pickBigTable(BigTable table, int mouseX, int mouseY) {
    if (getShownScreenPoint(table, 2 * mouseX, 2 * mouseY) != null) {
      return null;
    }
    final TableOrigin origin = getTableOrigin(table);
    return picker.pickColumn(
        mouseX,
        mouseY,
        table.getLandCells(),
        (table.getScale() * table.getVertexX()) / 2,
        (table.getScale() * table.getVertexY()) / 2 + 9,
        origin.cellX(),
        origin.cellY(),
        false);
  }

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

  GameData getGameData() {
    return gameData;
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
    gameState.getScreen().setView(originX + (viewSize - VIEW_CELLS) / 2, originY + (viewSize - VIEW_CELLS) / 2);
    if (!developerView) {
      input.beforeTick(); // cloud, held left button (not in the developer view)
    }
    if (tickRunner == null) {
      animateMagnets(); // (changes the game for the magnets in view only: not in a two-player game)
    }
    gameState.getScreen().tick();
    // all cells seen request their sounds (as drawn before the tick)
    viewSounds =
        collectSounds
            ? ViewRequests.collectRequests(
                gameState,
                gameData,
                developerView ? null : getViewCells(),
                !isFullScreen() && !gameState.getProgress().isPaintMode())
            : List.of();
    // the state before the tick, for the problem reports (after the screen's own changes)
    beforeTick = captureBefore ? gameState.toSavedGame() : null;
    if (tickRunner == null) {
      game.tick(false);
    } else {
      tickRunner.run(); // (two-player game: the session computes the tick, perhaps after going back)
    }
    world.updateHeightsFromCells(0, 0, N, N); // effects change cells directly
    for (final Command request : game.takePaintRequests()) {
      if (request == Command.LANDSCAPE) {
        nextWorldType();
      } else {
        newMapRequests++; // (command 106: App builds the new map)
      }
    }
  }

  /**
   * Two-player game: computes the tick instead of Game.tick (null: Game.tick).
   */
  private Runnable tickRunner;

  void setTickRunner(Runnable runner) {
    tickRunner = runner;
  }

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

  // -- the developer view (Tab): a bigger close-up on the whole window ------------------------

  /**
   * Cells of the developer view's close-up (--view-size, 8 in the original's layout) and its anchor in the window.
   */
  private int viewSize = VIEW_CELLS;

  /**
   * The close-up's corner moved to cell (x, y), kept on the map.
   */
  void moveViewTo(int x, int y) {
    final int limit = Position.MAP_CELLS - viewSize;
    originX = Math.max(0, Math.min(limit, x));
    originY = Math.max(0, Math.min(limit, y));
  }

  private boolean developerView;

  private int developerAnchorX;
  private int developerAnchorY;

  /**
   * The developer view: black, the close-up of viewSize x viewSize cells (with the bloom), the overview map at (10, 10)
   * with the view's outline; the texts come from the App.
   */
  void drawDeveloper(Picture target) {
    target.fill(Colour.BLACK);
    drawCells(target, viewSize, new CloseUp(originX, originY, developerAnchorX, developerAnchorY));
    overviewMap.draw(target, DEVELOPER_MAP_X, DEVELOPER_MAP_Y, palette);
    final int[][] corners = {
      {originX, originY},
      {originX + viewSize, originY},
      {originX + viewSize, originY + viewSize},
      {originX, originY + viewSize}
    };
    for (int index = 0; index < 4; index++) {
      final int[] from = corners[index];
      final int[] to = corners[(index + 1) % 4];
      drawLine(
          target,
          Colour.WHITE,
          10 + (64 + from[0] - from[1]) * 2,
          10 + Math.floorDiv(from[0] + from[1], 2) * 2,
          10 + (64 + to[0] - to[1]) * 2,
          10 + Math.floorDiv(to[0] + to[1], 2) * 2);
    }
  }

  /**
   * A line one point thick, both ends included: evenly spaced points along its longer direction.
   */
  static void drawLine(Picture target, int colour, int x1, int y1, int x2, int y2) {
    final int steps = Math.max(1, Math.max(Math.abs(x2 - x1), Math.abs(y2 - y1)));
    for (int step = 0; step <= steps; step++) {
      final double part = step / (double) steps;
      target.setPixel(x1 + (int) Math.round((x2 - x1) * part), y1 + (int) Math.round((y2 - y1) * part), colour);
    }
  }

  /**
   * Where corner point (px, py) of the developer view lies in the window.
   */
  private ScreenPoint getDeveloperPointPosition(int pointX, int pointY) {
    final int viewX = pointX - originX;
    final int viewY = pointY - originY;
    return new ScreenPoint(
        developerAnchorX + 32 + (viewX - viewY) * 32,
        developerAnchorY + 16 + (viewX + viewY) * 16 - 16 * world.getPointHeight(pointX, pointY));
  }

  /**
   * The corner point nearest to (x, y) in the developer view, within 40 points; null: none.
   */
  CellPoint pickDeveloperPoint(int x, int y) {
    CellPoint best = null;
    long bestDistance = Long.MAX_VALUE;
    for (int pointY = originY; pointY <= originY + viewSize; pointY++) {
      for (int pointX = originX; pointX <= originX + viewSize; pointX++) {
        final ScreenPoint point = getDeveloperPointPosition(pointX, pointY);
        final long distance = (long) (point.x() - x) * (point.x() - x) + (long) (point.y() - y) * (point.y() - y);
        if (distance < bestDistance) {
          best = new CellPoint(pointX, pointY);
          bestDistance = distance;
        }
      }
    }
    return bestDistance < 40 * 40 ? best : null;
  }

  /**
   * (command 106) NEW MAP asked for in the last ticks.
   */
  private int newMapRequests;

  /**
   * (01BA:52C7, command 122) The next world type: 0xB386 + 1, after 3 back to 0; pictures and land rules follow.
   */
  private void nextWorldType() {
    final int worldType = game.nextWorldType();
    followWorldType();
    message = Text.format("msg.landscape", worldType);
  }

  /**
   * (01BA:0C4B) The papal magnet turns while it is drawn: each frame of the close-up moves its sequence pointer +0x0A
   * on by one entry; an entry whose first word is 0 or negative jumps back by that many bytes. Before that the pointer
   * is put back into the deity's range.
   */
  void animateMagnets() {
    final byte[] sequences = gameData.getSequences();
    for (final CellPoint cell : getViewCells()) {
      final int x = cell.x();
      final int y = cell.y();
      if (!(0 <= x && x < N && 0 <= y && y < N)) {
        continue;
      }
      GameObject object = gameState.getLandMap().getCell(y * N + x).getFirstObject();
      for (int guard = 0; object.isExisting() && guard < 64; guard++) {
        if (object.isKind(ObjectKind.PAPAL_MAGNET)) {
          int sequencePointer = object.getAnimation();
          final boolean deityOne = object.getOwner() == 1;
          final int first = deityOne ? Sequence.PAPAL_MAGNET_1 : Sequence.PAPAL_MAGNET_2;
          final int end = deityOne ? Sequence.PAPAL_MAGNET_2 : Sequence.PAPAL_MAGNET_2_END;
          if (Math.floorMod(sequencePointer, SEQUENCE_ENTRY_SIZE) != 0
              || !(first <= sequencePointer && sequencePointer < end)) {
            sequencePointer = first;
          }
          sequencePointer += 4;
          if (sequencePointer + 2 <= sequences.length) {
            final int entry = Bits.signedWordBigEndian(sequences, sequencePointer);
            if (entry <= 0) {
              sequencePointer = Bits.unsignedWord(sequencePointer + entry);
            }
          }
          object.setAnimation(sequencePointer);
        }
        object = object.getNextInCell();
      }
    }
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

  /**
   * The hi-res pictures to draw with; null when there are none or they are switched off.
   */
  private HighRes getShownHighRes() {
    return highResShown ? highRes : null;
  }

  void setHighResShown(boolean shown) {
    highResShown = shown;
  }

  void setHiScale(int hiScale) {
    this.hiScale = hiScale;
  }

  void setFullScale(int fullScale) {
    this.fullScale = fullScale;
  }

  public int getOriginX() {
    return originX;
  }

  public void setOriginX(int originX) {
    this.originX = originX;
  }

  public int getOriginY() {
    return originY;
  }

  public void setOriginY(int originY) {
    this.originY = originY;
  }

  public int getWaterStep() {
    return waterStep;
  }

  public void setWaterStep(int waterStep) {
    this.waterStep = waterStep;
  }

  public String getMessage() {
    return message;
  }

  void setMessage(String message) {
    this.message = message;
  }

  public void setShowPointer(boolean showPointer) {
    this.showPointer = showPointer;
  }

  void setShowViewOutline(boolean showViewOutline) {
    this.showViewOutline = showViewOutline;
  }

  public void setSystemPointer(boolean systemPointer) {
    this.systemPointer = systemPointer;
  }

  Ui getUi() {
    return ui;
  }

  Requester getPaintRequester() {
    return paintRequester;
  }

  ScenarioEditor getScenario() {
    return scenario;
  }

  void setBloomOn(boolean bloomOn) {
    this.bloomOn = bloomOn;
  }

  /**
   * How the pictures of this frame are drawn (noted for the graphics card, in bands, or at once).
   */
  private pop2.gfx.FrameDrawing frameDrawing = pop2.gfx.FrameDrawing.DIRECT;

  void setFrameDrawing(pop2.gfx.FrameDrawing frameDrawing) {
    this.frameDrawing = frameDrawing;
  }

  public void setBloomClock(java.util.function.DoubleSupplier bloomClock) {
    this.bloomClock = bloomClock;
  }

  void setSmoothShift(java.util.Map<GameObject, PixelOffset> smoothShift) {
    this.smoothShift = smoothShift;
  }

  void setFlagPhase(Integer flagPhase) {
    this.flagPhase = flagPhase;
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

  int getViewSize() {
    return viewSize;
  }

  void setViewSize(int viewSize) {
    this.viewSize = viewSize;
  }

  boolean isDeveloperView() {
    return developerView;
  }

  void setDeveloperView(boolean developerView) {
    this.developerView = developerView;
  }

  int getDeveloperAnchorX() {
    return developerAnchorX;
  }

  void setDeveloperAnchorX(int developerAnchorX) {
    this.developerAnchorX = developerAnchorX;
  }

  int getDeveloperAnchorY() {
    return developerAnchorY;
  }

  void setDeveloperAnchorY(int developerAnchorY) {
    this.developerAnchorY = developerAnchorY;
  }

  int getNewMapRequests() {
    return newMapRequests;
  }

  void setNewMapRequests(int newMapRequests) {
    this.newMapRequests = newMapRequests;
  }
}
