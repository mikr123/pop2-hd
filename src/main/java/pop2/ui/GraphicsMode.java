package pop2.ui;

import pop2.gfx.FrameDrawing;
import pop2.gfx.LandEngine;

/**
 * Who draws the pictures and in which look: what the player has chosen, as far as the window can do it.
 */
final class GraphicsMode {

  private final Settings settings;

  /**
   * The window can draw on the graphics card (GPU ACCELERATED; the comparisons draw here).
   */
  private boolean gpuAvailable;

  /**
   * Without the graphics card the pictures are noted and drawn in bands on all cores of the processor (the same points;
   * the window does so, the comparisons only with PARALLEL=1).
   */
  private boolean drawingInBands;

  /**
   * Draws the land in 3D (null: the window has no engine for it).
   */
  private LandEngine landEngine;

  GraphicsMode(Settings settings) {
    this.settings = settings;
  }

  void setGpuAvailable(boolean available) {
    gpuAvailable = available;
  }

  void setDrawingInBands(boolean inBands) {
    drawingInBands = inBands;
  }

  LandEngine getLandEngine() {
    return landEngine;
  }

  void setLandEngine(LandEngine engine) {
    landEngine = engine;
    settings.setLand3dAvailable(engine != null);
  }

  void stopLandEngine() {
    if (landEngine != null) {
      landEngine.stop();
    }
  }

  /**
   * The pictures of this frame are noted for the graphics card.
   */
  boolean isGpuDrawing() {
    return gpuAvailable && (settings.isGpuOn() || isLand3dWanted());
  }

  /**
   * The painted look of the menus and symbols goes with the land in 3D and with the hi-res pictures; without both,
   * everything looks as in the original.
   */
  boolean isPaintedLookWanted() {
    return isLand3dWanted() || settings.isHighResOn();
  }

  boolean isLand3dWanted() {
    return settings.isLand3dOn() && !landEngine.isFailed();
  }

  /**
   * How the pictures of this frame are drawn.
   */
  FrameDrawing getFrameDrawing() {
    if (isGpuDrawing()) {
      return FrameDrawing.GPU;
    }
    return drawingInBands ? FrameDrawing.BANDS : FrameDrawing.DIRECT;
  }
}
