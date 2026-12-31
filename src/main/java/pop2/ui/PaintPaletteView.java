package pop2.ui;

import static pop2.ui.OriginalScreen.WIDTH;

import pop2.gfx.Picture;
import pop2.logic.GameState;
import pop2.logic.PaintTool;
import pop2.logic.ScenarioEvent;

/**
 * Draws the palette of the paint mode, with the rows of the scenario editor.
 */
final class PaintPaletteView {

  private final Ui ui;
  private final GameState gameState;
  private final ScenarioEditor scenario;

  /**
   * As drawn last (null: not shown).
   */
  private Requester shown;

  PaintPaletteView(Ui ui, GameState gameState) {
    this.ui = ui;
    this.gameState = gameState;
    scenario = new ScenarioEditor(gameState);
  }

  /**
   * Draws it in the paint mode, so that it ends at x = right.
   */
  void draw(Picture target, int right) {
    shown = gameState.getProgress().isPaintMode() ? drawRequester(target, right) : null;
  }

  void hide() {
    shown = null;
  }

  Requester getShown() {
    return shown;
  }

  ScenarioEditor getScenario() {
    return scenario;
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
  private Requester drawRequester(Picture target, int right) {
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
}
