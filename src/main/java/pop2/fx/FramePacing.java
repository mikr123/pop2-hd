package pop2.fx;

import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import pop2.ui.Settings;

/**
 * The frame rate: JavaFX calls the window's frame 60 times a second unless told otherwise before it starts; the window
 * is called at the screen's refresh rate (when faster) and leaves out frames to keep to the frame rate chosen in the
 * game requester (30, 60, 90, 120, 144 or the screen's rate).
 */
final class FramePacing {

  /**
   * JavaFX's pulses per second (read when it starts).
   */
  private static final String PULSE_PROPERTY = "javafx.animation.framerate";

  /**
   * Whether JavaFX waits for the screen before it shows a picture (read when it starts).
   */
  private static final String WAIT_PROPERTY = "prism.vsync";

  private static final double NANOS_PER_SECOND = 1e9;

  /**
   * A frame is drawn once this much of it is due (the pulses come a little early or late).
   */
  private static final double DUE_ENOUGH = 0.75;

  /**
   * Frames owed at most (after a pause the window does not hurry).
   */
  private static final double MOST_OWED = 2;

  private long lastPulseNanos;
  private double framesOwed;

  /**
   * The screen's refresh rate (the fastest screen; JavaFX's 60 when unknown).
   */
  static int findScreenRate() {
    if (GraphicsEnvironment.isHeadless()) {
      return Settings.DEFAULT_FRAME_RATE;
    }
    try {
      int fastest = 0;
      for (final GraphicsDevice device : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
        fastest = Math.max(fastest, device.getDisplayMode().getRefreshRate());
      }
      return fastest > 0 ? fastest : Settings.DEFAULT_FRAME_RATE;
    } catch (UnsupportedOperationException | SecurityException failure) { // (HeadlessException among them)
      return Settings.DEFAULT_FRAME_RATE;
    }
  }

  /**
   * Before JavaFX starts: its pulses at the screen's rate when the screen is faster than 60 (and nothing else was
   * given).
   */
  static void setPulseToScreenRate() {
    if (System.getProperty(PULSE_PROPERTY) != null) {
      return;
    }
    final int rate = findScreenRate();
    if (rate > Settings.DEFAULT_FRAME_RATE) {
      System.setProperty(PULSE_PROPERTY, String.valueOf(rate));
    }
  }

  /**
   * Before JavaFX starts, for the land in 3D: JavaFX would wait for the screen while the graphics card is busy with the
   * land, miss every second picture of the screen that way and halve the frame rate. Without waiting nothing tears, as
   * Windows puts the picture on the screen as a whole.
   */
  static void doNotWaitForScreen() {
    if (System.getProperty(WAIT_PROPERTY) == null) {
      System.setProperty(WAIT_PROPERTY, "false");
    }
  }

  /**
   * Takes the frame that is due at this pulse, for the given frames per second; false: none is. Call it once per pulse:
   * it counts the time passed and the frames taken.
   */
  boolean takeDueFrame(long nowNanos, int framesPerSecond) {
    if (lastPulseNanos == 0) {
      lastPulseNanos = nowNanos;
      return true;
    }
    framesOwed = Math.min(MOST_OWED, framesOwed + (nowNanos - lastPulseNanos) / NANOS_PER_SECOND * framesPerSecond);
    lastPulseNanos = nowNanos;
    if (framesOwed < DUE_ENOUGH) {
      return false;
    }
    framesOwed = Math.max(-1, framesOwed - 1);
    return true;
  }
}
