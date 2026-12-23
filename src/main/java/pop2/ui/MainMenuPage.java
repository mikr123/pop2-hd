package pop2.ui;

import java.io.IOException;
import java.util.List;
import pop2.gfx.Picture;

/**
 * The main menu (title picture): CREATE YOUR DEITY, CONQUEST GAME, CUSTOM GAME, TWO PLAYER GAME, LOAD GAME, QUIT TO
 * DOS.
 */
final class MainMenuPage {

  /**
   * The entries in the 320 x 200 title picture: x from 84 to 236, from y 83 on, 11 rows each.
   */
  private static final int ENTRY_LEFT = 84;

  private static final int ENTRY_RIGHT = 236;
  private static final int ENTRY_TOP = 83;
  private static final int ENTRY_HEIGHT = 11;

  /**
   * The entries of the main menu from top to bottom.
   */
  private enum Entry {

    CREATE_YOUR_DEITY,
    CONQUEST_GAME,
    CUSTOM_GAME,
    TWO_PLAYER_GAME,
    LOAD_GAME,
    QUIT_TO_DOS
  }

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
   * The entry under a point of the 320 x 200 picture, or null.
   */
  private static Entry entryAt(int x, int y) {
    if (x < ENTRY_LEFT || x > ENTRY_RIGHT || y < ENTRY_TOP) {
      return null;
    }
    final int row = (y - ENTRY_TOP) / ENTRY_HEIGHT;
    return row < Entry.values().length ? Entry.values()[row] : null;
  }

  /**
   * The tooltip for a point in 640 x 400 coordinates: the lines of the entry under it (null: none).
   */
  List<TooltipLine> getTooltipLines(int x, int y) {
    final Entry entry = entryAt(Math.floorDiv(x, 2), Math.floorDiv(y, 2));
    return entry == null ? null : Tooltips.getMenuLines(entry.name());
  }

  /**
   * A click in 640 x 400 coordinates; returns false for QUIT TO DOS.
   */
  boolean click(int x, int y) throws IOException {
    final Entry entry = entryAt(x / 2, y / 2);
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
