package pop2.gfx;

import java.nio.ByteBuffer;

/**
 * Draws the land of a close-up in 3D, on a thread of its own. The program works without one: then the land consists of
 * the original's blocks. Found with java.util.ServiceLoader. All methods are called by the thread of the window.
 */
public interface LandEngine {

  /**
   * Begins to start the engine; it gets ready in the background.
   */
  void start();

  /**
   * Whether the engine can show a scene without a long wait. Never when it could not start.
   */
  boolean isReady();

  /**
   * Whether the engine could not start or gave up.
   */
  boolean isFailed();

  /**
   * Whether the engine shows such a thing by itself. The scene then has no pictures of it.
   */
  boolean isModelled(LandScene.Body body);

  /**
   * As long as the engine is not ready: gives it a scene to get ready with.
   */
  void prepare(LandScene scene, HighRes highRes);

  /**
   * Takes a scene to draw it, and returns the latest picture finished, usually that of the scene before; null when
   * drawing failed.
   *
   * @param highRes the hi-res versions of the pictures, or null
   * @param pixelsPerPoint points of the screen per point of the picture the scene belongs to
   */
  Image show(LandScene scene, HighRes highRes, double pixelsPerPoint);

  void stop();

  /**
   * A finished picture of the land, see-through around it.
   *
   * @param pixels blue, green, red, alpha for each point of the screen, the colours multiplied by the alpha; they stay
   *     unchanged until show was called twice more
   * @param left where the picture lies on the whole one, in points of the screen
   */
  record Image(ByteBuffer pixels, int left, int top, int width, int height) {
  }
}
