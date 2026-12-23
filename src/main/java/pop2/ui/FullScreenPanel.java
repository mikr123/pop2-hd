package pop2.ui;

import java.util.ArrayList;
import java.util.List;
import pop2.gfx.GameData;
import pop2.gfx.Picture;
import pop2.logic.Command;
import pop2.logic.EffectTables;
import pop2.logic.Game;
import pop2.logic.GameState;
import pop2.logic.Player;
import pop2.logic.Table;

/**
 * The FULL SCREEN panel (01BA:55B4) on the left: four pieces of EMSICON1, the 6 effects of the chosen element, a 64 x
 * 64 map of heights (one point per cell) with the figure dots and the cross of the close-up, the mana gauges of all 36
 * effects (2A47:16C7) and the lit buttons (2A47:0F5B).
 */
final class FullScreenPanel {

  /**
   * (2A47:17A1, 16C7, 0F5B) The panel's pieces, the effect icons, the lit buttons (lo-res x, y, descriptor; picture =
   * descriptor / 6 + 1 of EMSICON1).
   */
  private static final int[][] PIECES = {{0, 0, 0}, {16, 0, 6}, {0, 152, 12}, {16, 152, 18}};

  private static final int[][] EFFECTS = {
    {0, 104, 30}, {16, 104, 36}, {0, 120, 42}, {16, 120, 48}, {0, 136, 54}, {16, 136, 24}
  };
  private static final int[][] LIT = {
    {0, 152, 0},
    {16, 184, 0},
    {0, 184, 270},
    {16, 168, 264},
    {0, 168, 258},
    {16, 152, 252},
    {0, 152, 246},
    {0, 32, 210},
    {16, 32, 216},
    {0, 56, 222},
    {16, 56, 228},
    {0, 80, 234},
    {16, 80, 240}
  };

  /**
   * Fields of a record of LIT and EFFECTS: lo-res x, y, EMSICON1 descriptor.
   */
  private static final int X = 0;

  private static final int Y = 1;
  private static final int DESCRIPTOR = 2;

  /**
   * EMSICON1 descriptors per picture; picture = descriptor / 6 + 1.
   */
  private static final int DESCRIPTORS_PER_PICTURE = 6;

  /**
   * Descriptors of an element's effects: + 30 x the element.
   */
  private static final int DESCRIPTORS_PER_ELEMENT = 30;

  /**
   * The picture for an effect the deity does not have (EMSICON1 descriptor).
   */
  private static final int NO_EFFECT = 0x18;

  /**
   * The lit buttons in LIT: the query, the behaviours, the first element.
   */
  private static final int LIT_QUERY = 2;

  private static final int LIT_JOIN = 3;
  private static final int LIT_FIGHT = 4;
  private static final int LIT_SETTLE = 5;
  private static final int LIT_GO_TO_MAGNET = 6;
  private static final int LIT_FIRST_ELEMENT = 7;

  /**
   * The cross of the close-up in the sprites of the world type.
   */
  private static final int CROSS_SPRITE = 79;

  /**
   * Fields of a record of Table.FULL_SCREEN_GAUGES.
   */
  private static final int GAUGE_X = 0;

  private static final int GAUGE_Y = 1;
  private static final int GAUGE_COLOUR = 2;

  /**
   * A gauge has at most 4 marks; an effect without cost counts 16 units per mark.
   */
  private static final int GAUGE_MARKS = 4;

  private static final int FREE_MARK_COST = 16;

  private static final int EFFECTS_PER_ELEMENT = 6;

  private final Ui ui;
  private final Game game;
  private final GameState gameState;
  private final OverviewMap map;

  FullScreenPanel(Ui ui, Game game, OverviewMap map) {
    this.ui = ui;
    this.game = game;
    this.gameState = game.getGameState();
    this.map = map;
  }

