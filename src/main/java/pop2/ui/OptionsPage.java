package pop2.ui;

import pop2.gfx.Picture;
import pop2.logic.Bits;
import pop2.logic.GameKind;
import pop2.logic.GameState;
import pop2.logic.LevelInfo;
import pop2.logic.Player;
import pop2.logic.SpecialCode;
import pop2.text.Text;

/**
 * The GAME OPTIONS requester: sets for each deity the ten rules (not in a conquest) and COMPUTER SPEED, the GAME SPEED,
 * and takes the special codes; with the extensions also the sliders and PC SPEED. In the original at 125C:1FB1.
 */
final class OptionsPage {

  /**
   * (125C:2171) COMPUTER SPEED takes every value but this one (and the negative ones).
   */
  private static final int PACE_LIMIT = 16;

  private final Ui ui;
  private final GameState gameState;
  private final boolean extensions;
  private final PageHost host;

  /**
   * The deity whose rules and speed are shown (1 or 2).
   */
  private int deity = 1;

  /**
   * The special code being typed (null: none).
   */
  private String codeTyped;

  /**
   * Whether the game ran before the requester opened, and where OK leads (GAME, GAMEREQ or CHEATS).
   */
  private boolean wasRunning;

  private ScreenMode returnMode = ScreenMode.GAME;

  /**
   * (CHEATS) The rules may be changed also in a conquest.
   */
  private boolean rulesUnlocked;

  /**
   * The slider being dragged (-1: none).
   */
  private int draggedSlider = -1;

  OptionsPage(Ui ui, GameState gameState, boolean extensions, PageHost host) {
    this.ui = ui;
    this.gameState = gameState;
    this.extensions = extensions;
    this.host = host;
  }

  /**
   * Opened for this deity; running: whether the game ran.
   */
  void open(int deityNumber, boolean running) {
    deity = deityNumber;
    codeTyped = null;
    wasRunning = running;
  }

  /**
   * Opened from another requester: OK leads back there; running: whether the game ran before that one.
   */
  void comeFrom(ScreenMode mode, boolean running) {
    returnMode = mode;
    wasRunning = running;
  }

  /**
   * From CHEATS: for this deity, the rules open also in a conquest.
   */
  void unlockRulesFor(int deityNumber) {
    deity = deityNumber;
    rulesUnlocked = true;
  }

  /**
   * The deity shown (for the tooltips).
   */
  int getDeity() {
    return deity;
  }

  /**
   * Whether a special code is being typed.
   */
  boolean isTyping() {
    return codeTyped != null;
  }

  /**
   * A key while a special code is typed: Backspace, Enter (the code is tried), or a letter (at most 16).
   */
  void type(boolean backspace, boolean enter, char typed, String upper) {
    if (backspace) {
      codeTyped = codeTyped.isEmpty() ? "" : codeTyped.substring(0, codeTyped.length() - 1);
    } else if (enter) {
      enterSpecialCode(codeTyped);
      codeTyped = null;
    } else if (typed != 0 && Character.isLetter(typed) && codeTyped.length() < 16) {
      codeTyped += upper;
    }
  }

  /**
   * Esc: the code being typed is dropped; else back to CHEATS, or to the game (also when OK would lead to the game
   * requester).
   */
  void escape() {
    if (codeTyped != null) {
      codeTyped = null;
    } else if (returnMode == ScreenMode.CHEATS) {
      returnMode = ScreenMode.GAME;
      rulesUnlocked = false;
      host.showScreen(ScreenMode.CHEATS);
    } else {
      host.returnToGame(wasRunning);
    }
  }

  /**
   * Dragging a slider while the button is held.
   */
  void drag(Requester shown, int x, int y) {
    if (draggedSlider >= 0) {
      setSlider(shown, x, y, draggedSlider);
    }
  }

  /**
   * The button is released: no slider is dragged.
   */
  void release() {
    draggedSlider = -1;
  }

  private Player getPlayer() {
    return gameState.getPlayer(deity <= 2 ? deity : 0);
  }

