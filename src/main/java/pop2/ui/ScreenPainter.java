package pop2.ui;

import java.nio.file.Path;
import java.util.List;
import java.util.function.DoubleSupplier;
import pop2.gfx.Colour;
import pop2.gfx.Formats;
import pop2.gfx.HighRes;
import pop2.gfx.Picture;
import pop2.gfx.Scaling;
import pop2.logic.Bits;
import pop2.logic.Fixes;

/**
 * Has the screen shown drawn: the game, a requester over it or one of the original's screens, and the pointer on top.
 */
final class ScreenPainter {

  /**
   * The original's screen: 640 x 400.
   */
  private static final SurfaceSize ORIGINAL_SIZE = new SurfaceSize(OriginalScreen.WIDTH, OriginalScreen.HEIGHT);

  private final GameScreen screen;
  private final Controls controls;
  private final DeveloperView developer;
  private final Pages pages;
  private final Settings settings;
  private final Display display;
  private final GraphicsMode graphics;
  private final Ui ui;
  private final Picture menuPointer;
  private Picture picture = new Picture(OriginalScreen.WIDTH, OriginalScreen.HEIGHT);
  private Picture base;
  private Picture overlay;

  /**
   * The requester drawn last (null: none).
   */
  private Requester shown;

  /**
   * The requesters for a window that shows them itself, when it does.
   */
  private final MenuSheet menuSheet;

  private final MenuSheet paletteSheet;
  private boolean sheetsShown;

  /**
   * The same for the progress picture after a won level (null: not shown by the window).
   */
  private Judgement judgement;

  private boolean judgementShown;

  /**
   * SMOOTH: figures glide from their positions before the last tick; how far time has gone towards the next one.
   */
  private final SmoothMovement smoothMovement;

  private double smoothAlpha = 1.0;

  /**
   * SMOOTH: the flags move by the clock (seconds).
   */
  private DoubleSupplier flagClock = () -> System.nanoTime() / 1e9;

  ScreenPainter(
      GameScreen screen,
      Controls controls,
      DeveloperView developer,
      Pages pages,
      Settings settings,
      Display display,
      GraphicsMode graphics) {
    this.screen = screen;
    this.controls = controls;
    this.developer = developer;
    this.pages = pages;
    this.settings = settings;
    this.display = display;
    this.graphics = graphics;
    ui = screen.getUi();
    menuSheet = ui.createSheet();
    paletteSheet = ui.createSheet();
    smoothMovement = new SmoothMovement(screen);
    menuPointer = loadMenuPointer(screen.getGameDir().resolve("DATA"));
  }

  private static Picture loadMenuPointer(Path dataDir) {
    final List<Formats.Indexed> lowResPointers =
        Formats.loadMSprites(dataDir.resolve("MPOINTER.DAT"), dataDir.resolve("MPOINTER.TAB"));
    final int[] titlePalette = Formats.loadPalette(dataDir.resolve("MTITLE.PAL"));
    final Formats.Indexed arrow = lowResPointers.size() > 1 ? lowResPointers.get(1) : null;
    return arrow == null || arrow.pixels() == null ? null : doubleSize(arrow, titlePalette);
  }

  private static Picture doubleSize(Formats.Indexed sprite, int[] palette) {
    final int width = 2 * sprite.width();
    final int height = 2 * sprite.height();
    final int[] pixels = new int[width * height];
    for (int y = 0; y < height; y++) {
      for (int x = 0; x < width; x++) {
        final int number = Bits.unsignedByte(sprite.pixels()[(y / 2) * sprite.width() + x / 2]);
        pixels[y * width + x] = number == 255 ? 0 : palette[number];
      }
    }
    return new Picture(width, height, pixels);
  }

  /**
   * The current screen at 640 x 400: the game (with the result requester on top at the end of a level), a requester
   * over the game, or one of the original's screens; the pointer on top.
   */
  void draw(ScreenMode mode) {
    final int overlayScale = display.getHiResScale(OriginalScreen.WIDTH, OriginalScreen.HEIGHT);
    final HighRes highRes = display.getHighRes();
    if (highRes != null && (!picture.isHighRes() || picture.getScale() != overlayScale)) {
      // the 640 x 400 screens with hi-res pictures: as large inside as they appear
      picture = new Picture(OriginalScreen.WIDTH, OriginalScreen.HEIGHT, overlayScale, highRes, false);
    }
    base = null;
    overlay = picture;
    menuSheet.clear();
    paletteSheet.clear();
    judgement = null;
    ui.setSheet(sheetsShown && graphics.isPaintedLookWanted() ? menuSheet : null);
    ui.setPaintedSigns(ui.isOnSheet());
    drawScreens(mode, highRes);
    ui.setSheet(null);
    if (!menuSheet.getItems().isEmpty() || judgement != null) {
      overlay = null;
    }
  }

