package pop2.ui;

import java.io.IOException;
import java.util.List;
import pop2.gfx.Picture;

/**
 * The main menu (title picture) with its entries (MenuEntry).
 */
final class MainMenuPage {

  private final Ui ui;
  private final FilesPage files;
  private final PageHost host;

  MainMenuPage(Ui ui, FilesPage files, PageHost host) {
    this.ui = ui;
    this.files = files;
    this.host = host;
  }

  void draw(Picture picture) {
    picture.blitScaled(ui.getTitle(), 0, 0, OriginalScreen.WIDTH, OriginalScreen.HEIGHT);
  }

  /**
   * The tooltip for a point in 640 x 400 coordinates: the lines of the entry under it (null: none).
   */
  List<TooltipLine> getTooltipLines(int x, int y) {
    final MenuEntry entry = MenuEntry.at(x, y);
    return entry == null ? null : Tooltips.getMenuLines(entry.name());
  }

  /**
   * A click in 640 x 400 coordinates; returns false for QUIT TO DESKTOP.
   */
  boolean click(int x, int y) throws IOException {
    final MenuEntry entry = MenuEntry.at(x, y);
    if (entry == null) {
      return true;
    }
    switch (entry) {
      case CREATE_YOUR_DEITY -> host.openDeity(ScreenMode.MENU);
      case CONQUEST_GAME -> host.startConquest();
      case CUSTOM_GAME -> host.startCustom();
      case TWO_PLAYER_GAME -> host.openNetworkPage(); // (over the network)
      case LOAD_GAME -> files.openFromMenu(); // the load requester on a black screen
      case QUIT_TO_DOS -> {
        return false;
      }
    }
    return true;
  }
}
