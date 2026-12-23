package pop2.ui;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import java.util.List;
import pop2.gfx.Colour;
import pop2.gfx.Formats;
import pop2.gfx.FrameDrawing;
import pop2.gfx.Picture;
import pop2.logic.Bits;
import pop2.logic.Command;
import pop2.logic.Deity;
import pop2.logic.Fixes;
import pop2.logic.Game;
import pop2.logic.GameKind;
import pop2.logic.GameState;
import pop2.logic.LevelBuilder;
import pop2.logic.ObjectCounts;
import pop2.logic.ScreenLayout;
import pop2.logic.Sound;
import pop2.sound.SoundControl;
import pop2.text.Text;

/**
 * The program itself, without the window: knows which screen is shown, passes clicks and keys to it, runs the ticks of
 * the game and has everything drawn. The window (pop2.fx.GameWindow) only shows its pictures and passes on the input,
 * so the program can also run without a window.
 *
 * <p>The program around the game screen, without a window: main menu, battle screen with help / opponent / message,
 * deity screen, the game, the result, the game requester with ABOUT, GAME OPTIONS, LOAD / SAVE with DISK ERROR, the
 * help requester of an effect, the program's CHEATS and FIXES. Everything is drawn at 640 x 400; clicks come in 640 x
 * 400 coordinates.
 */
public final class App implements DeveloperHost, PageHost, NetworkGameHost, NetworkPageHost {

  /**
   * The original's screen: 640 x 400.
   */
  private static final SurfaceSize ORIGINAL_SIZE = new SurfaceSize(OriginalScreen.WIDTH, OriginalScreen.HEIGHT);

  private static final long START_RNG = 0x058028AFL;

  /**
   * Experience points to spend at program start.
   */
  private static final int START_POINTS = 5;

  /**
   * The end mark of the deity screen's name buffer.
   */

  /**
   * The requester for the end of a two-player game: the original's of LANDSCAPES ARE INCOMPATIBLE / RETURNING TO ONE
   * PLAYER, with the reason in its first line.
   */
  private static final String NETWORK_MESSAGE_TEMPLATE = "message";

  private final GameScreen screen;

  /**
   * Mouse, keys and tools of the game screen.
   */
  private final Controls controls;

  private final Game game;
  private final GameState gameState;
  private final Ui ui;
  private final Deity deity;
  private final Path gameDir;
  private Picture picture = new Picture(OriginalScreen.WIDTH, OriginalScreen.HEIGHT);
  private Picture base;
  private Picture overlay;
  private final Picture menuPointer;

  private ScreenMode mode;
  private boolean running;

  /**
   * The program's extensions (not with --original), among them the entries VIEW, SMOOTH, TOOLTIPS, FIXES and BLOOM of
   * the game requester.
   */
  private final boolean extensions;

  /**
   * The program's settings (PROTO.CFG).
   */
  private final Settings settings = new Settings();

  /**
   * The screen (full screen) or window the game is shown in.
   */
  private final Display display = new Display();

  /**
   * Levels start in FULL SCREEN (not with --colosseum).
   */
  private boolean startFullScreen;

  /**
   * A line for the window's status bar.
   */
  private String note = "";

  private byte[] conquest;
  private int level;
  private boolean custom;
  private Requester shown;

  /**
   * The two-player game over the network (null: none).
   */
  private NetworkGame networkGame;

  /**
   * The message of an ended two-player game (shown in mode NETWORK_MESSAGE).
   */
  private String networkMessage = "";

  // battle screen

  // game requester, options, cheats, fixes
  private boolean requesterRunning;
  private int gameHelp;

  /**
   * DISK ERROR shown (the DOS error code; -1: none).
   */
  private int diskError = -1;

  // SMOOTH: figures glide between two ticks (alpha: how far time has gone towards the next tick), flags
  // by the clock
  private double smoothAlpha = 1.0;
  private java.util.function.DoubleSupplier flagClock = () -> System.nanoTime() / 1e9;

  /**
   * SMOOTH: the positions before the last tick.
   */
  private final SmoothMovement smoothMovement;

  /**
   * The sound: its control, clock and log.
   */
  private final GameSound sound;

  /**
   * The developer view (Tab): its drawing, clicks and keys.
   */
  private final DeveloperView developer;

  /**
   * The LOAD / SAVE requester and the FIXES requester.
   */
  private final FilesPage files;

  private final FixesPage fixes;

  /**
   * The program's CHEATS requester.
   */
  private final CheatsPage cheats;

  /**
   * GAME OPTIONS.
   */
  private final OptionsPage options;

  /**
   * The deity screen (CREATE YOUR DEITY, F11).
   */
  private final DeityPage deityPage;

  /**
   * The battle screen (the conquest's next level).
   */
  private final BattlePage battle;

  /**
   * The game requester.
   */
  private final GameRequesterPage gameRequester;

  private final MainMenuPage mainMenu;

  /**
   * The window TWO PLAYER GAME.
   */
  private final NetworkPage networkPage;

  private final ResultPage result;
  private final ProgressPage progressPage;
  private final GameTooltips gameTooltips;
  private final ProblemReports problems;

  /**
   * What the headless script does on the screens.
   */
  private final ScriptCommands scriptCommands;

