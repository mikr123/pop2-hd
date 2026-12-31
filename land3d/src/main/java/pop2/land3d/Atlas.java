package pop2.land3d;

import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import pop2.gfx.Colour;

/**
 * A large texture that holds many pictures. The window's thread puts pictures in, the engine's thread loads them to the
 * graphics card before it draws.
 */
final class Atlas {

  /**
   * See-through points between the pictures, as the graphics card mixes neighbouring points.
   */
  private static final int GAP = 1;

  private static final int BYTES_PER_PIXEL = 4;

  private final int width;
  private final int height;
  private final Texture2D texture;
  private final ConcurrentLinkedQueue<Upload> uploads = new ConcurrentLinkedQueue<>();

  /**
   * The row of pictures being filled: where the next one goes, and how high the row is.
   */
  private int nextX = GAP;

  private int rowTop = GAP;
  private int rowHeight;

  /**
   * Where a picture lies in the atlas.
   */
  record Place(int x, int y, int width, int height) {
  }

  /**
   * Points to load.
   */
  record Upload(Place place, Image image) {
  }

  Atlas(int width, int height) {
    this.width = width;
    this.height = height;
    final ByteBuffer empty = BufferUtils.createByteBuffer(BYTES_PER_PIXEL * width * height);
    texture = new Texture2D(new Image(Image.Format.RGBA8, width, height, empty, ColorSpace.Linear));
    texture.setMagFilter(Texture.MagFilter.Bilinear);
    texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
  }

  int getWidth() {
    return width;
  }

  int getHeight() {
    return height;
  }

  Texture2D getTexture() {
    return texture;
  }

  /**
   * Puts a picture (ARGB) where there is room; null when there is none.
   */
  Place add(int[] pixels, int pictureWidth, int pictureHeight) {
    if (nextX + pictureWidth + GAP > width) {
      nextX = GAP;
      rowTop += rowHeight + GAP;
      rowHeight = 0;
    }
    if (nextX + pictureWidth + GAP > width || rowTop + pictureHeight + GAP > height) {
      return null;
    }
    final Place place = new Place(nextX, rowTop, pictureWidth, pictureHeight);
    nextX += pictureWidth + GAP;
    rowHeight = Math.max(rowHeight, pictureHeight);
    put(pixels, place);
    return place;
  }

  /**
   * Puts a picture (ARGB) at a place chosen by the caller.
   */
  void put(int[] pixels, Place place) {
    final ByteBuffer points = BufferUtils.createByteBuffer(BYTES_PER_PIXEL * pixels.length);
    for (final int pixel : pixels) {
      final int alpha = Colour.alphaOf(pixel);
      points
          .put(multiply(Colour.redOf(pixel), alpha))
          .put(multiply(Colour.greenOf(pixel), alpha))
          .put(multiply(Colour.blueOf(pixel), alpha));
      points.put((byte) alpha);
    }
    points.flip();
    uploads.add(
        new Upload(place, new Image(Image.Format.RGBA8, place.width(), place.height(), points, ColorSpace.Linear)));
  }

  private static byte multiply(int channel, int alpha) {
    return (byte) (channel * alpha / 255);
  }

  /**
   * The points put in since the last call.
   */
  List<Upload> takeUploads() {
    final List<Upload> taken = new ArrayList<>();
    for (Upload upload = uploads.poll(); upload != null; upload = uploads.poll()) {
      taken.add(upload);
    }
    return taken;
  }
}
