package pop2.ui;

import java.util.ArrayList;
import java.util.List;
import pop2.gfx.HighRes;
import pop2.gfx.Picture;
import pop2.logic.Bits;
import pop2.logic.Deity;
import pop2.logic.Game;
import pop2.logic.GameState;
import pop2.logic.LandNote;
import pop2.logic.LevelBuilder;
import pop2.logic.Position;
import pop2.logic.Table;

/**
 * The progress picture after a won conquest level (125C:9C30): the land changes of the level are noted while it is
 * played and replayed on the picture.
 */
final class ProgressPage {

  /**
   * (125C:9C30) One award per 13,000 points, at most 5.
   */
  private static final int SCORE_PER_AWARD = 13_000;

  private static final int MAX_AWARDS = 5;

  /**
   * The original's loop waits 4 ticks of its 72.8 Hz timer per step; the program draws 30 frames per second.
   */
  private static final double STEPS_PER_FRAME = 72.8 / 4 / 30.0;

  /**
   * The judge's face: one per 32 levels.
   */
  private static final int LEVELS_PER_JUDGE = 32;

  private static final int LAST_JUDGE = 31;

  private final Game game;
  private final GameState gameState;
  private final Ui ui;
  private final Deity deity;
  private final java.nio.file.Path gameDir;
  private final GameSound sound;

  /**
   * The land changes of the level so far.
   */
  private final List<LandNote> replay = new ArrayList<>();

  /**
   * The picture (null: not started).
   */
  private Progress progress;

  /**
   * Steps due (part of a step left from the frames before).
   */
  private double stepsDue;

  ProgressPage(Game game, Ui ui, Deity deity, java.nio.file.Path gameDir, GameSound sound) {
    this.game = game;
    this.gameState = game.getGameState();
    this.ui = ui;
    this.deity = deity;
    this.gameDir = gameDir;
    this.sound = sound;
  }

  /**
   * After a tick: the original notes every land cell it redraws on the overview map during a level (x, y, tile; at most
   * 2222, 01BA:39DE). (01BA:7C7A) When the people of deity 1 (player 1 +4) add up to 0, the notes start again.
   */
  void recordLand() {
    for (final LandNote entry : game.getWorld().getLandLog()) {
      if (replay.size() >= Progress.REPLAY_MAX) {
        break;
      }
      replay.add(entry);
    }
    game.getWorld().getLandLog().clear();
    if (gameState.getPlayer(1).getPopulation() == 0) {
      replay.clear();
    }
  }

  /**
   * A level begins: no land changes noted yet.
   */
  void clearLandNotes() {
    replay.clear();
    game.getWorld().getLandLog().clear();
  }

  /**
   * (125C:9C30) The picture for the level won: the landscape again from its seed (0xB388) on a copy of the data (the
   * original writes it into the real cells; the next level is built from scratch anyway).
   */
  void start(Game.Result result, int level) {
    final int newLevel = result.nextLevel() != null ? result.nextLevel() : level;
    final int points = (int) Math.min(Math.min(result.score(), Bits.WORD_MAX) / SCORE_PER_AWARD, MAX_AWARDS);
    final byte[] saved = gameState.toImage();
    gameState.getRandom().setState(gameState.getLevel().getSeed());
    new LevelBuilder(game).buildLandscape();
    final byte[] land = gameState.getLandMap().toBytes();
    gameState.loadImage(saved);
    game.getWorld().updateHeightsFromCells(0, 0, Position.MAP_CELLS, Position.MAP_CELLS);
    final int[] landTable = game.getObjectSimulation().getGameTables().getEntries(Table.LAND_DATA);
    progress =
        new Progress(
            gameDir,
            landTable,
            deity.getParts(),
            ui.getTexts().getGodFace(Math.min(newLevel / LEVELS_PER_JUDGE, LAST_JUDGE)),
            newLevel,
            points,
            land,
            new ArrayList<>(replay));
    stepsDue = 0;
  }

  /**
   * One frame of the program (30 per second): the steps of the original's pace.
   */
  void frame() {
    if (progress == null) {
      return;
    }
    stepsDue += STEPS_PER_FRAME;
    while (stepsDue >= 1.0) {
      step();
      stepsDue -= 1.0;
    }
  }

  /**
   * One step of the animation; every flash of the hand plays sound 8.
   */
  void step() {
    if (progress == null) {
      return;
    }
    progress.step();
    if (sound.isOn()) {
      for (final int number : progress.getSounds()) {
        sound.play(number);
      }
    }
  }

  /**
   * For a window that draws the picture itself (null: none).
   */
  Judgement getJudgement(HighRes highRes) {
    final int[] tileClass = game.getObjectSimulation().getGameTables().getEntries(Table.TILE_CLASS);
    return progress == null ? null : progress.getJudgement(highRes, tileClass);
  }

  void draw(Picture picture, HighRes highRes) {
    if (progress == null) {
      return;
    }
    if (picture.isHighRes()) {
      progress.drawLayers(picture, highRes);
    } else {
      progress.draw(picture);
    }
  }

  /**
   * The picture's state as text (null: none).
   */
  String describe() {
    return progress == null ? null : progress.describe();
  }
}