  private void drawScreens(ScreenMode mode, HighRes highRes) {
    picture.beginFrame(graphics.getFrameDrawing());
    screen.setFrameDrawing(graphics.getFrameDrawing());
    switch (mode) {
      case GAME, RESULT -> {
        base = drawGame();
        if (mode == ScreenMode.GAME) {
          overlay = null;
          return;
        }
        picture.fill(0);
        shown = pages.result().draw(picture);
        drawPointer(screen.getArrowPointer());
        return;
      }
      case OPTIONS, GAMEREQ, FILES, GAMEHELP, CHEATS, FIXES, NETWORK, NETWORK_MESSAGE -> {
        if (!(mode == ScreenMode.FILES && pages.files().isFromMenu() || mode == ScreenMode.NETWORK)) {
          // (LOAD GAME and TWO PLAYER GAME from the menu: black behind them)
          base = drawGame();
        }
        picture.fill(0);
        drawRequesterScreen(mode);
        drawPointer(screen.getArrowPointer());
        return;
      }
      default -> {}
    }
    picture.fill(Colour.BLACK);
    switch (mode) {
      case MENU -> {
        shown = null;
        prepareLandIn3d();
        pages.mainMenu().draw(picture);
        drawPointer(menuPointer);
      }
      case BATTLE -> {
        shown = pages.battle().draw(picture);
        drawPointer(screen.getArrowPointer());
      }
      case DEITY -> {
        shown = pages.deity().draw(picture);
        if (pages.diskError().isOpen() && Fixes.isActive(64)) {
          pages.diskError().draw(picture); // (else hidden behind the screen)
        }
        drawPointer(screen.getArrowPointer());
      }
      case PROGRESS -> {
        shown = null;
        if (judgementShown && graphics.isPaintedLookWanted()) {
          judgement = pages.progress().getJudgement(highRes);
          return;
        }
        pages.progress().draw(picture, highRes);
        drawPointer(menuPointer);
      }
      default -> {}
    }
  }

  /**
   * The land is to be drawn in 3D. The developer view keeps the original's blocks, whose cells can be told apart.
   */
  private boolean isLandIn3d() {
    return graphics.isLand3dWanted() && !screen.getMapView().isDeveloperView();
  }

  /**
   * The engine takes seconds to get ready, and it does so only with scenes of a game: so it gets them before one is
   * shown.
   */
  private void prepareLandIn3d() {
    if (isLandIn3d() && !graphics.getLandEngine().isReady()) {
      screen.getPainter().setEngine(graphics.getLandEngine());
      screen.getPainter().setLook(settings.getLandLook());
      screen.getPainter().prepareEngine();
    }
  }

  /**
   * The game screen on its canvas (640 x 400, or bigger with VIEW LARGE / MAXIMUM).
   */
  private Picture drawGame() {
    final SurfaceSize size = getCanvasSize();
    screen.setCanvas(size.width(), size.height());
    screen.setHiScale(display.getHiResScale(OriginalScreen.WIDTH, OriginalScreen.HEIGHT));
    screen.getPainter().setBloomOn(settings.isBloomOn());
    screen.getPainter().setEngine(isLandIn3d() ? graphics.getLandEngine() : null);
    screen.getPainter().setLook(settings.getLandLook());
    controls.setDragMode(settings.isDragLandOn() && graphics.isLand3dWanted());
    screen
        .getPainter()
        .setSmoothShift(settings.isSmooth() && smoothAlpha < 1.0 ? smoothMovement.getShifts(smoothAlpha) : null);
    screen
        .getPainter()
        .setFlagPhase(settings.isSmooth() ? (Integer) (int) ((long) (flagClock.getAsDouble() * 8) % 2) : null);
    screen.setFullScale(display.getHiResScale(size.width(), size.height()));
    if (screen.getMapView().isDeveloperView()) {
      return developer.draw(display.getWidth(), display.getHeight());
    }
    final boolean onSheets = ui.isOnSheet();
    ui.setSheet(onSheets ? paletteSheet : null);
    final Picture drawn = screen.draw();
    ui.setSheet(onSheets ? menuSheet : null);
    return drawn;
  }

  private void drawPointer(Picture pointer) {
    if (pointer != null && !settings.isSystemPointer()) {
      picture.blit(pointer, 2 * controls.getMouseX(), 2 * controls.getMouseY());
    }
  }

