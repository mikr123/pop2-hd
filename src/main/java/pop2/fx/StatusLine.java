package pop2.fx;

import pop2.logic.Game;
import pop2.logic.ObjectCounts;
import pop2.text.Text;
import pop2.ui.App;
import pop2.ui.ScreenMode;

/**
 * The line under the picture: tick, speed, how many houses and walkers there are, and the program's messages.
 */
final class StatusLine {

  private StatusLine() {
  }

  static String create(App app) {
    if (app.getMode() != ScreenMode.GAME && app.getMode() != ScreenMode.RESULT) {
      return " " + app.getNote();
    }
    final ObjectCounts counts = app.getGame().getObjectCounts();
    final Game.Result result = app.getGame().getResult();
    return Text.format(
        "status.line",
        app.getGame().getGameState().getProgress().getShortTick(),
        app.isRunning() || result != null ? "" : Text.get("status.pause"),
        app.getScreen().getTickRate(app.getSettings().getTicksPerSecond()),
        counts.houses(),
        counts.walkers(),
        app.getScreen().getMessage(),
        app.getNote());
  }
}
