package pop2.ui;

import static pop2.ui.OriginalScreen.WIDTH;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import pop2.gfx.GameData;
import pop2.gfx.LogicPoint;
import pop2.gfx.Picture;
import pop2.gfx.ViewRender;
import pop2.logic.CodeTable;
import pop2.logic.Figure;
import pop2.logic.GameState;
import pop2.logic.Sequence;

/**
 * The colosseum of the normal layout: the spectators of both deities and the queried figure with its weapons symbol and
 * its people as flags on the poles.
 */
final class Colosseum {

  /**
   * (01BA:57D2) Where the queried figure and its weapons symbol stand (lo-res).
   */
  private static final int FIGURE_X = 282;

  private static final int FIGURE_Y = 42;
  private static final int WEAPONS_X = 254;
  private static final int WEAPONS_Y = 47;

  /**
   * The weapons symbols go up to strength 15.
   */
  private static final int MAX_WEAPONS = 15;

  /**
   * One flag per hexadecimal digit of the people.
   */
  private static final int DIGIT_BITS = 4;

  private static final int DIGIT_MASK = (1 << DIGIT_BITS) - 1;

  private final GameState gameState;
  private final Crowd crowd;

  /**
   * The background's colour numbers (the spectators are composed over them).
   */
  private final byte[] backgroundIndices;

  Colosseum(GameState gameState, Path gameDir, byte[] exe, byte[] backgroundIndices) {
    this.gameState = gameState;
    this.crowd = new Crowd(gameDir, exe);
    this.backgroundIndices = backgroundIndices;
  }

  /**
   * The spectators, composed in colour numbers over the background; mouseX, mouseY: the mouse on the 320 x 200 screen.
   */
  void drawCrowd(Picture target, int[] palette, int mouseX, int mouseY) {
    final long[] populations = {gameState.getPlayer(1).getPopulation(), gameState.getPlayer(2).getPopulation()};
    final Map<Integer, Integer> colours =
        crowd.compose(populations, mouseX, mouseY, gameState.getProgress().getShortTick(), backgroundIndices);
    for (final Map.Entry<Integer, Integer> pixel : colours.entrySet()) {
      target.setPixel(pixel.getKey() % WIDTH, pixel.getKey() / WIDTH, palette[pixel.getValue()]);
    }
  }

  /**
   * (01BA:57D2) The queried figure at lo-res (282, 42), its weapons symbol (sequence 0x140 + table 01BA:2DAA[+0x19]) at
   * (254, 47), and its people as flags on the poles: one flag per hexadecimal digit (lowest first, code table
   * 01BA:2E50), lowered by the digit's value; none once the remaining number is 0. (01BA:577E) The paint mode shows its
   * palette there instead.
   */
  void drawFigure(Picture target, GameData gameData) {
    if (gameState.getProgress().isPaintMode()
        || !(gameState.getScreen().getShownFigure() instanceof Figure queried)
        || !queried.isExisting()
        || queried.getOwner() == 0) {
      return;
    }
    final int tick = gameState.getProgress().getShortTick();
    final List<ViewRender.Draw> draws =
        ViewRender.figureDraws(gameData, queried, new LogicPoint(FIGURE_X, FIGURE_Y), tick);
    final int weapons = Math.min(queried.getStrength(), MAX_WEAPONS);
    draws.addAll(
        ViewRender.sequenceDraws(
            gameData,
            Sequence.WEAPONS + gameData.getEntry(CodeTable.WEAPON_SEQUENCE, weapons),
            new LogicPoint(WEAPONS_X, WEAPONS_Y)));
    long people = queried.getPeople();
    for (int pole = 0; pole < CodeTable.FLAG_POLES.getCount() && people != 0; pole++) {
      final int flagX = gameData.getEntry(CodeTable.FLAG_POLES, pole, 0);
      final int flagY = gameData.getEntry(CodeTable.FLAG_POLES, pole, 1);
      draws.add(
          new ViewRender.Draw(ViewRender.COLOSSEUM_FLAG, 2 * flagX, 2 * (flagY - (int) (people & DIGIT_MASK)), -1));
      people >>>= DIGIT_BITS;
    }
    for (final ViewRender.Draw draw : draws) {
      if (gameData.isDrawable(draw.sprite())) {
        target.blit(gameData.getSprites().get(draw.sprite()), draw.x(), draw.y());
      }
    }
  }
}
