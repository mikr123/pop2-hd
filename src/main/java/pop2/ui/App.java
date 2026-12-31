package pop2.ui;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.List;
import java.util.function.DoubleSupplier;
import pop2.gfx.Formats;
import pop2.gfx.HighRes;
import pop2.gfx.LandEngine;
import pop2.gfx.Picture;
import pop2.logic.Command;
import pop2.logic.Control;
import pop2.logic.Deity;
import pop2.logic.Game;
import pop2.logic.GameState;
import pop2.logic.ObjectCounts;
import pop2.logic.Position;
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
public final class App implements DeveloperHost, PageInputHost, NetworkGameHost {

  private static final long START_RNG = 0x058028AFL;

  /**
   * Experience points to spend at program start.
   */
  private static final int START_POINTS = 5;

  private final GameScreen screen;

  /**
   * Mouse, keys and tools of the game screen.
   */
  private final Controls controls;

  private final Game game;
  private final GameState gameState;
  private final Ui ui;
  private final Path gameDir;

  private ScreenMode mode;
  private boolean running;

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

  /**
   * The two-player game over the network (null: none).
   */
  private NetworkGame networkGame;

  /**
   * The game ran when the requester over it was opened.
   */
  private boolean requesterRunning;

  /**
   * The sound: its control, clock and log.
   */
  private final GameSound sound;

  /**
   * The developer view (Tab): its drawing, clicks and keys.
   */
  private final DeveloperView developer;

  private int developerCells = 12;

  private final Levels levels;
  private final GraphicsMode graphics = new GraphicsMode(settings);

  /**
   * The screens and requesters besides the game itself.
   */
  private final Pages pages;

