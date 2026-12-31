package pop2.ui;

import java.util.List;
import pop2.gfx.Colour;
import pop2.gfx.Picture;
import pop2.logic.CodeTable;
import pop2.logic.ExeSegment;
import pop2.logic.ExeTable;
import pop2.logic.Game;
import pop2.logic.GameState;
import pop2.logic.Player;
import pop2.logic.Table;

/**
 * The panel of the original's normal layout: the effect icons of the chosen element, the lit buttons and the mana
 * gauges.
 */
final class NormalPanel {

  /**
   * Fields of a record of Table.PANEL_GAUGES and Table.FULL_SCREEN_GAUGES.
   */
  private static final int GAUGE_X = 0;

  private static final int GAUGE_Y = 1;

  private static final int GAUGE_COLOUR = 2;

  private final Game game;
  private final GameState gameState;
  private final WorldPictures pictures;
  private final int[] iconOfSlot = new int[Table.EFFECT_SLOTS];
  private final List<int[]> gauges;

  NormalPanel(Game game, WorldPictures pictures, byte[] exe) {
    this.game = game;
    this.gameState = game.getGameState();
    this.pictures = pictures;
    final int codeBase = ExeSegment.CODE.getFileOffset(exe);
    for (int slot = 0; slot < Table.EFFECT_SLOTS; slot++) {
      // (entry / 6 + 1 = EMSICONS sprite)
      iconOfSlot[slot] = ExeTable.getEntry(exe, codeBase, CodeTable.ICON_OF_SLOT, slot) / 6 + 1;
    }
    // 01BA:58D0: the mana gauges beside the effect icons, (x, y, colour) in lo-res units
    gauges = List.of(game.getObjectSimulation().getGameTables().getRecords(Table.PANEL_GAUGES));
  }

  void drawIcons(Picture target, Player player) {
    // the effects of the chosen element (0xB366 = 2 x group): 5 icons from (54, 304)
    final int group = gameState.getScreen().getSelectedElement();
    for (int iconIndex = 0; iconIndex < 5; iconIndex++) {
      final int slot = 6 * group + iconIndex;
      final int icon = player.isEffectGiven(slot) ? iconOfSlot[slot] : 1;
      blitIcon(target, icon, 54 + 32 * iconIndex, 304 + 16 * iconIndex);
    }
    // (01BA:6450) the chosen element and the deity's behaviour, lit
    blitIcon(target, 32 + group, 2 * (43 + 16 * group), 2 * (137 + 8 * group));
    final int[] lit = // icon, x, y
        switch (player.getBehaviour()) {
          case GO_TO_MAGNET -> new int[] {38, 207, 189};
          case SETTLE -> new int[] {39, 223, 181};
          case FIGHT -> new int[] {40, 239, 173};
          case JOIN -> new int[] {41, 255, 165};
          case NONE -> null;
        };
    if (lit != null) {
      blitIcon(target, lit[0], 2 * lit[1], 2 * lit[2]);
    }
  }

  private void blitIcon(Picture target, int icon, int x, int y) {
    final Picture picture = pictures.getIcon(icon);
    if (picture != null) {
      target.blit(picture, x, y);
    }
  }

  private int getColour(int number) {
    final int[] palette = pictures.getPalette();
    return number < palette.length ? palette[number] : Colour.BLACK;
  }

  void drawGauges(Picture target, Player player) {
    final int human = gameState.getScreen().getPlayedDeity();
    final long mana = player.getMana();
    for (int iconIndex = 0; iconIndex < gauges.size(); iconIndex++) {
      if (!player.isEffectGiven(iconIndex)) {
        continue;
      }
      final long cost = iconIndex != 0 ? game.getEffects().calculateCost(gameState, human, iconIndex) : 0;
      final long rows = FullScreenPanel.getGaugeMarks(mana, cost);
      final int[] gauge = gauges.get(iconIndex);
      for (int mark = 0; mark < rows; mark++) {
        target.fill(getColour(gauge[GAUGE_COLOUR]), 2 * gauge[GAUGE_X], 2 * (gauge[GAUGE_Y] - mark), 2, 2);
      }
    }
  }
}