  public App(GameScreen screen, boolean extensions, boolean menu) throws IOException {
    this.screen = screen;
    controls = new Controls(screen);
    screen.useInput(controls);
    this.game = screen.getGame();
    this.gameState = screen.getGameState();
    this.gameDir = screen.getGameDir();
    this.extensions = extensions;
    sound = new GameSound(gameDir, gameState, extensions);
    developer = new DeveloperView(screen, gameDir, this);
    smoothMovement = new SmoothMovement(screen);
    final byte[] exe = Formats.readFile(gameDir.resolve("POP2.EXE"));
    ui = screen.getUi();
    files = new FilesPage(ui, gameDir, screen, this);
    fixes = new FixesPage(ui, this);
    cheats = new CheatsPage(ui, screen.getGameState(), this);
    options = new OptionsPage(ui, screen.getGameState(), extensions, this);
    deity = new Deity(gameState, exe);
    deityPage = new DeityPage(ui, deity, gameDir, this);
    battle = new BattlePage(ui, gameState, this);
    gameRequester = new GameRequesterPage(ui, game, settings, extensions, files, fixes, cheats, this);
    mainMenu = new MainMenuPage(ui, files, this);
    networkPage = new NetworkPage(ui, this);
    result = new ResultPage(ui, game);
    progressPage = new ProgressPage(game, ui, deity, gameDir, sound);
    gameTooltips = new GameTooltips(controls, game, ui.getTexts());
    problems = new ProblemReports(gameDir);
    scriptCommands = new ScriptCommands(screen, developer, progressPage, battle, options, deity);
    final List<Formats.Indexed> lowResPointers =
        Formats.loadMSprites(
            gameDir.resolve("DATA").resolve("MPOINTER.DAT"), gameDir.resolve("DATA").resolve("MPOINTER.TAB"));
    final int[] titlePalette = Formats.loadPalette(gameDir.resolve("DATA").resolve("MTITLE.PAL"));
    final Formats.Indexed arrow = lowResPointers.size() > 1 ? lowResPointers.get(1) : null;
    menuPointer = arrow == null || arrow.pixels() == null ? null : doubleSize(arrow, titlePalette);
    level = gameState.getLevel().getNumber();
    custom = gameState.getLevel().isKind(GameKind.CUSTOM);
    mode = menu ? ScreenMode.MENU : ScreenMode.GAME;
    updateMouseLimits();
    running = !menu && game.getResult() == null;
    setActive();
  }

