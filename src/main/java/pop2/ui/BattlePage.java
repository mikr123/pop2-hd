package pop2.ui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import pop2.gfx.Colour;
import pop2.gfx.Picture;
import pop2.logic.Bits;
import pop2.logic.GameState;
import pop2.logic.GameTables;
import pop2.logic.Player;
import pop2.logic.SpecialCode;

/**
 * The battle screen before a conquest level: the level, the world type, the opponent, the effects and rules of the
 * level; the opponent's requester, the help of an effect, the world name typed in, PROCEED / CANCEL.
 */
final class BattlePage {

  /**
   * What can lie over the battle screen and has to be closed first.
   */
  private enum OverlayKind {

    /**
     * The help requester of an effect.
     */
    HELP,
    /**
     * The opponent with face and story.
     */
    OPPONENT,
    /**
     * A message with OK ("THIS WORLD DOES NOT EXIST").
     */
    MESSAGE
  }

  /**
   * A requester over the battle screen: its kind, the effect slot (HELP), the text (MESSAGE).
   */
  private record Overlay(OverlayKind kind, int slot, String message) {
  }

  private final Ui ui;
  private final GameState gameState;
  private final PageHost host;

  /**
   * The requester over the screen (null: none) and the world name being typed (null: none).
   */
  private Overlay overlay;

  private String worldName;

  BattlePage(Ui ui, GameState gameState, PageHost host) {
    this.ui = ui;
    this.gameState = gameState;
    this.host = host;
  }

  /**
   * A new level on the screen: nothing over it, nothing typed.
   */
  void reset() {
    overlay = null;
    worldName = null;
  }

  /**
   * Esc: what lies over the screen or the typing ends; false when there was nothing (back to the menu).
   */
  boolean escape() {
    if (overlay != null || worldName != null) {
      reset();
      return true;
    }
    return false;
  }

  /**
   * Whether a world name is being typed.
   */
  boolean isTyping() {
    return worldName != null;
  }

  /**
   * The world name being typed emptied (the script's "clear").
   */
  void clearWorldName() {
    if (worldName != null) {
      worldName = "";
    }
  }

  /**
   * A key while the world name is typed: Backspace, Enter (that world's level begins; "THIS WORLD DOES NOT EXIST"
   * otherwise), or a letter (at most 10).
   */
  void type(boolean backspace, boolean enter, char typed, String upper) throws IOException {
    if (backspace) {
      worldName = worldName.isEmpty() ? "" : worldName.substring(0, worldName.length() - 1);
    } else if (enter) {
      final String name = worldName;
      worldName = null;
      if (!host.enterWorld(name)) {
        overlay = new Overlay(OverlayKind.MESSAGE, 0, ui.getTexts().getNoWorld());
      }
    } else if (typed != 0 && Character.isLetter(typed) && worldName.length() < 10) {
      worldName += upper;
    }
  }

  void click(Requester shown, int x, int y) {
    if (overlay != null) {
      if (shown != null && shown.getLabelAt(x, y) != null) {
        overlay = null; // (help / opponent / message: its one button closes it)
      }
      return;
    }
    if (shown == null) {
      return;
    }
    final String button = shown.getLabelAt(x, y);
    final Requester.GridCell cell = shown.getCellAt(x, y);
    if (!shown.getInputs().isEmpty()
        && cell.row() == shown.getInputs().get(0).row()
        && shown.getInputs().get(0).column() <= cell.column()
        && cell.column() <= shown.getInputs().get(0).end()) {
      worldName = ui.getTexts().getWorldName(host.getLevel()); // type a world name
      return;
    }
    if ("PROCEED".equals(button)) {
      gameState.getSpecialCodes().keepOnly(SpecialCode.CARTOG); // (125C:1C8A)
      host.beginPlay();
    } else if ("CANCEL".equals(button)) {
      host.showScreen(ScreenMode.MENU);
    } else if (!shown.getChecks().isEmpty()
        && cell.row() == shown.getChecks().get(0).row()
        && cell.column() == shown.getChecks().get(0).column()) {
      overlay = new Overlay(OverlayKind.OPPONENT, 0, null);
    } else {
      final int slot = getBattleIconAt(x, y);
      if (slot >= 0) {
        overlay = new Overlay(OverlayKind.HELP, slot, null);
      }
    }
  }

