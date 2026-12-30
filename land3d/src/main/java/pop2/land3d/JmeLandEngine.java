package pop2.land3d;

import com.jme3.system.AppSettings;
import com.jme3.system.JmeContext;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Deque;
import pop2.gfx.HighRes;
import pop2.gfx.LandEngine;
import pop2.gfx.LandLook;
import pop2.gfx.LandScene;

/**
 * Draws the land with jMonkeyEngine in a thread of its own, without a window. While one picture is shown the next one
 * is drawn: so the window seldom waits.
 */
public final class JmeLandEngine implements LandEngine {

  /**
   * The latest picture is not shown any more when the last one was asked for so long ago: it shows land of the past.
   */
  private static final long STALE_NANOS = 250_000_000;

  /**
   * The graphics card may still read the picture shown before.
   */
  private static final int PICTURES_IN_USE = 2;

  /**
   * Pictures drawn before the first one is shown, as the graphics card translates its programs for each look in 3D and
   * for each of the two numbers of samples (SceneRenderer): one in the other look, then a small and a large one.
   */
  static final int PREPARED = 3;

  private final SceneExchange exchange = new SceneExchange();
  private final SceneRenderer renderer = new SceneRenderer(exchange);
  private final PicturePlacing placing = new PicturePlacing();
  private final Deque<SceneExchange.Finished> shown = new ArrayDeque<>();
  private long lastShown;
  private int prepared;

  @Override
  public void start() {
    // (else LWJGL unpacks its libraries into the working folder)
    if (System.getProperty("org.lwjgl.system.SharedLibraryExtractPath") == null) {
      final Path folder = Path.of(System.getProperty("java.io.tmpdir"), "pop2-hd-natives");
      System.setProperty("org.lwjgl.system.SharedLibraryExtractPath", folder.toString());
    }
    final AppSettings settings = new AppSettings(true);
    settings.setResolution(64, 64);
    settings.setVSync(false);
    settings.setFrameRate(-1);
    settings.setAudioRenderer(null);
    // (ScreenColours does it)
    settings.setGammaCorrection(false);
    settings.setUseInput(false);
    renderer.setSettings(settings);
    renderer.setShowSettings(false);
    renderer.setPauseOnLostFocus(false);
    final Thread starter = new Thread(this::startRenderer, "land 3D start");
    starter.setDaemon(true);
    starter.start();
  }

  private void startRenderer() {
    try {
      renderer.start(JmeContext.Type.OffscreenSurface);
    } catch (RuntimeException | LinkageError failure) {
      exchange.fail(failure);
    }
  }

  @Override
  public boolean isModelled(LandScene.Body body) {
    return Population.isModelled(body)
        || Weather.isWeather(body)
        || Eruptions.isShown(body)
        || Whirlwinds.isShown(body)
        || FireColumns.isShown(body)
        || FireBursts.isShown(body)
        || TidalWaves.isShown(body)
        || PapalMagnets.isShown(body);
  }

  @Override
  public boolean isReady() {
    return exchange.getFinishedCount() >= PREPARED && !exchange.isFailed();
  }

  @Override
  public boolean isFailed() {
    return exchange.isFailed();
  }

  @Override
  public void prepare(LandScene scene, HighRes highRes) {
    if (prepared < PREPARED && exchange.getFinishedCount() == prepared) {
      final LandScene shownScene = prepared == 0 ? scene.withLook(getOtherLook(scene.look())) : scene;
      final double pixelsPerPoint = prepared < PREPARED - 1 ? 1 : SceneRenderer.findLargeScale(Frame.of(scene, 1));
      exchange.offer(placing.place(shownScene, highRes, pixelsPerPoint));
      prepared++;
    }
  }

  private static LandLook getOtherLook(LandLook look) {
    return look.isLayered() ? LandLook.NATURAL : LandLook.LAYERED;
  }

  @Override
  public Image show(LandScene scene, HighRes highRes, double pixelsPerPoint) {
    final SceneJob job = placing.place(scene, highRes, pixelsPerPoint);
    final long now = System.nanoTime();
    final boolean anew = now - lastShown > STALE_NANOS;
    lastShown = now;
    final SceneExchange.Finished finished = exchange.swap(job, anew);
    if (finished == null) {
      return null;
    }
    if (shown.peekLast() != finished) {
      shown.addLast(finished);
      if (shown.size() > PICTURES_IN_USE) {
        exchange.giveBack(shown.removeFirst().pixels());
      }
    }
    final Frame frame = finished.frame();
    final ByteBuffer pixels = finished.pixels();
    return new Image(pixels, frame.left(), frame.top(), frame.width(), frame.height());
  }

  @Override
  public void stop() {
    exchange.stop();
    renderer.stop();
  }
}