  /**
   * (01BA:405A) The original's settings at program start: random generator, 5 experience points to spend, end mark of
   * the deity screen's name buffer.
   */
  public static void setProgramStartValues(GameState gameState) {
    gameState.getRandom().setState(START_RNG);
    gameState.getPlayer(1).setPoints(START_POINTS);
    gameState.markDeityNameEnd();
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

  private byte[] loadConquest() throws IOException {
    if (conquest == null) {
      conquest = Files.readAllBytes(gameDir.resolve("DATA").resolve("CONQUEST.DAT"));
    }
    return conquest;
  }

  private void setActive() {
    controls.setActive(mode == ScreenMode.GAME);
  }

  private void setMode(ScreenMode newMode) {
    mode = newMode;
    setActive();
    updateMouseLimits();
  }

  // -- the game ---------------------------------------------------------------------------------------------------

  /**
   * One game tick: nothing after the level's end; when the level ends the result requester opens.
   */
  @Override
  public void step() {
    updateMouseLimits();
    if (game.getResult() != null) {
      return;
    }
    sound.tick();
    screen.setCollectSounds(sound.isOn());
    // the state before the tick: written to POPSAVE when the tick fails or a figure stands outside the map
    // (for repeating it)
    screen.setCaptureBefore(problems.isEnabled());
    screen.setBeforeTick(null);
    try {
      screen.step();
    } catch (RuntimeException failure) {
      problems.reportCrash(screen.getBeforeTick(), failure);
      throw failure;
    }
    problems.reportOffMap(screen.getBeforeTick(), game.getObjectSimulation().getOffMapDebugNotes());
    while (screen.getNewMapRequests() > 0) {
      screen.setNewMapRequests(screen.getNewMapRequests() - 1);
      buildNewMap();
    }
    sound.frame(screen.getViewSounds());
    progressPage.recordLand();
    if (game.getResult() == null) { // the line after a tick (developer view and status line)
      final ObjectCounts counts = game.getObjectCounts();
      screen.setMessage(
          Text.format(
              "dev.tick",
              gameState.getProgress().getShortTick(),
              counts.houses(),
              counts.walkers(),
              counts.effects(),
              developer.getChosenEffectLabel(),
              developer.getDirection()));
    }
    if (game.getResult() != null) {
      running = false;
      setMode(ScreenMode.RESULT);
      sound.stopAll(); // the result screen: its own sound
      sound.play(game.getResult().loser() == 1 ? Sound.LEVEL_END : Sound.LEVEL_START);
      final Game.Result result = game.getResult(); // the line at the level's end
      screen.setMessage(
          Text.format(
                  "msg.levelEnd", Text.get(result.loser() != 1 ? "msg.good" : "msg.bad"), result.days(), result.score())
              + (result.nextLevel() != null ? Text.format("msg.levelEnd.next", result.nextLevel()) : ""));
    }
  }

  // -- sound ------------------------------------------------------------------------------------

  /**
   * Sound (see GameSound.init).
   */
  public void initSound(boolean headless, boolean oneChannel, Path remasterFolder, Path logFile) {
    sound.init(headless, oneChannel, remasterFolder, logFile);
  }

  /**
   * At program start into a level: its sound.
   */
  public void startSound() {
    if (mode == ScreenMode.GAME) {
      sound.play(Sound.LEVEL_START);
    }
  }

  /**
   * The events of the sound control so far (empty without sound).
   */
  public List<SoundControl.Entry> getSoundEvents() {
    return sound.getEvents();
  }

  /**
   * (01BA:525D -> 40C4, command 106) NEW MAP in a custom game: the level of the game kind anew, the random generator
   * not reset, the paint mode kept.
   */
  private void buildNewMap() {
    if (!custom) {
      return;
    }
    final boolean paintMode = gameState.getProgress().isPaintMode();
    game.clearQueues();
    try {
      new LevelBuilder(game).buildCustom(loadConquest(), 1);
    } catch (IOException failure) {
      note = failure.getMessage();
      return;
    }
    gameState.getProgress().setPaintMode(paintMode);
    initialiseAfterBuild();
    setFullScreen(screen.getLayout() == ScreenLayout.FULL_SCREEN.getCode()); // (the new level has the normal layout)
    screen.setMessage(Text.get("msg.newMap"));
  }

  /**
   * One frame of the program (30 per second): the held right button, the original's keys and the requests of the game
   * screen (globe, H + click).
   */
  public void runFrame() {
    updateMouseLimits();
    if (mode == ScreenMode.PROGRESS) {
      progressPage.frame();
    }
    if (!developerView) { // (the original's held right button and keys: not in the developer view)
      controls.repeatHeldRightButton();
    }
    if (mode == ScreenMode.GAME && !developerView) {
      switch (controls.handleOriginalKeys()) {
        case PAUSE -> {
          running = !running && game.getResult() == null;
          sound.stopAll(); // (1C0E:013D)
        }
        case QUIT_MAP -> quitMap();
        case FULL_SCREEN -> setFullScreen(screen.getLayout() != ScreenLayout.FULL_SCREEN.getCode());
        case GAME_REQUESTER -> openGameRequester();
        default -> {}
      }
    }
    takeScreenRequests();
  }

  private void takeScreenRequests() {
    final Controls.ScreenRequests requests = controls.takeScreenRequests();
    if (requests.isGameRequester()) {
      openGameRequester();
    }
    if (requests.helpSlot() >= 0) {
      gameHelp = requests.helpSlot();
      requesterRunning = running && game.getResult() == null;
      running = false;
      sound.stopAll(); // (125C:968B)
      setMode(ScreenMode.GAMEHELP);
    }
  }

  /**
   * A mouse button went down: 640 x 400 coordinates, button 1 left / 3 right. Returns false for QUIT TO DOS.
   */
  public boolean pressed(int x, int y, int button) {
    mouseMoved(x, y);
    if (mode == ScreenMode.GAME && controls.isScenarioEditing()) {
      controls.commitScenario(); // (a click ends the scenario field's input)
    }
    if (mode == ScreenMode.GAME && developerView) {
      developer.click(x, y, button); // (window points)
      return true;
    }
    if (mode == ScreenMode.GAME) {
      controls.pressed(controls.getMouseX(), controls.getMouseY(), button);
      takeScreenRequests();
      return true;
    }
    controls.pressed(controls.getMouseX(), controls.getMouseY(), button); // (held state only)
    return clickScreen(x, y, button);
  }

  public void released(int button) {
    controls.released(button);
    options.release();
  }

  /**
   * The mouse moved, in the coordinates of the surface it points into (getMouseSurfaceSize()); the original's mouse
   * handler limits it to that surface (lo-res).
   */
  public void mouseMoved(int x, int y) {
    updateMouseLimits();
    controls.mouseMoved(Math.floorDiv(x, 2), Math.floorDiv(y, 2));
  }

  private void updateMouseLimits() {
    final SurfaceSize canvasSize = getCanvasSize();
    // (the canvas follows VIEW and the screen's size at once)
    screen.setCanvas(canvasSize.width(), canvasSize.height());
    final SurfaceSize size = getMouseSurfaceSize();
    controls.setMouseLimitWidth(size.width() / 2);
    controls.setMouseLimitHeight(size.height() / 2);
  }

  /**
   * Dragging a slider of GAME OPTIONS.
   */
  public void dragged(int x, int y) {
    mouseMoved(x, y);
    if (mode == ScreenMode.OPTIONS) {
      options.drag(shown, x, y);
    }
  }

  /**
   * (0FE1:0072) The second layout of the game screen: 0xB33C = 0x18 (FULL SCREEN, EMSICON1 for the panel) or 8.
   * Switched off, the whole overview map is drawn anew (01BA:3E8A).
   */
  @Override
  public void setFullScreen(boolean on) {
    gameState.getScreen().setLayout(on ? ScreenLayout.FULL_SCREEN : ScreenLayout.NORMAL);
    sound.stopAll(); // (0FE1:0075)
    if (!on) {
      screen.redrawMap();
    }
  }

  @Override
  public void beginPlay() {
    progressPage.clearLandNotes();
    setMode(ScreenMode.GAME);
    running = true;
    controls.setTool(Command.RAISE);
    // the program starts a level in the FULL SCREEN layout (the original: the normal layout with the
    // colosseum); --colosseum keeps the original's choice
    if (startFullScreen && screen.getLayout() != ScreenLayout.FULL_SCREEN.getCode()) {
      setFullScreen(true);
    }
    sound.stopAll();
    sound.play(Sound.LEVEL_START);
  }

  void initialiseAfterBuild() {
    screen.followWorldType();
    screen.setOriginX(GameScreen.clampOrigin(gameState.getScreen().getViewX()));
    screen.setOriginY(GameScreen.clampOrigin(gameState.getScreen().getViewY()));
    screen.redrawMap();
    game.getWorld().updateHeightsFromCells(0, 0, 64, 64);
    ui.setPalette(screen.getPalette());
  }

  @Override
  public void startConquest() throws IOException {
    levelFromSave = false;
    level = gameState.getLevel().getNumber();
    custom = false;
    game.setResult(null);
    game.clearQueues();
    new LevelBuilder(game).buildConquest(loadConquest(), level, 1);
    initialiseAfterBuild();
    battle.reset();
    setMode(ScreenMode.BATTLE);
  }

  /**
   * After a conquest level: the next one is built (the deities keep their experience); after a custom game another
   * custom game. Returns the message.
   */
  public String nextLevel() throws IOException {
    sound.play(Sound.LEVEL_START);
    final Game.Result result = game.getResult();
    if (result != null && custom) {
      game.setResult(null);
      game.clearQueues();
      new LevelBuilder(game).buildCustom(loadConquest(), 1);
      viewAfterNextLevel();
      screen.setMessage(Text.get("msg.newCustom"));
      setMode(ScreenMode.GAME);
      return screen.getMessage();
    }
    if (result == null || result.nextLevel() == null) {
      screen.setMessage(Text.get("msg.noFinished"));
      return screen.getMessage();
    }
    level = result.nextLevel();
    game.setResult(null);
    game.clearQueues();
    new LevelBuilder(game).buildConquest(loadConquest(), level, 1);
    viewAfterNextLevel();
    screen.setMessage(Text.format("msg.level", level));
    setMode(ScreenMode.GAME);
    progressPage.clearLandNotes();
    return screen.getMessage();
  }

  /**
   * The world type's pictures and the close-up around 0xB370 / 0xB372 in its current size.
   */
  private void viewAfterNextLevel() {
    screen.followWorldType();
    final int offset = (screen.getViewSize() - 8) / 2;
    screen.moveViewTo(gameState.getScreen().getViewX() - offset, gameState.getScreen().getViewY() - offset);
    screen.redrawMap();
  }

  // -- two-player game over the network ---------------------------------------------------------------

  /**
   * Offers a two-player game on the UDP port: a custom game is built in which both deities are human; this computer
   * plays the deity. The game starts when the other computer has joined (the window TWO PLAYER GAME shows the wait).
   */
  @Override
  public void offerNetworkGame(int port, int deity) throws IOException {
    leaveNetworkGame();
    custom = true;
    game.setResult(null);
    game.clearQueues();
    NetworkGame.moveOwnProfileTo(gameState, deity);
    new LevelBuilder(game).buildCustom(loadConquest(), deity);
    NetworkGame.makeTwoPlayerLevel(gameState);
    initialiseAfterBuild();
    networkGame = NetworkGame.host(this, port, deity);
    running = false;
    networkPage.open("");
    setMode(ScreenMode.NETWORK);
  }

  /**
   * Joins the two-player game offered at the address.
   */
  @Override
  public void joinNetworkGame(java.net.InetSocketAddress hostAddress) {
    leaveNetworkGame();
    custom = true;
    networkGame = NetworkGame.join(this, hostAddress);
    running = false;
    networkPage.open("");
    setMode(ScreenMode.NETWORK);
  }

  /**
   * The window TWO PLAYER GAME (from the main menu).
   */
  @Override
  public void openNetworkPage() {
    networkPage.open("");
    setMode(ScreenMode.NETWORK);
  }

  @Override
  public void showNetworkFailure(String message) {
    networkPage.open(message);
    setMode(ScreenMode.NETWORK);
  }

  @Override
  public String getNetworkStatus() {
    return networkGame == null ? "" : networkGame.getStatusText();
  }

  /**
   * The level received from the other computer replaces this one: pictures, view and palette follow it.
   */
  @Override
  public void prepareReceivedLevel() {
    game.clearQueues();
    initialiseAfterBuild();
  }

  @Override
  public boolean isNetworkGame() {
    return networkGame != null;
  }

  /**
   * One picture of a two-player game (instead of the ticks of the game alone).
   */
  public void runNetworkFrame(double frameSeconds) {
    networkGame.frame(frameSeconds);
  }

  /**
   * The two-player game is over (NetworkGame has cleaned up).
   */
  @Override
  public void endNetworkGame() {
    networkGame = null;
    game.setMouse(controls::getMouseSum); // (the computer's help reads the mouse again)
  }

  @Override
  public void showNetworkMessage(String message) {
    networkMessage = message;
    running = false;
    sound.stopAll();
    setMode(ScreenMode.NETWORK_MESSAGE);
  }

  /**
   * OK on the message of the ended two-player game: the game goes on (against the computer).
   */
  private void closeNetworkMessage() {
    setMode(ScreenMode.GAME);
    running = game.getResult() == null;
  }

  @Override
  public void requestNetworkControl(pop2.logic.Control control) {
    if (networkGame != null) {
      networkGame.requestControl(control);
    }
  }

  @Override
  public void leaveNetworkGame() {
    if (networkGame != null) {
      networkGame.leave();
    }
  }

  @Override
  public void startCustom() throws IOException {
    custom = true;
    game.setResult(null);
    game.clearQueues();
    new LevelBuilder(game).buildCustom(loadConquest(), 1);
    initialiseAfterBuild();
    beginPlay();
  }

  @Override
  public boolean enterWorld(String name) throws IOException {
    if (name.isBlank()) {
      // (125C:1C3E) an empty name takes the register left by the caller as the level: 0
      gameState.getLevel().setNumber(0);
      startConquest();
      return true;
    }
    final int found = ui.getTexts().findWorld(name);
    if (found < 0) {
      return false;
    }
    gameState.getLevel().setNumber(found);
    startConquest();
    return true;
  }

  private void openGameRequester() {
    if (mode != ScreenMode.GAME) {
      return;
    }
    requesterRunning = running && game.getResult() == null;
    running = false;
    gameRequester.open(controls.isKeyHeld(Keyboard.KEY_SHIFT)); // Shift: the hidden CHEATS
    sound.stopAll(); // (125C:1D5D)
    setMode(ScreenMode.GAMEREQ);
  }

  @Override
  public void closeGameRequester() {
    if (files.takeFromMenu()) { // CANCEL of LOAD GAME in the menu
      setMode(ScreenMode.MENU);
      return;
    }
    setMode(ScreenMode.GAME);
    gameRequester.closeAbout();
    running = requesterRunning && game.getResult() == null;
  }

  @Override
  public void openDeity(ScreenMode back) {
    deityPage.open(back);
    setMode(ScreenMode.DEITY);
    running = false;
  }

  public void openOptions() {
    options.open(getHumanDeity(), running);
    running = false;
    setMode(ScreenMode.OPTIONS);
  }

  @Override
  public void openOptions(ScreenMode from) {
    openOptions();
    options.comeFrom(from, requesterRunning);
  }

  /**
   * The entry DEUTSCH / ENGLISH in the game requester (in the window; the comparisons have none).
   */
  public void setLanguageEntry(boolean languageEntry) {
    gameRequester.setLanguageEntry(languageEntry);
  }

  /**
   * The window can draw on the graphics card (GPU ACCELERATED; the comparisons draw here).
   */
  private boolean gpuAvailable;

  public void setGpuAvailable(boolean available) {
    gpuAvailable = available;
  }

  /**
   * The pictures of this frame are noted for the graphics card.
   */
  public boolean isGpuDrawing() {
    return gpuAvailable && settings.isGpuOn();
  }

  /**
   * Without the graphics card the pictures are noted and drawn in bands on all cores of the processor (the same points;
   * the window does so, the comparisons only with PARALLEL=1).
   */
  private boolean drawingInBands;

  public void setDrawingInBands(boolean inBands) {
    drawingInBands = inBands;
  }

  /**
   * How the pictures of this frame are drawn.
   */
  private FrameDrawing getFrameDrawing() {
    if (isGpuDrawing()) {
      return FrameDrawing.GPU;
    }
    return drawingInBands ? FrameDrawing.BANDS : FrameDrawing.DIRECT;
  }

  @Override
  public void quitMap() {
    leaveNetworkGame();
    running = false;
    gameRequester.closeAbout();
    sound.stopAll();
    setMode(ScreenMode.MENU);
  }

  @Override
  public void restartMap() throws IOException {
    gameState.getRandom().setState(gameState.getLevel().getSeed());
    gameRequester.closeAbout();
    sound.stopAll();
    if (custom) {
      game.setResult(null);
      game.clearQueues();
      new LevelBuilder(game).buildCustom(loadConquest(), 1);
      initialiseAfterBuild();
      beginPlay();
    } else {
      startConquest();
    }
  }

  private void confirmResult() {
    final Game.Result result = game.getResult();
    sound.stopAll();
    if (result != null && result.nextLevel() != null && result.humanWon()) {
      progressPage.start(result, level);
      setMode(ScreenMode.PROGRESS);
    } else {
      setMode(ScreenMode.MENU);
    }
  }

  /**
   * (01BA:52C7, command 122) The next world type.
   */
  @Override
  public void nextWorldType() {
    game.nextWorldType();
    screen.followWorldType();
    screen.redrawMap();
    ui.setPalette(screen.getPalette());
  }

  // -- clicks on the screens --------------------------------------------------------------------------------------

  /**
   * A click on one of the screens, 640 x 400 coordinates. Returns false for QUIT TO DOS.
   */
  private boolean clickScreen(int x, int y, int button) {
    note = "";
    try {
      if (diskError >= 0) {
        // (125C:2BE3) DISK ERROR waits for OK or Esc, even where it cannot be seen (bug list point 64)
        if (ui.getRequester("diskerr").getHotspot(x, y) != 0) {
          diskError = -1;
        }
        return true;
      }
      switch (mode) {
        case MENU -> {
          return mainMenu.click(x, y);
        }
        case BATTLE -> battle.click(shown, x, y);
        case RESULT -> {
          if (ResultPage.isOk(shown, x, y)) {
            confirmResult();
          }
        }
        case OPTIONS -> options.click(shown, x, y);
        case GAMEREQ -> gameRequester.click(x, y);
        case CHEATS -> cheats.click(x, y);
        case FIXES -> fixes.click(x, y);
        case NETWORK -> networkPage.click(x, y);
        case NETWORK_MESSAGE -> {
          if (ui.getRequester(NETWORK_MESSAGE_TEMPLATE).getHotspot(x, y) != 0) {
            closeNetworkMessage();
          }
        }
        case GAMEHELP -> {
          if (ui.getRequester("help").getHotspot(x, y) != 0) {
            closeGameRequester();
          }
        }
        case FILES -> files.click(x, y);
        case PROGRESS -> openDeity(ScreenMode.MENU);
        case DEITY -> deityPage.click(shown, x, y);
        default -> {}
      }
    } catch (IOException failure) {
      note = failure.getMessage();
    }
    return true;
  }

  /**
   * The DOS error code the original would get: 2 file not found, 3 path not found, 5 access denied, else 7.
   */
  private static int getDosError(IOException failure, Path path) {
    if (failure instanceof NoSuchFileException) {
      return Files.isDirectory(path.getParent()) ? 2 : 3;
    }
    if (failure instanceof NotDirectoryException) {
      return 3;
    }
    if (failure instanceof AccessDeniedException) {
      return 5;
    }
    return 7;
  }

  // -- LOAD / SAVE (125C:14C8) ------------------------------------------------------------------------------------

  /**
   * A save game into the running program: the data segment, then the side of the human (01BA:47EE with the same deity)
   * and the program's own state.
   */
  @Override
  public void loadGameData(byte[] data) {
    gameState.loadSavedGame(data);
    game.swapHumanSide(getHumanDeity());
    game.setResult(null);
    game.clearQueues();
    level = gameState.getLevel().getNumber();
    custom = gameState.getLevel().isKind(GameKind.CUSTOM);
    initialiseAfterBuild();
    requesterRunning = true;
  }

  // -- keys on the screens ----------------------------------------------------------------------------------------

  /**
   * Esc on the screens. Returns false when the program ends (Esc in the main menu).
   */
  public boolean escape() {
    if (mode == ScreenMode.GAME && controls.isScenarioEditing()) {
      controls.typeIntoScenario("ESCAPE", "");
      return true;
    }
    if (mode == ScreenMode.GAME || mode == ScreenMode.RESULT) {
      return true;
    }
    if (diskError >= 0) {
      diskError = -1; // (125C:2BE3: Esc closes DISK ERROR)
      return true;
    }
    switch (mode) {
      case MENU -> {
        return false;
      }
      case DEITY -> {
        deityPage.escape();
      }
      case FILES -> {
        if (files.isEditing()) {
          files.stopEditing();
        } else {
          closeGameRequester();
        }
      }
      case GAMEHELP -> closeGameRequester();
      case GAMEREQ -> {
        if (!gameRequester.escape()) {
          closeGameRequester(); // (125C:1E57: Esc closes it)
        }
      }
      case CHEATS, FIXES -> setMode(ScreenMode.GAMEREQ);
      case NETWORK_MESSAGE -> closeNetworkMessage();
      case NETWORK -> {
        if (networkPage.isTyping()) {
          networkPage.stopTyping();
        } else {
          leaveNetworkGame();
          setMode(ScreenMode.MENU);
        }
      }
      case OPTIONS -> {
        options.escape();
      }
      case BATTLE -> {
        if (!battle.escape()) {
          setMode(ScreenMode.MENU);
        }
      }
      default -> {}
    }
    return true;
  }

  /**
   * Typing on the screens: key "BACKSPACE", "ENTER" or "" with the typed text. Deity screen: the name (15 letters) or a
   * code (20 letters A-P); battle screen: a world name; options: a special code; load / save: a file name. Also N /
   * Enter on the result requester.
   */
  public void type(String key, String text) {
    try {
      typeOrFail(key, text);
    } catch (IOException failure) {
      note = failure.getMessage();
    }
  }

  private void typeOrFail(String key, String text) throws IOException {
    if (mode == ScreenMode.GAME && controls.isScenarioEditing()) {
      controls.typeIntoScenario(key, text); // the scenario editor's input is modal
      return;
    }
    final boolean backspace = key.equals("BACKSPACE");
    final boolean enter = key.equals("ENTER");
    final String upper = text.toUpperCase();
    final char typed = text.length() == 1 ? text.charAt(0) : 0;
    if (mode == ScreenMode.RESULT) {
      if (enter || upper.equals("N")) {
        confirmResult();
      }
      return;
    }
    if (mode == ScreenMode.BATTLE && battle.isTyping()) {
      battle.type(backspace, enter, typed, upper);
      return;
    }
    if (mode == ScreenMode.FILES && files.isEditing()) {
      files.type(backspace, enter, typed, upper);
      return;
    }
    if (mode == ScreenMode.OPTIONS && options.isTyping()) {
      options.type(backspace, enter, typed, upper);
      return;
    }
    if (mode == ScreenMode.DEITY && deityPage.isTyping()) {
      deityPage.type(backspace, enter, typed, upper);
    }
    if (mode == ScreenMode.NETWORK && networkPage.isTyping()) {
      networkPage.type(backspace, enter, typed, upper);
    }
  }

  // -- drawing ----------------------------------------------------------------------------------------------------

  /**
   * The current screen at 640 x 400: the game (with the result requester on top at the end of a level), a requester
   * over the game, or one of the original's screens; the pointer on top.
   */
  public void draw() {
    updateMouseLimits();
    final int overlayScale = display.getHiResScale(OriginalScreen.WIDTH, OriginalScreen.HEIGHT);
    final pop2.gfx.HighRes highRes = display.getHighRes();
    if (highRes != null && (!picture.isHighRes() || picture.getScale() != overlayScale)) {
      // the 640 x 400 screens with hi-res pictures: as large inside as they appear
      picture = new Picture(OriginalScreen.WIDTH, OriginalScreen.HEIGHT, overlayScale, highRes, false);
    }
    base = null;
    overlay = picture;
    picture.beginFrame(getFrameDrawing());
    screen.setFrameDrawing(getFrameDrawing());
    switch (mode) {
      case GAME, RESULT -> {
        base = drawGame();
        if (mode == ScreenMode.GAME) {
          overlay = null;
          return;
        }
        picture.fill(0);
        shown = result.draw(picture);
        drawPointer(screen.getArrowPointer());
        return;
      }
      case OPTIONS, GAMEREQ, FILES, GAMEHELP, CHEATS, FIXES, NETWORK, NETWORK_MESSAGE -> {
        if (!(mode == ScreenMode.FILES && files.isFromMenu() || mode == ScreenMode.NETWORK)) {
          // (LOAD GAME and TWO PLAYER GAME from the menu: black behind them)
          base = drawGame();
        }
        picture.fill(0);
        drawRequesterScreen();
        drawPointer(screen.getArrowPointer());
        return;
      }
      default -> {}
    }
    picture.fill(Colour.BLACK);
    switch (mode) {
      case MENU -> {
        shown = null;
        mainMenu.draw(picture);
        drawPointer(menuPointer);
      }
      case BATTLE -> {
        shown = battle.draw(picture);
        drawPointer(screen.getArrowPointer());
      }
      case DEITY -> {
        shown = deityPage.draw(picture);
        if (diskError >= 0 && Fixes.isActive(64)) {
          drawDiskError(); // (else hidden behind the screen)
        }
        drawPointer(screen.getArrowPointer());
      }
      case PROGRESS -> {
        shown = null;
        progressPage.draw(picture, highRes);
        drawPointer(menuPointer);
      }
      default -> {}
    }
  }

  /**
   * The game screen on its canvas (640 x 400, or bigger with VIEW LARGE / MAXIMUM).
   */
  private Picture drawGame() {
    final SurfaceSize size = getCanvasSize();
    screen.setCanvas(size.width(), size.height());
    screen.setHiScale(display.getHiResScale(OriginalScreen.WIDTH, OriginalScreen.HEIGHT));
    screen.setBloomOn(settings.isBloomOn());
    screen.setSmoothShift(settings.isSmooth() && smoothAlpha < 1.0 ? smoothMovement.getShifts(smoothAlpha) : null);
    screen.setFlagPhase(settings.isSmooth() ? (Integer) (int) ((long) (flagClock.getAsDouble() * 8) % 2) : null);
    screen.setFullScale(display.getHiResScale(size.width(), size.height()));
    if (developerView) {
      return developer.draw(display.getWidth(), display.getHeight());
    }
    return screen.draw();
  }

  /**
   * After draw(): the game screen on its canvas (null: black), and the 640 x 400 screen over it (requesters, menus,
   * their pointer; transparent where the game shows; null on the game screen).
   */
  public Picture getBase() {
    return base;
  }

  public Picture getOverlay() {
    return overlay;
  }

  /**
   * Before a tick: the position of every figure, effect and papal magnet.
   */
  @Override
  public void takeSmoothSnapshot() {
    if (settings.isSmooth()) {
      smoothMovement.takeSnapshot();
    }
  }

  /**
   * The lines of the tooltip for point (x, y) of the surface the mouse points into (getMouseSurfaceSize()); null: none.
   */
  public List<TooltipLine> getTooltipLines(int x, int y) {
    if (mode == ScreenMode.GAME && developerView) {
      return null;
    }
    if (mode == ScreenMode.GAME) {
      return gameTooltips.getLines(x, y, getHumanDeity());
    }
    if (mode == ScreenMode.MENU) {
      return mainMenu.getTooltipLines(x, y);
    }
    if (mode == ScreenMode.BATTLE) {
      return battle.getTooltipLines(shown, x, y);
    }
    if (mode == ScreenMode.CHEATS) {
      return cheats.getTooltipLines(x, y);
    }
    if ((mode != ScreenMode.GAMEREQ && mode != ScreenMode.OPTIONS) || shown == null || gameRequester.isAbout()) {
      return null;
    }
    final int row = Math.floorDiv(y - shown.getTop(), Requester.CELL);
    final int column = Math.floorDiv(x - shown.getLeft(), Requester.CELL);
    if (mode == ScreenMode.OPTIONS) {
      for (int slider = 0; slider < shown.getSliders().size(); slider++) {
        final Requester.GridSpan entry = shown.getSliders().get(slider);
        if (row == entry.row() && 0 < column && column <= entry.end()) {
          return Tooltips.getSliderLines(gameState, slider, options.getDeity(), settings.getTicksPerSecond());
        }
      }
    }
    final String label = Tooltips.getLabelAt(shown, row, column);
    return label == null ? null : Tooltips.getRequesterLines(mode == ScreenMode.OPTIONS, label);
  }

  // -- the developer view (Tab) --------------------------

  /**
   * The developer view instead of the original's layout, and its close-up's size (--view-size).
   */
  private boolean developerView;

  private int developerCells = 12;

  /**
   * Tab: the original's game screen or the developer view; the middle of the view stays.
   */
  public void setDeveloperView(boolean on) {
    if (on && networkGame != null) {
      setNote(Text.get("net.locked")); // (the developer view changes the land directly)
      return;
    }
    final int oldSize = screen.getViewSize();
    final int middleX = screen.getOriginX() + (oldSize - 8) / 2;
    final int middleY = screen.getOriginY() + (oldSize - 8) / 2;
    developerView = on;
    screen.setDeveloperView(on);
    screen.setViewSize(on ? developerCells : 8);
    screen.setDeveloperAnchorX((display.getWidth() - 64 * screen.getViewSize()) / 2 + (screen.getViewSize() - 1) * 32);
    screen.setDeveloperAnchorY(150);
    screen.moveViewTo(middleX - (screen.getViewSize() - 8) / 2, middleY - (screen.getViewSize() - 8) / 2);
    updateMouseLimits();
  }

  /**
   * Returns true when the key was used. name: the key's name (letters small, "F1".."F12", "LEFT", "RIGHT", "UP",
   * "DOWN", "PAGE_UP", "PAGE_DOWN", "ESCAPE", "SPACE"), alt: Alt held.
   */
  public boolean handleDeveloperKey(String name, boolean alt) {
    if (!developerView || mode != ScreenMode.GAME) {
      return false;
    }
    return developer.key(name, alt);
  }

  /**
   * (key O, the program's own) Markers on and off: circles on the records in the developer view, the outline of the
   * close-up on the overview map in the normal layout.
   */
  public void toggleMarkers() {
    developer.toggleMarkers();
  }

  // -- DeveloperHost: what the developer view asks of the program ---------------------------------------------------

  @Override
  public int getHumanDeity() {
    final int human = gameState.getScreen().getHumanDeity();
    return human != 0 ? human : 1;
  }

  @Override
  public void quitToMenu() {
    leaveNetworkGame();
    running = false;
    sound.stopAll();
    setMode(ScreenMode.MENU);
  }

  @Override
  public void togglePause() {
    running = !running && game.getResult() == null;
  }

  @Override
  public int changeSpeed(int step) {
    return settings.stepTicksPerSecond(step);
  }

  @Override
  public String getSavePath() {
    return problems.getSavePath();
  }

  // -- PageHost: what the requester pages ask of the program -----------------------------------------------------

  @Override
  public void setNote(String text) {
    note = text;
  }

  @Override
  public void showDiskError(IOException failure, Path path) {
    diskError = getDosError(failure, path);
  }

  @Override
  public void showScreen(ScreenMode newMode) {
    setMode(newMode);
  }

  @Override
  public void stopSounds() {
    sound.stopAll();
  }

  @Override
  public int getTicksPerSecond() {
    return settings.getTicksPerSecond();
  }

  @Override
  public void setTicksPerSecond(int value) {
    settings.setTicksPerSecond(value);
    saveSettings();
  }

  @Override
  public void returnToGame(boolean wasRunning) {
    setMode(ScreenMode.GAME);
    running = wasRunning && game.getResult() == null;
  }

  @Override
  public void openRules(int deity) {
    openOptions(ScreenMode.CHEATS);
    options.unlockRulesFor(deity);
  }

  // -- helpers of the headless script (pop2.tools.Script) ------------------------------------

  public ScriptCommands getScriptCommands() {
    return scriptCommands;
  }

  /**
   * The level for the script: "none" when the game came from a save game.
   */
  public String getLevelText() {
    return levelFromSave ? "none" : String.valueOf(level);
  }

  private boolean levelFromSave;

  @Override
  public int getLevel() {
    return level;
  }

  /**
   * Test aid: the level ends now, the deity `loser` lost.
   */
  public void finish(int loser) {
    game.setResult(game.createLevelResult(loser));
    running = false;
    setMode(ScreenMode.RESULT);
  }

  /**
   * Back to a screen without its side effects (the script's deityshot).
   */
  public void showMode(ScreenMode newMode) {
    setMode(newMode);
  }

  /**
   * Hi-res pictures: from now on (null: none).
   */
  public void setHighRes(pop2.gfx.HighRes value) {
    display.setHighRes(value);
    screen.setHighRes(value);
    if (value != null && menuPointer != null) {
      value.register(menuPointer, "lowres/pointers_lo/mpointer_01.png"); // (the lo-res arrow, doubled)
    }
    settings.setHighResAvailable(value != null);
    applyHighResSetting();
  }

  /**
   * Shows the hi-res pictures or not, as the switch HIGH RES says (PROTO.CFG HIGHRES).
   */
  @Override
  public void applyHighResSetting() {
    display.setHighResShown(settings.isHighResOn());
    screen.setHighResShown(settings.isHighResOn());
  }

  /**
   * Whether the pictures are drawn with the hi-res pictures (for the system's mouse pointer).
   */
  public boolean isHighResShown() {
    return settings.isHighResOn();
  }

  /**
   * The drawing surface of the game screen: 640 x 400, or with VIEW LARGE / MAXIMUM half the screen / the screen (never
   * smaller than 640 x 400).
   */
  private SurfaceSize getCanvasSize() {
    if (developerView) {
      return ORIGINAL_SIZE;
    }
    return display.getCanvasSize(settings.getViewMode());
  }

  /**
   * The surface the mouse points into: the game's canvas while the game screen itself is shown, else 640 x 400.
   */
  public SurfaceSize getMouseSurfaceSize() {
    if (mode == ScreenMode.GAME && developerView) {
      return display.getSize(); // (the developer view: window points)
    }
    return mode == ScreenMode.GAME ? getCanvasSize() : ORIGINAL_SIZE;
  }

  private void drawPointer(Picture pointer) {
    if (pointer != null && !settings.isSystemPointer()) {
      picture.blit(pointer, 2 * controls.getMouseX(), 2 * controls.getMouseY());
    }
  }

  /**
   * A picture in the given size for the system's mouse pointer: its hi-res version, or enlarged point by point.
   */
  public int[] getPointerPixels(Picture pointer, int width, int height) {
    final pop2.gfx.HighRes highRes = display.getHighRes();
    final int[] hiResPixels = highRes != null ? highRes.getScaled(pointer, width, height) : null;
    return hiResPixels != null
        ? hiResPixels
        : pop2.gfx.Scaling.scalePointwise(pointer.getPixels(), pointer.getWidth(), pointer.getHeight(), width, height);
  }

  /**
   * The pointer of the screen shown (for the system's mouse pointer).
   */
  public Picture getPointerPicture() {
    return switch (mode) {
      case GAME -> screen.getPointerPicture();
      case MENU, PROGRESS -> menuPointer;
      default -> screen.getArrowPointer();
    };
  }

  private void drawRequesterScreen() {
    switch (mode) {
      case OPTIONS -> shown = options.draw(picture);
      case GAMEHELP -> shown = ui.drawHelp(picture, gameHelp);
      case CHEATS -> {
        shown = cheats.draw(picture);
        cheats.drawIcons(picture, shown);
      }
      case FIXES -> {
        shown = fixes.draw(picture);
        fixes.drawDescription(picture, shown);
      }
      case NETWORK -> shown = networkPage.draw(picture);
      case NETWORK_MESSAGE -> {
        shown = ui.getRequester(NETWORK_MESSAGE_TEMPLATE);
        ui.drawRequester(picture, shown, Ui.Values.NONE.withFields(networkMessage));
      }
      case GAMEREQ -> {
        shown = gameRequester.draw(picture);
      }
      case FILES -> {
        if (diskError >= 0 && !Fixes.isActive(64)) {
          drawDiskError(); // (bug list point 64: behind)
        }
        shown = files.draw(picture);
        if (diskError >= 0 && Fixes.isActive(64)) {
          drawDiskError();
        }
      }
      default -> {}
    }
  }

  private void drawDiskError() {
    final Requester requester = ui.getRequester("diskerr");
    ui.drawRequester(picture, requester, Ui.Values.NONE.withFields(ui.getTexts().getDosError(diskError)));
  }

  /**
   * For tests: the requester's description area to leave out of a pixel comparison, or null.
   */
  public ScreenArea getSystemTextArea() {
    if (mode != ScreenMode.FIXES || shown == null) {
      return null;
    }
    return new ScreenArea(shown.getCellX(2), shown.getCellY(18), Requester.CELL * (shown.getWidth() - 4), 48);
  }

  /**
   * Problem reports in POPSAVE are written (not in a headless run).
   */
  public void setWriteProblems(boolean on) {
    problems.setEnabled(on);
  }

  /**
   * The save game's name for the problem reports and the developer view's NAME_EDIT.GAM.
   */
  public void setSavePath(String path) {
    problems.setSavePath(path);
  }

  // -- PROTO.CFG -------------------------------------------------------------------------------

  /**
   * POPSAVE/PROTO.CFG written anew; a failure is shown in the status line.
   */
  @Override
  public void saveSettings() {
    try {
      settings.save();
    } catch (IOException failure) {
      note = Text.format("note.cfg", failure.getMessage());
    }
  }

  @Override
  public GameScreen getScreen() {
    return screen;
  }

  public Controls getControls() {
    return controls;
  }

  @Override
  public Game getGame() {
    return game;
  }

  public ScreenMode getMode() {
    return mode;
  }

  public boolean isRunning() {
    return running;
  }

  public void setRunning(boolean running) {
    this.running = running;
  }

  public Settings getSettings() {
    return settings;
  }

  public Display getDisplay() {
    return display;
  }

  public boolean isStartFullScreen() {
    return startFullScreen;
  }

  public void setStartFullScreen(boolean startFullScreen) {
    this.startFullScreen = startFullScreen;
  }

  public String getNote() {
    return note;
  }

  @Override
  public void setSmoothAlpha(double smoothAlpha) {
    this.smoothAlpha = smoothAlpha;
  }

  public void setFlagClock(java.util.function.DoubleSupplier flagClock) {
    this.flagClock = flagClock;
  }

  public boolean isDeveloperView() {
    return developerView;
  }

  public int getDeveloperCells() {
    return developerCells;
  }

  public void setDeveloperCells(int developerCells) {
    this.developerCells = developerCells;
  }

  public void setLevelFromSave(boolean levelFromSave) {
    this.levelFromSave = levelFromSave;
  }
}