  /**
   * (extension) A click into the bar of a slider sets its value there (0..15); while dragging (drag = slider) the row
   * does not matter. Returns the slider, or -1.
   */
  private int setSlider(Requester shown, int x, int y, int drag) {
    if (shown == null || shown.getSliders().isEmpty()) {
      return -1;
    }
    final Requester.GridCell cell = shown.getCellAt(x, y);
    for (int index = 0; index < shown.getSliders().size(); index++) {
      final Requester.GridSpan slider = shown.getSliders().get(index);
      if (drag == index
          || (drag < 0
              && cell.row() == slider.row()
              && slider.column() < cell.column()
              && cell.column() < slider.end())) {
        final int value = Math.max(0, Math.min(15, cell.column() - (slider.column() + 1)));
        if (index == 2) {
          host.setTicksPerSecond(Texts.getPcSteps()[value]);
        } else if (index == 0) {
          getPlayer().setPace(value);
        } else {
          gameState.getProgress().setSpeed(value);
        }
        return index;
      }
    }
    return -1;
  }

  /**
   * Hotspot of the options requester (125C:20C0): 1 FOR, 2-11 the rules, 12 / 13 computer speed - / +, 14 / 15 game
   * speed - / +, 16 special codes, 17 OK; 0 none.
   */
  private static int getHotspot(Requester requester, int x, int y) {
    final Requester.GridCell cell = requester.getCellAt(x, y);
    final int row = cell.row();
    final int column = cell.column();
    if (!requester.getChecks().isEmpty()
        && row == requester.getChecks().get(0).row()
        && column == requester.getChecks().get(0).column()) {
      return 1;
    }
    for (int index = 0; index < requester.getMarks().size(); index++) {
      final Requester.GridCell mark = requester.getMarks().get(index);
      if (row == mark.row() && (column == mark.column() || (mark.column() < column && column < mark.column() + 36))) {
        return 2 + index;
      }
    }
    for (int index = 0; index < requester.getSliders().size(); index++) {
      final Requester.GridSpan slider = requester.getSliders().get(index);
      if (row == slider.row() && column == slider.column()) {
        return 12 + 2 * index;
      }
      if (row == slider.row() && column == slider.end()) {
        return 13 + 2 * index;
      }
    }
    if (!requester.getInputs().isEmpty()
        && row == requester.getInputs().get(0).row()
        && requester.getInputs().get(0).column() <= column
        && column <= requester.getInputs().get(0).end()) {
      return 16;
    }
    return "OK".equals(requester.getLabelAt(x, y)) ? 17 : 0;
  }

  void click(Requester shown, int x, int y) {
    if (shown == null) {
      return;
    }
    if (extensions && codeTyped == null && shown.getSliders().size() > 2) {
      // the ends of PC SPEED: one cell faster / slower
      final Requester.GridCell cell = shown.getCellAt(x, y);
      final Requester.GridSpan slider = shown.getSliders().get(2);
      if (cell.row() == slider.row() && (cell.column() == slider.column() || cell.column() == slider.end())) {
        final int index = Texts.getPcStepIndex(host.getTicksPerSecond());
        host.setTicksPerSecond(
            cell.column() == slider.column()
                ? Texts.getPcSteps()[Math.max(0, index - 1)]
                : Texts.getPcSteps()[Math.min(Texts.getPcSteps().length - 1, index + 1)]);
        return;
      }
    }
    if (extensions && codeTyped == null) {
      final int slider = setSlider(shown, x, y, -1);
      if (slider >= 0) {
        draggedSlider = slider; // drag on while the button is held
        return;
      }
    }
    final int hotspot = getHotspot(shown, x, y);
    if (hotspot == 0) {
      return;
    }
    final boolean conquestGame = gameState.getLevel().isKind(GameKind.CONQUEST);
    if (conquestGame && 2 <= hotspot && hotspot <= 11 && !rulesUnlocked) {
      return; // (rules cannot be changed in a conquest)
    }
    if (hotspot == 1) {
      deity = deity == 1 ? 2 : 1;
    } else if (hotspot <= 11) {
      final LevelInfo level = gameState.getLevel();
      level.setRules(deity, level.getRules(deity) ^ (1 << (hotspot - 2)));
    } else if (hotspot <= 13) {
      // (125C:2171) COMPUTER SPEED: kept unless negative or exactly 16 (bug list point 73)
      final Player player = getPlayer();
      final int value = Bits.unsignedWord(player.getPace() + (hotspot == 12 ? -1 : 1));
      if (!Bits.isNegativeWord(value) && value != PACE_LIMIT) {
        player.setPace(value);
      }
    } else if (hotspot <= 15) {
      final int value = gameState.getProgress().getSpeed() + (hotspot == 14 ? -1 : 1);
      gameState.getProgress().setSpeed(Math.max(0, Math.min(15, value)));
    } else if (hotspot == 16) {
      codeTyped = "";
    } else {
      codeTyped = null;
      rulesUnlocked = false;
      if (returnMode == ScreenMode.CHEATS) {
        returnMode = ScreenMode.GAME;
        host.showScreen(ScreenMode.CHEATS); // (GAME RULES of the cheats)
        return;
      }
      if (returnMode == ScreenMode.GAMEREQ) {
        returnMode = ScreenMode.GAME;
        host.showScreen(ScreenMode.GAMEREQ); // (125C:1F5D: back into the game requester)
        return;
      }
      host.returnToGame(wasRunning);
    }
  }