  private void drawRequesterScreen(ScreenMode mode) {
    switch (mode) {
      case OPTIONS -> shown = pages.options().draw(picture);
      case GAMEHELP -> shown = pages.help().draw(picture);
      case CHEATS -> {
        shown = pages.cheats().draw(picture);
        pages.cheats().drawIcons(picture, shown);
      }
      case FIXES -> {
        shown = pages.fixes().draw(picture);
        pages.fixes().drawDescription(picture, shown);
      }
      case NETWORK -> shown = pages.network().draw(picture);
      case NETWORK_MESSAGE -> {
        shown = pages.networkMessage().draw(picture);
      }
      case GAMEREQ -> {
        shown = pages.gameRequester().draw(picture);
      }
      case FILES -> {
        if (pages.diskError().isOpen() && !Fixes.isActive(64)) {
          pages.diskError().draw(picture); // (bug list point 64: behind)
        }
        shown = pages.files().draw(picture);
        if (pages.diskError().isOpen() && Fixes.isActive(64)) {
          pages.diskError().draw(picture);
        }
      }
      default -> {}
    }
  }

  /**
   * After draw(): the game screen on its canvas (null: black), and the 640 x 400 screen over it (requesters, menus,
   * their pointer; transparent where the game shows; null on the game screen).
   */
  Picture getBase() {
    return base;
  }

  Picture getOverlay() {
    return overlay;
  }

  /**
   * After draw(): the requesters that the window has to show itself over everything else (empty: none).
   */
  MenuSheet getMenuSheet() {
    return menuSheet;
  }

  /**
   * The same for the palette of the paint mode, which lies on the game screen; its places are points of that.
   */
  MenuSheet getPaletteSheet() {
    return paletteSheet;
  }

  /**
   * After draw(): the progress picture that the window has to show itself (null: none).
   */
  Judgement getJudgement() {
    return judgement;
  }

  /**
   * A requester of the menu is shown by the window, with nothing of the game behind it.
   */
  boolean isMenuPagePainted() {
    return base == null && !menuSheet.getItems().isEmpty();
  }

  /**
   * The pointer of the screen shown (for the system's mouse pointer).
   */
  Picture getPointerPicture(ScreenMode mode) {
    return switch (mode) {
      case GAME -> screen.getPointerPicture();
      case MENU, PROGRESS -> menuPointer;
      default -> screen.getArrowPointer();
    };
  }

  /**
   * For tests: the requester's description area to leave out of a pixel comparison, or null.
   */
  ScreenArea getSystemTextArea(ScreenMode mode) {
    if (mode != ScreenMode.FIXES || shown == null) {
      return null;
    }
    return new ScreenArea(shown.getCellX(2), shown.getCellY(18), Requester.CELL * (shown.getWidth() - 4), 48);
  }

  /**
   * A picture of the game in the given size, for the window: its hi-res version, or enlarged point by point.
   */
  int[] getScaledPixels(Picture shownPicture, int width, int height) {
    final HighRes highRes = display.getHighRes();
    final int[] hiResPixels = highRes != null ? highRes.getScaled(shownPicture, width, height) : null;
    return hiResPixels != null
        ? hiResPixels
        : Scaling.scalePointwise(
            shownPicture.getPixels(), shownPicture.getWidth(), shownPicture.getHeight(), width, height);
  }

  /**
   * The drawing surface of the game screen: 640 x 400, or with VIEW LARGE / MAXIMUM half the screen / the screen (never
   * smaller than 640 x 400).
   */
  SurfaceSize getCanvasSize() {
    if (screen.getMapView().isDeveloperView()) {
      return ORIGINAL_SIZE;
    }
    return display.getCanvasSize(settings.getViewMode());
  }

  /**
   * The surface the mouse points into: the game's canvas while the game screen itself is shown, else 640 x 400.
   */
  SurfaceSize getMouseSurfaceSize(ScreenMode mode) {
    if (mode == ScreenMode.GAME && screen.getMapView().isDeveloperView()) {
      return display.getSize(); // (the developer view: window points)
    }
    return mode == ScreenMode.GAME ? getCanvasSize() : ORIGINAL_SIZE;
  }

  /**
   * Hi-res pictures from now on (null: none).
   */
  void setHighRes(HighRes value) {
    display.setHighRes(value);
    screen.setHighRes(value);
    if (value != null && menuPointer != null) {
      value.register(menuPointer, "lowres/pointers_lo/mpointer_01.png"); // (the lo-res arrow, doubled)
    }
  }

  Requester getShown() {
    return shown;
  }

  void setSheetsShown(boolean sheetsShown) {
    this.sheetsShown = sheetsShown;
  }

  void setJudgementShown(boolean judgementShown) {
    this.judgementShown = judgementShown;
  }

  /**
   * Before a tick: the position of every figure, effect and papal magnet.
   */
  void takeSmoothSnapshot() {
    if (settings.isSmooth()) {
      smoothMovement.takeSnapshot();
    }
  }

  void setSmoothAlpha(double smoothAlpha) {
    this.smoothAlpha = smoothAlpha;
  }

  void setFlagClock(DoubleSupplier flagClock) {
    this.flagClock = flagClock;
  }
}
