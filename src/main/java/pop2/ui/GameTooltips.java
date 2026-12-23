package pop2.ui;

import java.util.ArrayList;
import java.util.List;
import pop2.logic.Game;
import pop2.logic.GameState;
import pop2.logic.Player;
import pop2.logic.ScreenLayout;
import pop2.logic.Table;

/**
 * The tooltips of the game screen: buttons, map, elements and effects.
 */
final class GameTooltips {

  /**
   * Six effects per element.
   */
  private static final int EFFECTS_PER_ELEMENT = 6;

  private final Controls controls;
  private final Game game;
  private final GameState gameState;

  /**
   * The original's texts (the effect names in the language of the texts).
   */
  private final Texts texts;

  GameTooltips(Controls controls, Game game, Texts texts) {
    this.controls = controls;
    this.texts = texts;
    this.game = game;
    this.gameState = game.getGameState();
  }

  /**
   * The lines for point (x, y) of the game's canvas (null: none).
   */
  List<TooltipLine> getLines(int x, int y, int human) {
    final PanelTarget hit = controls.getHoverTarget(Math.floorDiv(x, 2), Math.floorDiv(y, 2));
    if (hit == null) {
      return null;
    }
    if (hit.kind() == PanelTarget.Kind.BUTTON) {
      return Tooltips.getButtonLines(hit.index());
    }
    if (hit.kind() == PanelTarget.Kind.MAP) {
      return Tooltips.getMapLines(hit.index() == ScreenLayout.NORMAL.getCode());
    }
    final Player player = gameState.getPlayer(human <= 2 ? human : 0);
    if (hit.isElement()) {
      final List<String> given = new ArrayList<>();
      for (int index = 0; index < EFFECTS_PER_ELEMENT; index++) {
        final int slot = EFFECTS_PER_ELEMENT * hit.index() + index;
        if (!texts.getEffectName(slot).isEmpty() && player.isEffectGiven(slot)) {
          given.add(texts.getEffectName(slot));
        }
      }
      return Tooltips.getElementLines(hit.index(), given);
    }
    final int slot = EFFECTS_PER_ELEMENT * gameState.getScreen().getSelectedElement() + hit.index();
    if (!(0 <= slot && slot < Table.EFFECT_SLOTS) || texts.getEffectName(slot).isEmpty()) {
      return null;
    }
    return Tooltips.getEffectLines(
        texts.getEffectName(slot),
        game.getEffects().calculateCost(gameState, human, slot),
        player.getMana(),
        player.isEffectGiven(slot),
        slot,
        gameState.getProgress().isPaintMode());
  }
}
