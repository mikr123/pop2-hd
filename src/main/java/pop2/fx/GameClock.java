package pop2.fx;

import pop2.ui.App;
import pop2.ui.GameScreen;
import pop2.ui.ScreenMode;

/**
 * What is due at each picture of the window: the frames of the program, which run 30 times a second whatever the frame
 * rate, and the ticks of the game at the chosen speed.
 */
final class GameClock {

  private static final double NANOS_PER_SECOND = 1e9;

  private static final int PROGRAM_FRAMES_PER_SECOND = 30;

  /**
   * Frames and ticks owed at most: a slow computer slows the game down.
   */
  private static final double MOST_FRAMES = 2;

  private static final double MOST_TICKS = 4;

  /**
   * A longer time between two pictures (the window was held) counts only this much, in seconds.
   */
  private static final double LONGEST_PICTURE = 0.25;

  /**
   * The water moves on every so many frames of the program, through so many pictures.
   */
  private static final int FRAMES_PER_WATER_STEP = 6;

  private static final int WATER_STEPS = 8;

  private final App app;
  private final FramePacing framePacing = new FramePacing();
  private long lastPictureNanos;

  /**
   * Seconds since the picture before.
   */
  private double seconds;

  private double framesDue;
  private double ticksDue;
  private int frames;

  GameClock(App app) {
    this.app = app;
  }

  /**
   * Takes the picture that is due at this pulse, at the frame rate chosen in the game requester; false: none is.
   */
  boolean takeDueFrame(long nowNanos) {
    return framePacing.takeDueFrame(nowNanos, app.getSettings().getFramesPerSecond());
  }

  /**
   * A picture begins; returns how many frames of the program are due.
   */
  int startFrame(long nowNanos) {
    seconds = lastPictureNanos == 0 ? 0 : Math.min(LONGEST_PICTURE, (nowNanos - lastPictureNanos) / NANOS_PER_SECOND);
    lastPictureNanos = nowNanos;
    framesDue = Math.min(framesDue + PROGRAM_FRAMES_PER_SECOND * seconds, MOST_FRAMES);
    final int due = (int) framesDue;
    framesDue -= due;
    return due;
  }

  void runProgramFrame() {
    app.runFrame();
    frames++;
    if (frames % FRAMES_PER_WATER_STEP == 0) {
      final GameScreen screen = app.getScreen();
      screen.setWaterStep((screen.getWaterStep() + 1) % WATER_STEPS);
    }
  }

  /**
   * The ticks of the game that are due; between two of them the figures are drawn on their way (SMOOTH).
   */
  void runTicks() {
    if (app.isNetworkGame()) {
      app.runNetworkFrame(seconds); // (the two-player game paces its own ticks)
    } else if (app.isRunning() && app.getMode() == ScreenMode.GAME && !app.getControls().isScenarioEditing()) {
      final double ticksPerSecond = app.getScreen().getTickRate(app.getSettings().getTicksPerSecond());
      ticksDue = Math.min(ticksDue + ticksPerSecond * seconds, MOST_TICKS);
      while (ticksDue >= 1.0 && app.isRunning()) {
        app.takeSmoothSnapshot(); // (the positions before the tick)
        app.step();
        ticksDue -= 1.0;
      }
      app.setSmoothAlpha(Math.min(1.0, ticksDue));
    } else {
      ticksDue = 0;
      app.setSmoothAlpha(1.0);
    }
  }
}
