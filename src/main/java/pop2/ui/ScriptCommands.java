package pop2.ui;

import java.nio.file.Path;
import pop2.logic.Deity;

/**
 * What the headless script (pop2.tools.Script) does on the screens besides clicks and keys: raise / lower and cast as
 * in the developer view, move the close-up, save, type a special code, step the progress picture.
 */
public final class ScriptCommands {

  private final GameScreen screen;
  private final DeveloperView developer;
  private final ProgressPage progressPage;
  private final BattlePage battle;
  private final OptionsPage options;
  private final Deity deity;

  ScriptCommands(
      GameScreen screen,
      DeveloperView developer,
      ProgressPage progressPage,
      BattlePage battle,
      OptionsPage options,
      Deity deity) {
    this.screen = screen;
    this.developer = developer;
    this.progressPage = progressPage;
    this.battle = battle;
    this.options = options;
    this.deity = deity;
  }

  /**
   * Raise / lower a corner point as in the developer view; outside it the land rule of the original's close-up applies.
   * Returns the message.
   */
  public String changeLand(int x, int y, boolean up) {
    return developer.changeLand(x, y, up, !screen.getMapView().isDeveloperView());
  }

  /**
   * An effect by its name (spaces left out, or its last word) for deity 1; returns the message.
   */
  public String cast(String name, int x, int y, int direction) {
    return developer.cast(name, x, y, direction);
  }

  /**
   * The close-up's corner (kept on the map), for the command "view X Y".
   */
  public void moveViewTo(int x, int y) {
    screen.getMapView().moveTo(x, y);
  }

  /**
   * The game into a file (null: NAME_EDIT.GAM as the developer view's S); returns its name or the failure.
   */
  public String save(String path) {
    return path != null ? developer.save(Path.of(path)) : developer.save();
  }

  /**
   * The line of the developer view and the status bar.
   */
  public String getMessage() {
    return screen.getMessage();
  }

  public Deity getDeity() {
    return deity;
  }

  /**
   * The field being typed in emptied (the world name of the battle screen).
   */
  public void clearField() {
    battle.clearWorldName();
  }

  /**
   * A special code typed into GAME OPTIONS.
   */
  public void enterSpecialCode(String code) {
    options.enterSpecialCode(code);
  }

  /**
   * One step of the progress picture.
   */
  public void stepProgress() {
    progressPage.step();
  }

  /**
   * The progress picture's state as text (null: none).
   */
  public String describeProgress() {
    return progressPage.describe();
  }
}
