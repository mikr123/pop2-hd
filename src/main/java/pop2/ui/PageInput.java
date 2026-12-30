package pop2.ui;

import java.io.IOException;
import java.util.List;
import pop2.logic.GameState;

/**
 * Passes clicks and keys to the screen or requester shown, and gets its tooltips.
 */
final class PageInput {

  private final Pages pages;
  private final GameState gameState;
  private final Settings settings;
  private final PageInputHost host;

  PageInput(Pages pages, GameState gameState, Settings settings, PageInputHost host) {
    this.pages = pages;
    this.gameState = gameState;
    this.settings = settings;
    this.host = host;
  }

  /**
   * A click on one of the screens, 640 x 400 coordinates. Returns false for QUIT TO DESKTOP.
   */
  boolean click(ScreenMode mode, Requester shown, int x, int y) throws IOException {
    if (pages.diskError().isOpen()) {
      // (125C:2BE3) DISK ERROR waits for OK or Esc, even where it cannot be seen (bug list point 64)
      pages.diskError().click(x, y);
      return true;
    }
    switch (mode) {
      case MENU -> {
        return pages.mainMenu().click(x, y);
      }
      case BATTLE -> pages.battle().click(shown, x, y);
      case RESULT -> {
        if (ResultPage.isOk(shown, x, y)) {
          host.confirmResult();
        }
      }
      case OPTIONS -> pages.options().click(shown, x, y);
      case GAMEREQ -> pages.gameRequester().click(x, y);
      case CHEATS -> pages.cheats().click(x, y);
      case FIXES -> pages.fixes().click(x, y);
      case NETWORK -> pages.network().click(x, y);
      case NETWORK_MESSAGE -> {
        if (pages.networkMessage().isOk(x, y)) {
          host.closeNetworkMessage();
        }
      }
      case GAMEHELP -> {
        if (pages.help().isOk(x, y)) {
          host.closeGameRequester();
        }
      }
      case FILES -> pages.files().click(x, y);
      case PROGRESS -> host.openDeity(ScreenMode.MENU);
      case DEITY -> pages.deity().click(shown, x, y);
      default -> {}
    }
    return true;
  }

  /**
   * Esc on the screens. Returns false when the program ends (Esc in the main menu).
   */
  boolean escape(ScreenMode mode) {
    if (mode == ScreenMode.GAME || mode == ScreenMode.RESULT) {
      return true;
    }
    if (pages.diskError().isOpen()) {
      pages.diskError().close(); // (125C:2BE3: Esc closes DISK ERROR)
      return true;
    }
    switch (mode) {
      case MENU -> {
        return false;
      }
      case DEITY -> {
        pages.deity().escape();
      }
      case FILES -> {
        if (pages.files().isEditing()) {
          pages.files().stopEditing();
        } else {
          host.closeGameRequester();
        }
      }
      case GAMEHELP -> host.closeGameRequester();
      case GAMEREQ -> {
        if (!pages.gameRequester().escape()) {
          host.closeGameRequester(); // (125C:1E57: Esc closes it)
        }
      }
      case CHEATS, FIXES -> host.showScreen(ScreenMode.GAMEREQ);
      case NETWORK_MESSAGE -> host.closeNetworkMessage();
      case NETWORK -> {
        if (pages.network().isTyping()) {
          pages.network().stopTyping();
        } else {
          host.leaveNetworkGame();
          host.showScreen(ScreenMode.MENU);
        }
      }
      case OPTIONS -> {
        pages.options().escape();
      }
      case BATTLE -> {
        if (!pages.battle().escape()) {
          host.showScreen(ScreenMode.MENU);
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
  void type(ScreenMode mode, String key, String text) throws IOException {
    final boolean backspace = key.equals("BACKSPACE");
    final boolean enter = key.equals("ENTER");
    final String upper = text.toUpperCase();
    final char typed = text.length() == 1 ? text.charAt(0) : 0;
    if (mode == ScreenMode.RESULT) {
      if (enter || upper.equals("N")) {
        host.confirmResult();
      }
      return;
    }
    if (mode == ScreenMode.BATTLE && pages.battle().isTyping()) {
      pages.battle().type(backspace, enter, typed, upper);
      return;
    }
    if (mode == ScreenMode.FILES && pages.files().isEditing()) {
      pages.files().type(backspace, enter, typed, upper);
      return;
    }
    if (mode == ScreenMode.OPTIONS && pages.options().isTyping()) {
      pages.options().type(backspace, enter, typed, upper);
      return;
    }
    if (mode == ScreenMode.DEITY && pages.deity().isTyping()) {
      pages.deity().type(backspace, enter, typed, upper);
    }
    if (mode == ScreenMode.NETWORK && pages.network().isTyping()) {
      pages.network().type(backspace, enter, typed, upper);
    }
  }

  /**
   * The lines of the tooltip for point (x, y) of the screen shown; null: none.
   */
  List<TooltipLine> getTooltipLines(ScreenMode mode, Requester shown, int x, int y) {
    if (mode == ScreenMode.MENU) {
      return pages.mainMenu().getTooltipLines(x, y);
    }
    if (mode == ScreenMode.BATTLE) {
      return pages.battle().getTooltipLines(shown, x, y);
    }
    if (mode == ScreenMode.CHEATS) {
      return pages.cheats().getTooltipLines(x, y);
    }
    if ((mode != ScreenMode.GAMEREQ && mode != ScreenMode.OPTIONS)
        || shown == null
        || pages.gameRequester().isAbout()) {
      return null;
    }
    final int row = Math.floorDiv(y - shown.getTop(), Requester.CELL);
    final int column = Math.floorDiv(x - shown.getLeft(), Requester.CELL);
    if (mode == ScreenMode.OPTIONS) {
      for (int slider = 0; slider < shown.getSliders().size(); slider++) {
        final Requester.GridSpan entry = shown.getSliders().get(slider);
        if (row == entry.row() && 0 < column && column <= entry.end()) {
          return Tooltips.getSliderLines(gameState, slider, pages.options().getDeity(), settings.getTicksPerSecond());
        }
      }
    }
    final String label = Tooltips.getLabelAt(shown, row, column);
    return label == null ? null : Tooltips.getRequesterLines(mode == ScreenMode.OPTIONS, label);
  }
}
