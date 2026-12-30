package pop2.ui;

import pop2.logic.Bits;
import pop2.logic.Command;
import pop2.logic.Game;
import pop2.logic.GameState;
import pop2.logic.PaintTool;
import pop2.logic.Player;
import pop2.text.Text;

/**
 * What a click on the palette of the paint mode does: 1 - 4 choose a tool (0xB340 = 2 k; again: none), 5 / 6 change the
 * human's mana by 8000 (not below 0), 7 / 8 that of the other deity, 9 is LANDSCAPE (command 122), 10 NEW MAP (command
 * 106); with correction 67 the scenario editor's rows follow from 11 on. In the original at 125C:08CA ff.
 */
final class PaintPalette {

  /**
   * The palette's hotspots.
   */
  private static final int LAST_TOOL = 4;

  private static final int HUMAN_MANA_UP = 5;
  private static final int HUMAN_MANA_DOWN = 6;
  private static final int OTHER_MANA_UP = 7;
  private static final int OTHER_MANA_DOWN = 8;
  private static final int LANDSCAPE = 9;
  private static final int NEW_MAP = 10;

  /**
   * One click on a mana arrow.
   */
  private static final int MANA_STEP = 8000;

  private final GameScreen screen;
  private final Game game;
  private final GameState gameState;

  PaintPalette(GameScreen screen) {
    this.screen = screen;
    this.game = screen.getGame();
    this.gameState = screen.getGameState();
  }

  /**
   * A click at a lo-res point of the palette as drawn last; false when it is not shown or the click misses it.
   */
  boolean click(int lowResX, int lowResY, int human) {
    final Requester requester = screen.getPaintPalette().getShown();
    if (!gameState.getProgress().isPaintMode() || requester == null) {
      return false;
    }
    final int hotspot = requester.getHotspot(2 * lowResX, 2 * lowResY);
    if (hotspot == 0) {
      return false;
    }
    if (hotspot <= LAST_TOOL) {
      final PaintTool clicked = PaintTool.values()[hotspot - 1];
      final PaintTool now = gameState.getScreen().getPaintTool() == clicked ? null : clicked;
      gameState.getScreen().setPaintTool(now);
      screen.setMessage(
          Text.format("msg.paintTool", now != null ? Game.getEffectLabel(now.getCommand()) : Text.get("msg.none")));
    } else if (hotspot <= OTHER_MANA_DOWN) {
      final int deity = hotspot <= HUMAN_MANA_DOWN ? human : (human == 1 ? 2 : 1);
      final Player player = gameState.getPlayer(deity);
      final boolean up = hotspot == HUMAN_MANA_UP || hotspot == OTHER_MANA_UP;
      final long mana = (int) player.getMana() + (up ? MANA_STEP : -MANA_STEP);
      player.setMana(Bits.unsigned32(Math.max(mana, 0)));
      screen.setMessage(Text.format("msg.deityMana", deity, Math.max(mana, 0)));
    } else if (hotspot == LANDSCAPE) {
      game.queueCommand(human, Command.LANDSCAPE, 0, 0);
    } else if (hotspot == NEW_MAP) {
      game.queueCommand(human, Command.NEW_MAP, 0, 0);
    } else if (pop2.logic.Fixes.isActive(67)) {
      screen.setMessage(screen.getPaintPalette().getScenario().click(hotspot));
    }
    return true;
  }
}