  /**
   * The tooltip at a point of the battle screen: an effect's name, a rule or an entry; null when nothing (or a
   * requester over the screen).
   */
  List<TooltipLine> getTooltipLines(Requester shown, int x, int y) {
    if (overlay != null || shown == null) {
      return null;
    }
    final int slot = getBattleIconAt(x, y);
    if (slot >= 0) {
      return Tooltips.getBattleEffectLines(ui.getTexts().getEffectName(slot));
    }
    final Requester.GridCell cell = shown.getCellAt(x, y);
    final String label = Tooltips.getLabelAt(shown, cell.row(), cell.column());
    return label == null ? null : Tooltips.getBattleLines(label);
  }

  /**
   * An effect icon on the battle requester: its slot and where it lies relative to the requester's corner.
   */
  private record BattleIcon(int slot, int x, int y) {
  }

  private List<BattleIcon> getBattleIcons() {
    final List<BattleIcon> icons = new ArrayList<>();
    final Player player = gameState.getPlayer(1);
    for (int group = 0; group < 6; group++) {
      for (int effect = 0; effect < 5; effect++) {
        final int slot = 6 * group + effect;
        if (player.getAvailability(slot) != 0) {
          icons.add(new BattleIcon(slot, 60 + 64 * group + 32 * effect, 60 + 16 * effect));
        }
      }
    }
    return icons;
  }

  private int getBattleIconAt(int x, int y) {
    for (final BattleIcon icon : getBattleIcons()) {
      final double dx = x - icon.x() - 32;
      final double dy = y - icon.y() - 16;
      if (Math.abs(dx) / 32 + Math.abs(dy) / 16 <= 1) {
        return icon.slot();
      }
    }
    return -1;
  }

  Requester draw(Picture picture) {
    final int level = host.getLevel();
    Requester requester = ui.getRequester("battle");
    final int rules = gameState.getPlayer(1).getStartRules();
    final boolean[] marks = new boolean[10];
    for (int bit = 0; bit < 10; bit++) {
      marks[bit] = Bits.isBitSet(rules, bit);
    }
    final int worldType = gameState.getLevel().getWorldType() % GameTables.WORLD_TYPES;
    ui.drawRequester(
        picture,
        requester,
        Ui.Values.NONE
            .withFields(String.valueOf(level), ui.getTexts().getLandscape(worldType), ui.getTexts().getOpponent(level))
            .withInputs(-1, ui.getTexts().getWorldName(level))
            .withChecks(false)
            .withMarks(marks));
    for (final BattleIcon icon : getBattleIcons()) {
      final Picture iconPicture = ui.getIcon(ui.getTexts().getIconOfSlot(icon.slot()));
      if (iconPicture != null) {
        picture.blit(iconPicture, requester.getLeft() + icon.x(), requester.getTop() + icon.y());
      }
    }
    if (worldName != null) { // typing a world name
      final Requester.GridSpan input = requester.getInputs().get(0);
      final int x = requester.getCellX(input.column() + 1);
      final int y = requester.getCellY(input.row());
      picture.fill(ui.getColour(Ui.FIELD_BACKGROUND), x, y, 16 * (input.end() - input.column() - 1), 16);
      ui.drawText(picture, x, y, worldName);
      picture.drawHorizontalLine(
          ui.getColour(10), x + 16 * worldName.length(), x + 16 * worldName.length() + 13, y + 14, 2);
    }
    Requester shown = requester;
    if (overlay != null) {
      switch (overlay.kind()) {
        case HELP -> requester = ui.drawHelp(picture, overlay.slot());
        case OPPONENT -> {
          picture.fill(Colour.BLACK);
          requester = drawOpponent(picture);
        }
        case MESSAGE -> {
          requester = ui.getRequester("ok");
          ui.drawRequester(picture, requester, Ui.Values.NONE.withFields(overlay.message()));
        }
      }
      shown = requester;
    }
    return shown;
  }

  private Requester drawOpponent(Picture picture) {
    final int level = host.getLevel();
    final Requester requester = ui.getRequester("opponent");
    final int god = Math.min(level / 32, 31);
    final String[] traits = ui.getTexts().getOpponentTraits(gameState);
    ui.drawRequester(
        picture,
        requester,
        Ui.Values.NONE.withFields(ui.getTexts().getGodName(god), ui.getTexts().getTitle(god), traits[0], traits[1]));
    ui.drawFace(
        picture,
        ui.getTexts().getGodFace(god),
        requester.getLeft() - 2 * (Ui.FACE_X - 136),
        requester.getTop() - 2 * (48 - 40));
    ui.drawTextBlock(picture, 2, 256, ui.getTexts().getStory(god), requester.getLeft(), requester.getTop());
    return requester;
  }
}
