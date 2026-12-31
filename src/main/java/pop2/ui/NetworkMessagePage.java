package pop2.ui;

import pop2.gfx.Picture;

/**
 * The requester for the end of a two-player game: the original's of LANDSCAPES ARE INCOMPATIBLE / RETURNING TO ONE
 * PLAYER, with the reason in its first line.
 */
final class NetworkMessagePage {

  private static final String TEMPLATE = "message";

  private final Ui ui;
  private String message = "";

  NetworkMessagePage(Ui ui) {
    this.ui = ui;
  }

  void open(String reason) {
    message = reason;
  }

  Requester draw(Picture picture) {
    final Requester requester = ui.getRequester(TEMPLATE);
    ui.drawRequester(picture, requester, Ui.Values.NONE.withFields(message));
    return requester;
  }

  boolean isOk(int x, int y) {
    return ui.getRequester(TEMPLATE).getHotspot(x, y) != 0;
  }
}
