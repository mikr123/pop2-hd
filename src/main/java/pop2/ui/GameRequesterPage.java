package pop2.ui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import pop2.gfx.Picture;
import pop2.logic.Control;
import pop2.logic.Game;
import pop2.logic.GameKind;
import pop2.logic.GameState;
import pop2.logic.Player;
import pop2.logic.ScreenLayout;
import pop2.text.Text;

/**
 * The game requester (125C:1D4F, the globe button): I AM, COMPUTER ASSIST, who plays whom, LOAD / SAVE, RESTART MAP,
 * QUIT MAP, GAME OPTIONS, PAINT MAP, ABOUT, FULL SCREEN, OK; with the program's extensions VIEW, SMOOTH, TOOLTIPS,
 * FIXES, BLOOM, with Shift CHEATS and (in the window) DEUTSCH / ENGLISH, GPU ACCELERATED, FRAME RATE, LAND and, with
 * hi-res pictures, HIGH RES.
 */
final class GameRequesterPage {

  /**
   * The hotspots in the order of the original's jump table (125C:1EB7).
   */
  private static final int I_AM = 1;

  private static final int COMPUTER_ASSIST = 2;
  private static final int WHO_PLAYS_WHOM = 3;
  private static final int LOAD_GAME = 4;
  private static final int SAVE_GAME = 5;
  private static final int RESTART_MAP = 6;
  private static final int QUIT_MAP = 7;
  private static final int GAME_OPTIONS = 8;
  private static final int PAINT_MAP = 9;

  /**
   * Entries locked in a two-player game over the network.
   */
  private static final Set<Integer> LOCKED_IN_TWO_PLAYER_GAME =
      Set.of(WHO_PLAYS_WHOM, LOAD_GAME, RESTART_MAP, GAME_OPTIONS, PAINT_MAP);

  private static final int ABOUT = 10;
  private static final int FULL_SCREEN = 11;
  private static final int OK = 12;

  /**
   * The extensions' hotspots, counted among the original's ones before these are renumbered.
   */
  private static final int VIEW = 4;

  /**
   * HIGH RES: right of VIEW, so it follows VIEW once VIEW is counted out.
   */
  private static final int HIGH_RES = 4;

  /**
   * GPU ACCELERATED: right of I AM, counted out first.
   */
  private static final int GPU = 2;

  private static final int SMOOTH = 8;
  private static final int CHEATS = 10;
  private static final int TOOLTIPS = 10;
  private static final int FIXES = 12;
  private static final int BLOOM = 13;

  /**
   * FRAME RATE: the line below FIXES / BLOOM EFFECTS, before OK.
   */
  private static final int FRAME_RATE = 14;

  /**
   * LAND: the line below FRAME RATE, which is counted out first.
   */
  private static final int LAND = 14;

  /**
   * DRAG LAND: the line below LAND, which is counted out first.
   */
  private static final int DRAG_LAND = 14;

  /**
   * DEUTSCH / ENGLISH: the first hotspot of row 11 (the left half of the line of SMOOTH).
   */
  private static final int LANGUAGE_ROW = 11;

  private final Ui ui;
  private final GameState gameState;
  private final Game game;
  private final Settings settings;
  private final boolean extensions;
  private final FilesPage files;
  private final FixesPage fixes;
  private final CheatsPage cheats;
  private final PageHost host;

  /**
   * The ABOUT requester lies over it.
   */
  private boolean about;

  /**
   * Opened with Shift: the hidden entry CHEATS.
   */
  private boolean cheatsEntry;

  /**
   * The entry DEUTSCH / ENGLISH (only in the window).
   */
  private boolean languageEntry;

  GameRequesterPage(
      Ui ui,
      Game game,
      Settings settings,
      boolean extensions,
      FilesPage files,
      FixesPage fixes,
      CheatsPage cheats,
      PageHost host) {
    this.ui = ui;
    this.game = game;
    this.gameState = game.getGameState();
    this.settings = settings;
    this.extensions = extensions;
    this.files = files;
    this.fixes = fixes;
    this.cheats = cheats;
    this.host = host;
  }

  void setLanguageEntry(boolean languageEntry) {
    this.languageEntry = languageEntry;
  }

  /**
   * Opened from the game; shiftHeld: Shift was held (CHEATS).
   */
  void open(boolean shiftHeld) {
    about = false;
    cheatsEntry = extensions && shiftHeld;
  }

  /**
   * The ABOUT requester is closed (the game requester is left).
   */
  void closeAbout() {
    about = false;
  }

  boolean isAbout() {
    return about;
  }

  /**
   * Esc: closes ABOUT; false when the game requester itself is to close (125C:1E57).
   */
  boolean escape() {
    if (about) {
      about = false;
      return true;
    }
    return false;
  }