  /**
   * The panel for the human (deity human, its record player); originX, originY: the close-up's corner; tool: the tool
   * 0xB37C.
   */
  void draw(
      Picture target,
      GameData gameData,
      int[] palette,
      int human,
      Player player,
      int originX,
      int originY,
      Command tool) {
    for (final int[] piece : PIECES) {
      blitIcon(target, piece[DESCRIPTOR], piece[X], piece[Y]);
    }
    final int element = gameState.getScreen().getSelectedElement();
    for (int index = 0; index < EFFECTS.length; index++) {
      final int descriptor =
          player.isEffectGiven(EFFECTS_PER_ELEMENT * element + index)
              ? EFFECTS[index][DESCRIPTOR] + DESCRIPTORS_PER_ELEMENT * element
              : NO_EFFECT;
      blitIcon(target, descriptor, EFFECTS[index][X], EFFECTS[index][Y]);
    }
    map.drawPoints(target, palette); // (01BA:56AF, 01BA:7C33)
    if (gameData.isDrawable(CROSS_SPRITE)) { // (01BA:1A6C) the cross of the close-up on the map
      target.blit(gameData.getSprites().get(CROSS_SPRITE), 2 * (originX / 2), 2 * (originY / 2));
    }
    drawGauges(target, palette, human, player);
    for (final int[] button : getLitButtons(player, element, tool)) {
      blitIcon(target, button[DESCRIPTOR], button[X], button[Y]);
    }
  }

  /**
   * (2A47:16C7) The mana gauges of all 36 effects.
   */
  private void drawGauges(Picture target, int[] palette, int human, Player player) {
    final long mana = player.getMana();
    final int[][] gauges = game.getObjectSimulation().getGameTables().getRecords(Table.FULL_SCREEN_GAUGES);
    for (int slot = 0; slot < Table.EFFECT_SLOTS; slot++) {
      if (!player.isEffectGiven(slot)) {
        continue;
      }
      final int[] gauge = gauges[slot];
      final int colourNumber = gauge[GAUGE_COLOUR];
      final int colour = colourNumber < palette.length ? palette[colourNumber] : pop2.gfx.Colour.BLACK;
      final long cost = slot != 0 ? game.getEffects().calculateCost(gameState, human, slot) : 0;
      final long rows = getGaugeMarks(mana, cost);
      for (int mark = 0; mark < rows; mark++) {
        target.fill(colour, 2 * gauge[GAUGE_X], 2 * (gauge[GAUGE_Y] - mark), 2, 2);
      }
    }
  }

  /**
   * (2A47:16C7, 01BA:58D0) How many marks (0 to 4) a mana gauge shows: how often the effect can be paid, compared in
   * cost units (mana / 4, EffectTables.MANA_PER_COST_UNIT); an effect without cost counts 16 units per mark.
   */
  static long getGaugeMarks(long mana, long cost) {
    final long manaUnits = mana / EffectTables.MANA_PER_COST_UNIT;
    final long costUnits = cost / EffectTables.MANA_PER_COST_UNIT;
    return Math.min(manaUnits / (costUnits == 0 ? FREE_MARK_COST : costUnits), GAUGE_MARKS);
  }

  /**
   * (2A47:0F5B) The lit buttons: the query, the behaviour, the chosen element.
   */
  private static List<int[]> getLitButtons(Player player, int group, Command tool) {
    final List<int[]> lit = new ArrayList<>();
    if (tool == Command.QUERY) {
      lit.add(LIT[LIT_QUERY]);
    }
    switch (player.getBehaviour()) {
      case GO_TO_MAGNET -> lit.add(LIT[LIT_GO_TO_MAGNET]);
      case SETTLE -> lit.add(LIT[LIT_SETTLE]);
      case FIGHT -> lit.add(LIT[LIT_FIGHT]);
      case JOIN -> lit.add(LIT[LIT_JOIN]);
      case NONE -> {}
    }
    lit.add(LIT[LIT_FIRST_ELEMENT + group]);
    return lit;
  }

  private void blitIcon(Picture target, int descriptor, int x, int y) {
    final Picture icon = ui.getFullScreenIcon(descriptor / DESCRIPTORS_PER_PICTURE + 1);
    if (icon != null) {
      target.blit(icon, 2 * x, 2 * y);
    }
  }
}
