package pop2.gfx;

/**
 * Who draws the next picture, and when: the processor at once, the processor later on all its cores, or the graphics
 * card.
 */
public enum FrameDrawing {

  /**
   * Drawn at once, point by point (as always without the window).
   */
  DIRECT,
  /**
   * Noted, then drawn here in horizontal bands at the same time on all cores of the processor, when the points are
   * needed (the same points as DIRECT).
   */
  BANDS,
  /**
   * Noted for the graphics card (GPU ACCELERATED).
   */
  GPU
}
