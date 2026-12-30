package pop2.fx;

import java.nio.ByteBuffer;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.PixelBuffer;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import pop2.gfx.DrawCommand;
import pop2.gfx.LandEngine;

/**
 * LAND IN 3D: puts the pictures of the engine (pop2.gfx.LandEngine) on the canvas. They reach the graphics card through
 * the buffers the engine writes them to, without a copy.
 */
final class LandLayer {

  private record Shared(PixelBuffer<ByteBuffer> buffer, WritableImage image) {
  }

  /**
   * The engine writes to a few buffers in turn.
   */
  private final Map<ByteBuffer, Shared> images = new IdentityHashMap<>();

  /**
   * The engine, already getting ready; null when the program was built without one or JavaFX cannot share buffers.
   */
  static LandEngine startEngine() {
    if (!JavaFxVersion.isBufferShareable()) {
      return null;
    }
    try {
      final Iterator<LandEngine> found = ServiceLoader.load(LandEngine.class).iterator();
      if (!found.hasNext()) {
        return null;
      }
      final LandEngine engine = found.next();
      engine.start();
      return engine;
    } catch (ServiceConfigurationError failure) {
      System.err.println("land in 3D not available: " + failure);
      return null;
    }
  }

  /**
   * factor: canvas points per point of the picture; outputScale: points of the screen per canvas point.
   */
  void draw(GraphicsContext graphics, DrawCommand command, double factor, double outputScale) {
    final DrawCommand.Land land = command.getLand();
    final LandEngine.Image picture =
        land.engine().show(land.scene(), command.getTarget().getHighRes(), factor * outputScale);
    if (picture == null) {
      return;
    }
    final Shared shared = getShared(picture);
    shared.buffer().updateBuffer(unused -> null); // (the whole picture is new)
    graphics.setImageSmoothing(false);
    graphics.drawImage(
        shared.image(),
        picture.left() / outputScale,
        picture.top() / outputScale,
        picture.width() / outputScale,
        picture.height() / outputScale);
  }

  private Shared getShared(LandEngine.Image picture) {
    final Shared known = images.get(picture.pixels());
    if (known != null) {
      return known;
    }
    if (images.values().stream().anyMatch(shared -> !isOfSize(shared, picture))) {
      images.clear();
    }
    final PixelBuffer<ByteBuffer> buffer =
        new PixelBuffer<>(picture.width(), picture.height(), picture.pixels(), PixelFormat.getByteBgraPreInstance());
    final Shared shared = new Shared(buffer, new WritableImage(buffer));
    images.put(picture.pixels(), shared);
    return shared;
  }

  private static boolean isOfSize(Shared shared, LandEngine.Image picture) {
    return shared.buffer().getWidth() == picture.width() && shared.buffer().getHeight() == picture.height();
  }
}
