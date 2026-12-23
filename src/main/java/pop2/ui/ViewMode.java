package pop2.ui;

/**
 * How much of the land the game screen shows: as in the original, or more of it on a bigger surface (VIEW in the game
 * requester).
 */
public enum ViewMode {

  /**
   * 640 x 400, as the original.
   */
  ORIGINAL(0),
  /**
   * Half the screen (never smaller than 640 x 400).
   */
  LARGE(2),
  /**
   * The whole screen.
   */
  MAXIMUM(1);

  /**
   * The screen size is divided by this (0: the original's size).
   */
  private final int divisor;

  ViewMode(int divisor) {
    this.divisor = divisor;
  }

  /**
   * The next mode, as one click on VIEW switches it.
   */
  ViewMode next() {
    return values()[(ordinal() + 1) % values().length];
  }

  /**
   * The canvas for a screen of the given size.
   */
  SurfaceSize getCanvasSize(int screenWidth, int screenHeight) {
    if (divisor == 0) {
      return new SurfaceSize(OriginalScreen.WIDTH, OriginalScreen.HEIGHT);
    }
    return new SurfaceSize(
        Math.max(OriginalScreen.WIDTH, screenWidth / divisor), Math.max(OriginalScreen.HEIGHT, screenHeight / divisor));
  }

  /**
   * The mode of the given name (as written in PROTO.CFG), or null.
   */
  static ViewMode of(String name) {
    for (final ViewMode mode : values()) {
      if (mode.name().equals(name)) {
        return mode;
      }
    }
    return null;
  }
}
