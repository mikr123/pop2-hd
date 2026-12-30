package pop2.ui;

import pop2.gfx.Picture;

/**
 * The help requester of an effect.
 */
final class HelpPage {

  private final Ui ui;
  private int slot;

  HelpPage(Ui ui) {
    this.ui = ui;
  }

  void open(int effectSlot) {
    slot = effectSlot;
  }

  Requester draw(Picture picture) {
    return ui.drawHelp(picture, slot);
  }

  boolean isOk(int x, int y) {
    return ui.getRequester("help").getHotspot(x, y) != 0;
  }
}