  private String getTemplate() {
    if (!extensions) {
      return "game";
    }
    final String name = cheatsEntry ? "game_cheats" : "game_view";
    final String withLanguage = languageEntry ? name + "_" + Text.getLanguage().getCode() : name;
    final String withHighRes = isHighResEntry() ? withLanguage + ProgramRequesters.HIGH_RES_SUFFIX : withLanguage;
    if (!languageEntry) {
      return withHighRes;
    }
    final String withFrameRate = withHighRes + ProgramRequesters.GPU_SUFFIX + ProgramRequesters.FRAME_RATE_SUFFIX;
    return isLandEntry() ? withFrameRate + ProgramRequesters.LAND_SUFFIX : withFrameRate;
  }

  /**
   * The entry LAND: in the window and only when the engine for it is there.
   */
  private boolean isLandEntry() {
    return languageEntry && settings.isLand3dAvailable();
  }

  /**
   * The entry HIGH RES: in the window (as DEUTSCH / ENGLISH) and only when hi-res pictures were found.
   */
  private boolean isHighResEntry() {
    return languageEntry && settings.isHighResAvailable();
  }

  /**
   * A click; the extensions' hotspots are handled first, the rest renumbered to the original's jump table.
   */
  void click(int x, int y) throws IOException {
    if (about) {
      if (ui.getRequester("about").getHotspot(x, y) != 0) {
        about = false; // BRILL!
      }
      return;
    }
    final Requester requester = ui.getRequester(getTemplate());
    final int hotspot = requester.getHotspot(x, y);
    if (hotspot == 0) {
      return;
    }
    final int original = extensions ? clickExtensionEntry(requester, hotspot) : hotspot;
    if (original > 0) {
      clickOriginalEntry(original);
    }
  }

  /**
   * The extensions' entries; returns the hotspot's number in the original's jump table, or 0 when handled.
   */
  private int clickExtensionEntry(Requester requester, int clicked) {
    int hotspot = clicked;
    if (languageEntry) {
      final int language = requester.getHotspotInRow(LANGUAGE_ROW, 1, requester.getWidth() - 1);
      if (hotspot == language) {
        Text.setLanguage(Text.getLanguage().getOther());
        host.saveSettings();
        return 0;
      }
      if (language != 0 && hotspot > language) {
        hotspot--;
      }
    }
    if (languageEntry) { // GPU ACCELERATED, right of I AM
      if (hotspot == GPU) {
        settings.switchGpu();
        host.saveSettings();
        return 0;
      }
      if (hotspot > GPU) {
        hotspot--;
      }
    }
    if (hotspot == VIEW) { //
      settings.switchViewMode();
      host.saveSettings();
      return 0;
    }
    if (hotspot > VIEW) {
      hotspot--;
    }
    if (isHighResEntry()) {
      if (hotspot == HIGH_RES) {
        settings.switchHighRes();
        host.saveSettings();
        host.applyHighResSetting();
        return 0;
      }
      if (hotspot > HIGH_RES) {
        hotspot--;
      }
    }
    if (hotspot == SMOOTH) { //
      settings.switchSmooth();
      host.saveSettings();
      return 0;
    }
    if (hotspot > SMOOTH) {
      hotspot--;
    }
    if (cheatsEntry) {
      if (hotspot == CHEATS && isLockedInTwoPlayerGame()) {
        return 0;
      }
      if (hotspot == CHEATS) {
        cheats.open(getHumanDeity());
        host.showScreen(ScreenMode.CHEATS);
        return 0;
      }
      if (hotspot > CHEATS) {
        hotspot--;
      }
    }
    if (hotspot == TOOLTIPS) {
      if (settings.isTooltipsAvailable()) {
        settings.switchTooltips();
        host.saveSettings();
      }
      return 0;
    }
    if (hotspot > TOOLTIPS) {
      hotspot--;
    }
    if (hotspot == FIXES && isLockedInTwoPlayerGame()) {
      return 0;
    }
    if (hotspot == FIXES) {
      fixes.open();
      host.showScreen(ScreenMode.FIXES);
      return 0;
    }
    if (hotspot == BLOOM) {
      if (settings.isBloomAvailable()) {
        settings.switchBloom();
        host.saveSettings();
      }
      return 0;
    }
    if (languageEntry) {
      if (hotspot == FRAME_RATE) {
        settings.switchFrameRate();
        host.saveSettings();
        return 0;
      }
      if (hotspot > FRAME_RATE) {
        hotspot--;
      }
    }
    if (isLandEntry()) {
      if (hotspot == LAND) {
        settings.switchLandLook();
        host.saveSettings();
        return 0;
      }
      if (hotspot > LAND) {
        hotspot--;
      }
      if (hotspot == DRAG_LAND) {
        switchDragLand();
        return 0;
      }
      if (hotspot > DRAG_LAND) {
        hotspot--;
      }
    }
    return hotspot > BLOOM ? hotspot - 2 : hotspot;
  }

  private void switchDragLand() {
    if (!settings.isLand3dOn()) {
      host.setNote(Text.get("land.dragNeeds3d"));
      return;
    }
    settings.switchDragLand();
    host.saveSettings();
  }

  /**
   * In a two-player game over the network the entries that would change only this computer's game (or the corrections)
   * are locked: says so and returns true.
   */
  private boolean isLockedInTwoPlayerGame() {
    if (!game.isCommandSinkSet()) {
      return false;
    }
    host.setNote(Text.get("net.locked"));
    return true;
  }