  /**
   * (125C:21B6) The typed text compared with the eight codes. Every code but CARTOG and DEBUG also sets the game kind
   * 0xB3A8 to 4: the level then counts neither for experience nor for the conquest.
   */
  void enterSpecialCode(String text) {
    final int index = ui.getTexts().getCodes().indexOf(text);
    if (index < 0) {
      host.setNote(Text.get("note.noSpecial"));
      return;
    }
    final SpecialCode code = SpecialCode.values()[index];
    final boolean wasOn = gameState.getSpecialCodes().isOn(code);
    gameState.getSpecialCodes().toggle(code);
    if (code == SpecialCode.KABOODLE) { // all effects for the human deity
      final Player player = gameState.getPlayer(gameState.getScreen().getHumanDeity() == 2 ? 2 : 1);
      for (int group = 0; group < 6; group++) {
        for (int effect = 0; effect < 6; effect++) {
          player.setAvailability(6 * group + effect, effect < 5 ? 1 : 0);
        }
      }
    }
    if (code != SpecialCode.CARTOG && code != SpecialCode.DEBUG) {
      gameState.getLevel().setKind(GameKind.CUSTOM);
    }
    host.setNote(Text.format("note.option", text, Text.get(wasOn ? "word.off" : "word.on")));
  }

  Requester draw(Picture picture) {
    final boolean withPcSpeed = extensions && ui.getTexts().isTemplateDefined("options_ext");
    final Requester requester = ui.getRequester(withPcSpeed ? "options_ext" : "options");
    final int rules = gameState.getLevel().getRules(deity);
    final boolean[] marks = new boolean[10];
    for (int bit = 0; bit < 10; bit++) {
      marks[bit] = Bits.isBitSet(rules, bit);
    }
    final Object[] fields =
        requester.getSliders().size() > 2
            ? new Object[] {ui.getTexts().getSide(deity == 1 ? 0 : 1), String.valueOf(host.getTicksPerSecond())}
            : new Object[] {ui.getTexts().getSide(deity == 1 ? 0 : 1)};
    ui.drawRequester(
        picture,
        requester,
        Ui.Values.NONE
            .withFields(fields)
            .withInputs(codeTyped != null ? 0 : -1, codeTyped == null ? "" : codeTyped)
            .withMarks(marks));
    final int[] values = {
      Math.min(getPlayer().getPace(), 15),
      gameState.getProgress().getSpeed(),
      Texts.getPcStepIndex(host.getTicksPerSecond())
    };
    for (int index = 0; index < requester.getSliders().size() && index < 3; index++) {
      final Requester.GridSpan slider = requester.getSliders().get(index);
      picture.blit(
          ui.getGlyph(Sign.glyphIndex(Sign.SLIDER_KNOB)),
          requester.getCellX(slider.column() + 1 + Math.min(values[index], 15)),
          requester.getCellY(slider.row()));
    }
    return requester;
  }
}
