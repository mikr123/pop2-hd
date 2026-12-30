package pop2.fx;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import pop2.gfx.HighRes;
import pop2.install.OriginalFiles;
import pop2.logic.Deity;
import pop2.logic.Game;
import pop2.logic.GameSetup;
import pop2.logic.LevelBuilder;
import pop2.logic.Position;
import pop2.logic.ScreenLayout;
import pop2.logic.ScreenState;
import pop2.net.NetSession;
import pop2.text.Text;
import pop2.ui.App;
import pop2.ui.GameScreen;

/**
 * Builds the program from the command line, still without its window: the game (a save game, a level, a deity or the
 * main menu), PROTO.CFG, hi-res pictures and sound.
 */
final class AppBuilder {

  private static final int SAVED_GAME_SIZE = 45998;

  /**
   * Cells of the original's close-up in each direction.
   */
  private static final int CLOSE_UP_CELLS = 8;

  private final StartOptions options;

  /**
   * No window (for --script): no hi-res pictures, no smooth movement, the sound's clock in ticks, no problem reports.
   */
  private final boolean headless;

  private final Path gameDir;

  /**
   * Like the original the program starts with the main menu, unless a save game, a level, a deity or a custom game is
   * given.
   */
  private final boolean menu;

  private final boolean custom;
  private final String save;
  private Integer level;

  AppBuilder(StartOptions options, boolean headless) {
    this.options = options;
    this.headless = headless;
    gameDir = options.findGameDir();
    final boolean customGiven = options.isGiven("--custom");
    menu =
        options.getSave() == null && options.getLevel() == null && !isDeityGiven() && !customGiven
            || options.isGiven("--menu");
    save = menu ? null : options.getSave();
    custom = !menu && customGiven;
    // the menu starts with the plain deity (level 0) unless a deity is given
    level = menu && options.getLevel() == null && !isDeityGiven() ? Integer.valueOf(0) : options.getLevel();
  }

  App build() throws IOException {
    options.applyLanguage(gameDir, headless);
    options.applyFixes();
    final Game game = createGame();
    if (isDeityGiven()) {
      loadDeity(game);
    }
    if (save == null) {
      startLevel(game);
    }
    final GameScreen screen = new GameScreen(game, gameDir, options.getFixedStyle());
    final App app = new App(screen, options.isExtended(), menu);
    app.setSavePath(save != null ? save : getLevelPath());
    app.setLevelFromSave(save != null);
    app.setDeveloperCells(Math.max(CLOSE_UP_CELLS, Math.min(Position.MAP_CELLS, options.getViewSize())));
    applySettings(app);
    loadHighRes(app);
    initSound(app);
    chooseView(app);
    app.setWriteProblems(!headless);
    app.setLanguageEntry(!headless); // (DEUTSCH / ENGLISH in the game requester; the comparisons have none)
    app.setGpuAvailable(!headless); // (GPU ACCELERATED; the comparisons draw without it)
    app.setLandEngine(headless || options.isGiven("--no-3d") ? null : LandLayer.startEngine());
    app.setDrawingInBands(!headless); // (without it on all cores of the processor)
    app.startSound();
    return app;
  }

  // -- the game ------------------------------------------------------------------------------------------------------

  private Game createGame() throws IOException {
    if (save != null) {
      return GameSetup.build(gameDir, Files.readAllBytes(findSave()), true);
    }
    final Game game = GameSetup.build(gameDir, new byte[SAVED_GAME_SIZE], true);
    App.setProgramStartValues(game.getGameState());
    return game;
  }

  /**
   * The save game given: as it is, in the game folder or in POPSAVE.
   */
  private Path findSave() {
    final Path given = Path.of(save);
    if (given.isAbsolute() || Files.exists(given)) {
      return given;
    }
    final Path inGameDir = gameDir.resolve(save);
    return Files.exists(inGameDir) ? inGameDir : getSavedGames().resolve(save);
  }

  private Path getSavedGames() {
    return gameDir.resolve(OriginalFiles.SAVED_GAMES);
  }

  private boolean isDeityGiven() {
    return !options.getValue("--god").isEmpty() || !options.getValue("--code").isEmpty();
  }

  /**
   * --god FILE / --code CODE: the human deity. Without a level given the conquest goes on with that of the deity.
   */
  private void loadDeity(Game game) throws IOException {
    final Deity deity = new Deity(game.getGameState(), Files.readAllBytes(gameDir.resolve("POP2.EXE")));
    final String file = options.getValue("--god");
    final String code = options.getValue("--code");
    final boolean loaded =
        file.isEmpty()
            ? deity.enterCode(code)
            : deity.load(Path.of(file).isAbsolute() ? Path.of(file) : gameDir.resolve(file));
    if (!loaded) {
      final String given = file.isEmpty() ? code : file;
      if (!menu) {
        throw new StartFailure("deity not valid: " + given);
      }
      System.out.println("deity not valid (ignored): " + given);
    }
    if (level == null && save == null) {
      level = loaded ? deity.getConquestLevel() : 0;
    }
    System.out.println(deity.describe());
  }

  private void startLevel(Game game) throws IOException {
    if (level == null) {
      level = 0; // (a custom game without a conquest yet: the effects of the first record)
    }
    if (menu) {
      if (!isDeityGiven()) {
        game.getGameState().getLevel().setNumber(level);
      }
      return;
    }
    final byte[] conquest = Files.readAllBytes(gameDir.resolve("DATA").resolve("CONQUEST.DAT"));
    if (custom) {
      // the conquest level of the deity decides which effects both deities get
      game.getGameState().getLevel().setNumber(level);
      new LevelBuilder(game).buildCustom(conquest, 1);
    } else {
      new LevelBuilder(game).buildConquest(conquest, level, 1);
    }
  }

