package pop2.ui;

import pop2.gfx.HighRes;

/**
 * The screen (full screen) or window the game is shown on: its size, how fine it shows the surfaces, and the hi-res
 * pictures drawn for it.
 */
public final class Display {

  /**
   * Surfaces are drawn at most this many times larger.
   */
  private static final int MAX_HI_RES_SCALE = 4;

  /**
   * The window's size in window points.
   */
  private int width = 1024;

  private int height = 768;

  /**
   * How wide the 640 x 400 screens appear, in window points.
   */
  private int originalScreenWidth = 1024;

  /**
   * Physical screen points per window point (a scaled desktop).
   */
  private double scale = 1.0;

  /**
   * Hi-res pictures (null: none).
   */
  private HighRes highRes;

  /**
   * The hi-res pictures are shown (the switch HIGH RES in the game requester).
   */
  private boolean highResShown = true;

  int getWidth() {
    return width;
  }

  int getHeight() {
    return height;
  }

  /**
   * The window's size: VIEW LARGE / MAXIMUM take half of it / all of it.
   */
  public void setSize(int width, int height) {
    this.width = width;
    this.height = height;
  }

  public void setOriginalScreenWidth(int originalScreenWidth) {
    this.originalScreenWidth = originalScreenWidth;
  }

  public void setScale(double scale) {
    this.scale = scale;
  }

  /**
   * The hi-res pictures to draw with; null when there are none or they are switched off.
   */
  HighRes getHighRes() {
    return highResShown ? highRes : null;
  }

  void setHighResShown(boolean shown) {
    highResShown = shown;
  }

  void setHighRes(HighRes highRes) {
    this.highRes = highRes;
  }

  /**
   * How many times larger than canvasWidth x canvasHeight a surface is drawn: as large as it appears on the screen (the
   * 640 x 400 screens: originalScreenWidth wide), at most 4; 1 without hi-res pictures.
   */
  int getHiResScale(int canvasWidth, int canvasHeight) {
    if (getHighRes() == null) {
      return 1;
    }
    final int shown =
        canvasWidth == OriginalScreen.WIDTH && canvasHeight == OriginalScreen.HEIGHT
            ? originalScreenWidth
            : getFittedArea(canvasWidth, canvasHeight).width();
    final int shownPoints = (int) (shown * scale);
    return Math.max(1, Math.min(MAX_HI_RES_SCALE, -Math.floorDiv(-shownPoints, canvasWidth)));
  }

  /**
   * Where a surface of canvasWidth x canvasHeight goes on the screen: as large as it fits, same proportions, centred.
   */
  private ScreenArea getFittedArea(int canvasWidth, int canvasHeight) {
    final double factor = Math.min(width / (double) canvasWidth, height / (double) canvasHeight);
    final int fittedWidth = (int) (canvasWidth * factor);
    final int fittedHeight = (int) (canvasHeight * factor);
    return new ScreenArea((width - fittedWidth) / 2, (height - fittedHeight) / 2, fittedWidth, fittedHeight);
  }

  /**
   * The drawing surface of the game screen for a VIEW mode.
   */
  SurfaceSize getCanvasSize(ViewMode viewMode) {
    return viewMode.getCanvasSize(width, height);
  }

  /**
   * The whole window as a surface (the developer view).
   */
  SurfaceSize getSize() {
    return new SurfaceSize(width, height);
  }
}