  private void clickOriginalEntry(int hotspot) throws IOException {
    if (LOCKED_IN_TWO_PLAYER_GAME.contains(hotspot) && isLockedInTwoPlayerGame()) {
      return;
    }
    final GameKind kind = gameState.getLevel().getKind();
    final int human = getHumanDeity();
    final Player player = playerOf(human);
    switch (hotspot) {
      case I_AM -> {
        if (kind == GameKind.CUSTOM) { // (only in a custom game)
          game.swapHumanSide(human == 2 ? 1 : 2);
        }
      }
      case COMPUTER_ASSIST -> {
        // (125C:1F01) COMPUTER ASSIST: on, or back to the human; in a two-player game on both computers,
        // in the tick it belongs to
        final Control control = player.isControl(Control.COMPUTER_ASSIST) ? Control.HUMAN : Control.COMPUTER_ASSIST;
        if (game.isCommandSinkSet()) {
          host.requestNetworkControl(control);
        } else {
          player.setControl(control);
        }
      }
      case WHO_PLAYS_WHOM -> {
        // (125C:1F18) who plays whom: the computer, or back to the human
        player.setControl(player.isControl(Control.COMPUTER) ? Control.HUMAN : Control.COMPUTER);
      }
      case LOAD_GAME, SAVE_GAME -> files.open(hotspot == LOAD_GAME);
      case RESTART_MAP -> host.restartMap();
      case QUIT_MAP -> host.quitMap();
      case GAME_OPTIONS -> host.openOptions(ScreenMode.GAMEREQ);
      case PAINT_MAP -> {
        if (kind != GameKind.CONQUEST) { // (not in a conquest game)
          gameState.getProgress().setPaintMode(!gameState.getProgress().isPaintMode());
        }
      }
      case ABOUT -> about = true;
      case FULL_SCREEN -> host.setFullScreen(!isFullScreen()); // 0xB33C 8 <-> 0x18
      case OK -> host.closeGameRequester();
      default -> {}
    }
  }

  /**
   * The human's deity (0xB3A6; 1 when none is set).
   */
  private int getHumanDeity() {
    return gameState.getScreen().getPlayedDeity();
  }

  /**
   * The record of deity 1 or 2 (any other number: record 0).
   */
  private Player playerOf(int deity) {
    return gameState.getPlayer(deity <= 2 ? deity : 0);
  }

  private boolean isFullScreen() {
    return gameState.getScreen().isLayout(ScreenLayout.FULL_SCREEN);
  }

  /**
   * Draws the requester (and ABOUT over it); returns the requester shown.
   */
  Requester draw(Picture picture) {
    final Requester requester = ui.getRequester(getTemplate());
    final Texts texts = ui.getTexts();
    final int human = gameState.getScreen().getHumanDeity();
    final GameKind kind = gameState.getLevel().getKind();
    final boolean againstComputer = human != 0 && playerOf(human).isControl(Control.COMPUTER);
    final boolean assisted = human != 0 && playerOf(human).isControl(Control.COMPUTER_ASSIST);
    final String versus =
        kind == GameKind.TWO_PLAYER
            ? texts.getVersus(againstComputer ? "hvc" : "hvh")
            : texts.getVersus(againstComputer ? "cvc" : "cvh");
    final List<Object> fields =
        new ArrayList<>(
            List.of(
                texts.getGameKind(kind), texts.getSide(human == 2 ? 1 : 0), texts.getOnOff(assisted ? 1 : 0), versus));
    final boolean paint = gameState.getProgress().isPaintMode();
    final boolean[] toggles;
    if (extensions) {
      fields.add(Text.get("req.view." + settings.getViewMode().name()));
      if (languageEntry) {
        fields.add(settings.getFrameRateText());
      }
      if (isLandEntry()) {
        fields.add(Text.get("req.land." + settings.getLandLook().name()));
      }
      final boolean[] extensionToggles = {
        settings.isSmooth(), paint, settings.isTooltipsOn(), isFullScreen(), settings.isBloomOn()
      };
      final List<Boolean> marks = new ArrayList<>(); // (in reading order: GPU right of I AM, HIGH RES right of VIEW)
      if (languageEntry) {
        marks.add(settings.isGpuOn());
      }
      if (isHighResEntry()) {
        marks.add(settings.isHighResOn());
      }
      for (final boolean mark : extensionToggles) {
        marks.add(mark);
      }
      if (isLandEntry()) {
        marks.add(settings.isDragLandOn());
      }
      toggles = new boolean[marks.size()];
      for (int index = 0; index < toggles.length; index++) {
        toggles[index] = marks.get(index);
      }
    } else {
      toggles = new boolean[] {paint, isFullScreen()};
    }
    ui.drawRequester(picture, requester, Ui.Values.NONE.withFields(fields.toArray()).withToggles(toggles));
    if (!about) {
      return requester;
    }
    final Requester aboutRequester = ui.getRequester("about");
    ui.drawRequester(picture, aboutRequester, Ui.Values.NONE);
    return aboutRequester;
  }
}