  private String getLevelPath() {
    final String name = custom ? "CUSTOM.GAM" : String.format(Locale.ROOT, "LEVEL%03d.GAM", level);
    return getSavedGames().resolve(name).toString();
  }

  // -- the program ---------------------------------------------------------------------------------------------------

  /**
   * What the options and POPSAVE/PROTO.CFG say about VIEW, BLOOM, SMOOTH, POINTER, PC SPEED, TOOLTIPS and the
   * corrections.
   */
  private void applySettings(App app) {
    final boolean extended = options.isExtended();
    // the original's pointer is drawn into the picture without a window
    final boolean systemPointer = !headless && !options.isGiven("--no-system-pointer");
    final boolean smoothAllowed = !headless && !options.isGiven("--no-smooth");
    app.getSettings().setSystemPointer(extended && systemPointer);
    app.getSettings().setSmooth(extended && smoothAllowed);
    app.getSettings().setBloomAvailable(extended && !options.isGiven("--no-bloom"));
    app.getSettings().setTooltipsAvailable(extended && !options.isGiven("--no-tooltips"));
    if (extended) {
      app.getSettings().setFile(StartOptions.getSettingsFile(gameDir));
      app.getSettings().load(!options.isFixesGiven(), systemPointer);
      if (!smoothAllowed) {
        app.getSettings().setSmooth(false);
      }
    }
    app.getScreen().setSystemPointer(app.getSettings().isSystemPointer());
    if (!headless) { // the frame rates the game requester offers
      app.getSettings().setScreenRate(FramePacing.findScreenRate());
    }
  }

  /**
   * Hi-res pictures from a folder highres (--highres DIR; not with --original / --no-highres).
   */
  private void loadHighRes(App app) {
    if (!options.isExtended() || headless || options.isGiven("--no-highres")) {
      return;
    }
    final Path folder = HighRes.findFolder(options.getValue("--highres"), gameDir);
    if (folder != null) {
      app.setHighRes(new HighRes(folder));
      System.out.println(Text.format("console.highRes", folder));
    }
  }

  /**
   * Sound: mixed (--sound-one-channel / --original: the original's one channel), remastered sounds from a folder
   * highres_sound (not with --original / --no-highres-sound), --soundlog, --nosound.
   */
  private void initSound(App app) {
    if (options.isGiven("--nosound")) {
      return;
    }
    final boolean remastered = options.isExtended() && !options.isGiven("--no-highres-sound");
    app.initSound(
        headless,
        options.isGiven("--sound-one-channel"),
        remastered ? findRemasterFolder() : null,
        options.isGiven("--soundlog") ? getSavedGames().resolve("SOUNDLOG.TXT") : null);
  }

  /**
   * The folder with remastered sounds: --highres-sound DIR, else a folder highres_sound in the working folder or the
   * game folder; null when there is none.
   */
  private Path findRemasterFolder() {
    final String given = options.getValue("--highres-sound");
    final Path[] candidates = {
      given.isEmpty() ? null : Path.of(given), Path.of("highres_sound"), gameDir.resolve("highres_sound")
    };
    for (final Path folder : candidates) {
      if (folder != null && Files.isDirectory(folder)) {
        return folder.toAbsolutePath();
      }
    }
    return null;
  }

  /**
   * A save game or a level given starts in the developer view, unless --original-screen; the main menu and the levels
   * started from it use the original's layout. Levels start in FULL SCREEN unless --colosseum (the original's normal
   * layout).
   */
  private void chooseView(App app) {
    final boolean developerStart = !menu && !options.isGiven("--original-screen");
    final ScreenState state = app.getGame().getGameState().getScreen();
    if (developerStart) {
      app.setDeveloperView(true);
    } else {
      app.getScreen().setOriginX(getStartCorner(state.getViewX(), app.getDeveloperCells()));
      app.getScreen().setOriginY(getStartCorner(state.getViewY(), app.getDeveloperCells()));
    }
    app.setStartFullScreen(!headless && !options.isGiven("--colosseum"));
    if (!menu && !developerStart && app.isStartFullScreen() && !state.isLayout(ScreenLayout.FULL_SCREEN)) {
      app.setFullScreen(true);
    }
  }

  /**
   * The corner of the 8 x 8 close-up from 0xB370 / 0xB372. It is first placed for the developer view's size and then
   * moved back: near the map's edge it lands up to (size - 8) / 2 cells further in.
   */
  private static int getStartCorner(int view, int developerCells) {
    final int offset = (developerCells - CLOSE_UP_CELLS) / 2;
    final int developerCorner = Math.max(0, Math.min(Position.MAP_CELLS - developerCells, view - offset));
    return Math.max(0, Math.min(Position.MAP_CELLS - CLOSE_UP_CELLS, developerCorner + offset));
  }

  /**
   * --host PORT offers a two-player game (--deity 2: play deity 2), --join ADDRESS[:PORT] joins one. Only when one of
   * them is given ({@link StartOptions#isNetworkGame}).
   */
  static void startNetworkGame(App app, StartOptions options) throws IOException {
    if (options.isGiven("--host")) {
      final String port = options.getValue("--host");
      app.offerNetworkGame(
          port.matches("\\d+") ? Integer.parseInt(port) : NetSession.DEFAULT_PORT,
          options.getValue("--deity").equals("2") ? 2 : 1);
    } else {
      final String address = options.getValue("--join");
      final int colon = address.lastIndexOf(':');
      app.joinNetworkGame(
          colon > 0
              ? new InetSocketAddress(address.substring(0, colon), Integer.parseInt(address.substring(colon + 1)))
              : new InetSocketAddress(address, NetSession.DEFAULT_PORT));
    }
  }
}
