package pop2.ui;

import java.util.ArrayList;
import java.util.List;
import pop2.gfx.Picture;
import pop2.logic.Game;

/**
 * The result requester at the end of a level: who won, after how many days, the statistics and the score.
 */
final class ResultPage {

  private final Ui ui;
  private final Game game;

  ResultPage(Ui ui, Game game) {
    this.ui = ui;
    this.game = game;
  }

  /**
   * Draws the requester; returns it.
   */
  Requester draw(Picture picture) {
    final Requester requester = ui.getRequester("result");
    final Game.Result result = game.getResult();
    final List<Object> values = new ArrayList<>();
    values.add(ui.getTexts().getSide(result.loser() != 1 ? 0 : 1));
    values.add(ui.getTexts().getDays(result.days()));
    for (final long[] line : result.statistics()) {
      values.add(line[0]);
      values.add(line[1]);
    }
    values.add(result.score());
    ui.drawRequester(picture, requester, Ui.Values.NONE.withFields(values.toArray()));
    return requester;
  }

  /**
   * Whether a click on the shown requester hits OK.
   */
  static boolean isOk(Requester shown, int x, int y) {
    return shown != null && "OK".equals(shown.getLabelAt(x, y));
  }
}