  private final ScreenPainter painter;
  private final PageInput pageInput;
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
    ui = screen.getUi();
    sound = new GameSound(gameDir, gameState, extensions);
    developer = new DeveloperView(screen, gameDir, this);
    final Deity deity = new Deity(gameState, Formats.readFile(gameDir.resolve("POP2.EXE")));
    pages = createPages(deity, extensions);
    painter = new ScreenPainter(screen, controls, developer, pages, settings, display, graphics);
    pageInput = new PageInput(pages, gameState, settings, this);
    gameTooltips = new GameTooltips(controls, game, ui.getTexts());
    problems = new ProblemReports(gameDir);
    scriptCommands = new ScriptCommands(screen, developer, pages.progress(), pages.battle(), pages.options(), deity);
    levels = new Levels(game, gameDir);
    mode = menu ? ScreenMode.MENU : ScreenMode.GAME;
    updateMouseLimits();
    running = !menu && game.getResult() == null;
    setActive();
  }

  private Pages createPages(Deity deity, boolean extensions) {
    final FilesPage files = new FilesPage(ui, gameDir, screen, this);
    final FixesPage fixes = new FixesPage(ui, this);
    final CheatsPage cheats = new CheatsPage(ui, gameState, this);
    return new Pages(
        new MainMenuPage(ui, files, this),
        new BattlePage(ui, gameState, this),
        new DeityPage(ui, deity, gameDir, this),
        new ResultPage(ui, game),
        new ProgressPage(game, ui, deity, gameDir, sound),
        new GameRequesterPage(ui, game, settings, extensions, files, fixes, cheats, this),
        new OptionsPage(ui, gameState, extensions, this),
        files,
        cheats,
        fixes,
        new HelpPage(ui),
        new NetworkPage(ui, this),
        new NetworkMessagePage(ui),
        new DiskError(ui));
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
    pages.progress().recordLand();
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

  /**
   * (01BA:525D -> 40C4, command 106) NEW MAP in a custom game: the level of the game kind anew, the random generator
   * not reset, the paint mode kept.
   */
  private void buildNewMap() {
    if (!levels.isCustom()) {
      return;
    }
    final boolean paintMode = gameState.getProgress().isPaintMode();
    try {
      levels.rebuildCustom(1);
    } catch (IOException failure) {
      note = failure.getMessage();
      return;
    }
    gameState.getProgress().setPaintMode(paintMode);
    initialiseAfterBuild();
    setFullScreen(
        screen.getMapView().getLayout() == ScreenLayout.FULL_SCREEN.getCode()); // (the new level has the normal layout)
    screen.setMessage(Text.get("msg.newMap"));
  }

  /**
   * One frame of the program (30 per second): the held right button, the original's keys and the requests of the game
   * screen (globe, H + click).
   */
  public void runFrame() {
    updateMouseLimits();
    if (mode == ScreenMode.PROGRESS) {
      pages.progress().frame();
    }
    if (!isDeveloperView()) { // (the original's held right button and keys: not in the developer view)
      controls.repeatHeldRightButton();
    }
    if (mode == ScreenMode.GAME && !isDeveloperView()) {
      switch (controls.handleOriginalKeys()) {
        case PAUSE -> {
          running = !running && game.getResult() == null;
          sound.stopAll(); // (1C0E:013D)
        }
        case QUIT_MAP -> quitMap();
        case FULL_SCREEN -> setFullScreen(screen.getMapView().getLayout() != ScreenLayout.FULL_SCREEN.getCode());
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
      pages.help().open(requests.helpSlot());
      requesterRunning = running && game.getResult() == null;
      running = false;
      sound.stopAll(); // (125C:968B)
      setMode(ScreenMode.GAMEHELP);
    }
  }

  /**
   * A mouse button went down: 640 x 400 coordinates, button 1 left / 3 right. Returns false for QUIT TO DESKTOP.
   */
  public boolean pressed(int x, int y, int button) {
    mouseMoved(x, y);
    if (mode == ScreenMode.GAME && controls.isScenarioEditing()) {
      controls.commitScenario(); // (a click ends the scenario field's input)
    }
    if (mode == ScreenMode.GAME && isDeveloperView()) {
      developer.click(x, y, button); // (window points)
      return true;
    }
    if (mode == ScreenMode.GAME) {
      controls.pressed(controls.getMouseX(), controls.getMouseY(), button);
      takeScreenRequests();
      return true;
    }
    controls.pressed(controls.getMouseX(), controls.getMouseY(), button); // (held state only)
    note = "";
    try {
      return pageInput.click(mode, painter.getShown(), x, y);
    } catch (IOException failure) {
      note = failure.getMessage();
    }
    return true;
  }

  public void released(int button) {
    controls.released(button);
    pages.options().release();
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
    final SurfaceSize canvasSize = painter.getCanvasSize();
    // (the canvas follows VIEW and the screen's size at once)
    screen.setCanvas(canvasSize.width(), canvasSize.height());
    final SurfaceSize size = painter.getMouseSurfaceSize(mode);
    controls.setMouseLimitWidth(size.width() / 2);
    controls.setMouseLimitHeight(size.height() / 2);
  }

  /**
   * Dragging a slider of GAME OPTIONS.
   */
  public void dragged(int x, int y) {
    mouseMoved(x, y);
    if (mode == ScreenMode.OPTIONS) {
      pages.options().drag(painter.getShown(), x, y);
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
    pages.progress().clearLandNotes();
    setMode(ScreenMode.GAME);
    running = true;
    controls.setTool(Command.RAISE);
    // the program starts a level in the FULL SCREEN layout (the original: the normal layout with the
    // colosseum); --colosseum keeps the original's choice
    if (startFullScreen && screen.getMapView().getLayout() != ScreenLayout.FULL_SCREEN.getCode()) {
      setFullScreen(true);
    }
    sound.stopAll();
    sound.play(Sound.LEVEL_START);
  }

  void initialiseAfterBuild() {
    screen.showOtherMap();
    screen.getMapView().followGame();
    screen.redrawMap();
    game.getWorld().updateHeightsFromCells(0, 0, Position.MAP_CELLS, Position.MAP_CELLS);
    ui.setPalette(screen.getPictures().getPalette());
  }

  @Override
  public void startConquest() throws IOException {
    levels.startConquest();
    initialiseAfterBuild();
    pages.battle().reset();
    setMode(ScreenMode.BATTLE);
  }

  /**
   * After a conquest level: the next one is built (the deities keep their experience); after a custom game another
   * custom game. Returns the message.
   */
  public String nextLevel() throws IOException {
    sound.play(Sound.LEVEL_START);
    final Game.Result result = game.getResult();
    if (result != null && levels.isCustom()) {
      levels.startCustom(1);
      viewAfterNextLevel();
      screen.setMessage(Text.get("msg.newCustom"));
      setMode(ScreenMode.GAME);
      return screen.getMessage();
    }
    if (result == null || result.nextLevel() == null) {
      screen.setMessage(Text.get("msg.noFinished"));
      return screen.getMessage();
    }
    levels.buildConquest(result.nextLevel());
    viewAfterNextLevel();
    screen.setMessage(Text.format("msg.level", levels.getNumber()));
    setMode(ScreenMode.GAME);
    pages.progress().clearLandNotes();
    return screen.getMessage();
  }

  /**
   * The world type's pictures and the close-up around 0xB370 / 0xB372 in its current size.
   */
  private void viewAfterNextLevel() {
    screen.showOtherMap();
    final int offset = screen.getMapView().getBorder();
    screen.getMapView().moveTo(gameState.getScreen().getViewX() - offset, gameState.getScreen().getViewY() - offset);
    screen.redrawMap();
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

  // -- two-player game over the network ---------------------------------------------------------------

  /**
   * Offers a two-player game on the UDP port: a custom game is built in which both deities are human; this computer
   * plays the deity. The game starts when the other computer has joined (the window TWO PLAYER GAME shows the wait).
   */
  @Override
  public void offerNetworkGame(int port, int deity) throws IOException {
    leaveNetworkGame();
    NetworkGame.moveOwnProfileTo(gameState, deity);
    levels.startCustom(deity);
    NetworkGame.makeTwoPlayerLevel(gameState);
    initialiseAfterBuild();
    networkGame = NetworkGame.host(this, port, deity);
    running = false;
    pages.network().open("");
    setMode(ScreenMode.NETWORK);
  }

  /**
   * Joins the two-player game offered at the address.
   */
  @Override
  public void joinNetworkGame(InetSocketAddress hostAddress) {
    leaveNetworkGame();
    levels.markCustom();
    networkGame = NetworkGame.join(this, hostAddress);
    running = false;
    pages.network().open("");
    setMode(ScreenMode.NETWORK);
  }

  /**
   * The window TWO PLAYER GAME (from the main menu).
   */
  @Override
  public void openNetworkPage() {
    pages.network().open("");
    setMode(ScreenMode.NETWORK);
  }

  @Override
  public void showNetworkFailure(String message) {
    pages.network().open(message);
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
    pages.networkMessage().open(message);
    running = false;
    sound.stopAll();
    setMode(ScreenMode.NETWORK_MESSAGE);
  }

  @Override
  public void closeNetworkMessage() {
    setMode(ScreenMode.GAME);
    running = game.getResult() == null;
  }

  @Override
  public void requestNetworkControl(Control control) {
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
    levels.startCustom(1);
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
    pages.gameRequester().open(controls.isKeyHeld(Keyboard.KEY_SHIFT)); // Shift: the hidden CHEATS
    sound.stopAll(); // (125C:1D5D)
    setMode(ScreenMode.GAMEREQ);
  }

  @Override
  public void closeGameRequester() {
    if (pages.files().takeFromMenu()) { // CANCEL of LOAD GAME in the menu
      setMode(ScreenMode.MENU);
      return;
    }
    setMode(ScreenMode.GAME);
    pages.gameRequester().closeAbout();
    running = requesterRunning && game.getResult() == null;
  }

  @Override
  public void openDeity(ScreenMode back) {
    pages.deity().open(back);
    setMode(ScreenMode.DEITY);
    running = false;
  }

  public void openOptions() {
    pages.options().open(getHumanDeity(), running);
    running = false;
    setMode(ScreenMode.OPTIONS);
  }

  @Override
  public void openOptions(ScreenMode from) {
    openOptions();
    pages.options().comeFrom(from, requesterRunning);
  }

  /**
   * The entry DEUTSCH / ENGLISH in the game requester (in the window; the comparisons have none).
   */
  public void setLanguageEntry(boolean languageEntry) {
    pages.gameRequester().setLanguageEntry(languageEntry);
  }

  public void setGpuAvailable(boolean available) {
    graphics.setGpuAvailable(available);
  }

  /**
   * The pictures of this frame are noted for the graphics card.
   */
  public boolean isGpuDrawing() {
    return graphics.isGpuDrawing();
  }

  public void setLandEngine(LandEngine engine) {
    graphics.setLandEngine(engine);
  }

  public void stopLandEngine() {
    graphics.stopLandEngine();
  }

  /**
   * The main menu is shown, and the painted look is wanted for it.
   */
  public boolean isMenuPainted() {
    return mode == ScreenMode.MENU && graphics.isPaintedLookWanted();
  }

  /**
   * The window can show the requesters itself, in the painted look.
   */
  public void setSheetsShown(boolean value) {
    painter.setSheetsShown(value);
  }

  /**
   * The window can show the progress picture after a won level itself.
   */
  public void setJudgementShown(boolean value) {
    painter.setJudgementShown(value);
  }

  public void setDrawingInBands(boolean inBands) {
    graphics.setDrawingInBands(inBands);
  }

  @Override
  public void quitMap() {
    leaveNetworkGame();
    running = false;
    pages.gameRequester().closeAbout();
    sound.stopAll();
    setMode(ScreenMode.MENU);
  }

  @Override
  public void restartMap() throws IOException {
    gameState.getRandom().setState(gameState.getLevel().getSeed());
    pages.gameRequester().closeAbout();
    sound.stopAll();
    if (levels.isCustom()) {
      startCustom();
    } else {
      startConquest();
    }
  }

  @Override
  public void confirmResult() {
    final Game.Result result = game.getResult();
    sound.stopAll();
    if (result != null && result.nextLevel() != null && result.humanWon()) {
      pages.progress().start(result, levels.getNumber());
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
    ui.setPalette(screen.getPictures().getPalette());
  }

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
    levels.followGame();
    initialiseAfterBuild();
    requesterRunning = true;
  }

  // -- keys on the screens ----------------------------------------------------------------------------------------

  /**
   * Typing on the screens: key "BACKSPACE", "ENTER" or "" with the typed text. Deity screen: the name (15 letters) or a
   * code (20 letters A-P); battle screen: a world name; options: a special code; load / save: a file name. Also N /
   * Enter on the result requester.
   */
  public void type(String key, String text) {
    try {
      if (mode == ScreenMode.GAME && controls.isScenarioEditing()) {
        controls.typeIntoScenario(key, text); // the scenario editor's input is modal
      } else {
        pageInput.type(mode, key, text);
      }
    } catch (IOException failure) {
      note = failure.getMessage();
    }
  }

  /**
   * Esc. Returns false when the program ends (Esc in the main menu).
   */
  public boolean escape() {
    if (mode == ScreenMode.GAME && controls.isScenarioEditing()) {
      controls.typeIntoScenario("ESCAPE", "");
      return true;
    }
    return pageInput.escape(mode);
  }

  /**
   * The lines of the tooltip for point (x, y) of the surface the mouse points into (getMouseSurfaceSize()); null: none.
   */
  public List<TooltipLine> getTooltipLines(int x, int y) {
    if (mode == ScreenMode.GAME) {
      return isDeveloperView() ? null : gameTooltips.getLines(x, y, getHumanDeity());
    }
    return pageInput.getTooltipLines(mode, painter.getShown(), x, y);
  }

  // -- drawing ----------------------------------------------------------------------------------------------------

  /**
   * The current screen at 640 x 400: the game (with the result requester on top at the end of a level), a requester
   * over the game, or one of the original's screens; the pointer on top.
   */
  public void draw() {
    updateMouseLimits();
    painter.draw(mode);
  }

  /**
   * After draw(): the game screen on its canvas (null: black), and the 640 x 400 screen over it (requesters, menus,
   * their pointer; transparent where the game shows; null on the game screen).
   */
  public Picture getBase() {
    return painter.getBase();
  }

  public Picture getOverlay() {
    return painter.getOverlay();
  }

  public MenuSheet getMenuSheet() {
    return painter.getMenuSheet();
  }

  public MenuSheet getPaletteSheet() {
    return painter.getPaletteSheet();
  }

  public Judgement getJudgement() {
    return painter.getJudgement();
  }

  public boolean isMenuPagePainted() {
    return painter.isMenuPagePainted();
  }

  /**
   * The pointer of the screen shown (for the system's mouse pointer).
   */
  public Picture getPointerPicture() {
    return painter.getPointerPicture(mode);
  }

  public ScreenArea getSystemTextArea() {
    return painter.getSystemTextArea(mode);
  }

  public int[] getScaledPixels(Picture shownPicture, int width, int height) {
    return painter.getScaledPixels(shownPicture, width, height);
  }

  public SurfaceSize getMouseSurfaceSize() {
    return painter.getMouseSurfaceSize(mode);
  }

  @Override
  public void takeSmoothSnapshot() {
    painter.takeSmoothSnapshot();
  }

  // -- the developer view (Tab) --------------------------------------------------------------------------------

  /**
   * Tab: the original's game screen or the developer view; the middle of the view stays.
   */
  public void setDeveloperView(boolean on) {
    if (on && networkGame != null) {
      setNote(Text.get("net.locked")); // (the developer view changes the land directly)
      return;
    }
    screen.getMapView().setDeveloperView(on, developerCells);
    screen.getDeveloperScene().centre(display.getWidth());
    updateMouseLimits();
  }

  /**
   * Returns true when the key was used. name: the key's name (letters small, "F1".."F12", "LEFT", "RIGHT", "UP",
   * "DOWN", "PAGE_UP", "PAGE_DOWN", "ESCAPE", "SPACE"), alt: Alt held.
   */
  public boolean handleDeveloperKey(String name, boolean alt) {
    if (!isDeveloperView() || mode != ScreenMode.GAME) {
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
    return gameState.getScreen().getPlayedDeity();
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
    pages.diskError().open(failure, path);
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
    pages.options().unlockRulesFor(deity);
  }

  // -- helpers of the headless script (pop2.tools.Script) ------------------------------------

  public ScriptCommands getScriptCommands() {
    return scriptCommands;
  }

  /**
   * The level for the script: "none" when the game came from a save game.
   */
  public String getLevelText() {
    return levels.isFromSave() ? "none" : String.valueOf(levels.getNumber());
  }

  @Override
  public int getLevel() {
    return levels.getNumber();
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
  public void setHighRes(HighRes value) {
    painter.setHighRes(value);
    settings.setHighResAvailable(value != null);
    applyHighResSetting();
  }

  /**
   * Shows the hi-res pictures or not, as the switch HIGH RES says (PROTO.CFG HIGHRES).
   */
  @Override
  public void applyHighResSetting() {
    display.setHighResShown(settings.isHighResOn());
    screen.getPictures().setHighResShown(settings.isHighResOn());
  }

  /**
   * Whether the pictures are drawn with the hi-res pictures (for the system's mouse pointer).
   */
  public boolean isHighResShown() {
    return settings.isHighResOn();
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
    painter.setSmoothAlpha(smoothAlpha);
  }

  public void setFlagClock(DoubleSupplier flagClock) {
    painter.setFlagClock(flagClock);
  }

  public boolean isDeveloperView() {
    return screen.getMapView().isDeveloperView();
  }

  public int getDeveloperCells() {
    return developerCells;
  }

  public void setDeveloperCells(int developerCells) {
    this.developerCells = developerCells;
  }

  public void setLevelFromSave(boolean levelFromSave) {
    levels.setFromSave(levelFromSave);
  }
}
