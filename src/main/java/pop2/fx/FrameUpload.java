package pop2.fx;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.IntBuffer;
import java.util.stream.IntStream;
import javafx.geometry.Rectangle2D;
import javafx.scene.image.PixelBuffer;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import pop2.gfx.Colour;
import pop2.gfx.Picture;

/**
 * A picture drawn here (without GPU ACCELERATED, or a picture that fell back to it; with it the large pictures drawn on
 * the canvas, e.g. the big table) shown through a buffer that the graphics card shares (JavaFX PixelBuffer): only the
 * rows that changed since the last picture are loaded anew, and the points are made ready on all cores (JavaFX's own
 * conversion of a whole picture runs on one).
 */
final class FrameUpload {

  /**
   * Rows per band made ready by one core at a time.
   */
  private static final int BAND_ROWS = 32;

  private int width;
  private int height;
  private IntBuffer buffer;
  private PixelBuffer<IntBuffer> pixelBuffer;
  private WritableImage image;

  /**
   * The image showing the picture (a new one when its size changed).
   */
  WritableImage show(Picture picture) {
    getSized(picture.getInnerWidth(), picture.getInnerHeight());
    final int[] pixels = picture.getPixels();
    pixelBuffer.updateBuffer(unused -> copyChangedRows(pixels)); // (the buffer is changed only in here)
    return image;
  }

  /**
   * Copies the points into the buffer, premultiplied, band by band on all cores; returns the rows that changed.
   */
  private Rectangle2D copyChangedRows(int[] pixels) {
    final int bands = (height + BAND_ROWS - 1) / BAND_ROWS;
    final int[] firstChanged = new int[bands];
    final int[] lastChanged = new int[bands];
    IntStream.range(0, bands)
        .parallel()
        .forEach(
            band -> {
              firstChanged[band] = -1;
              lastChanged[band] = -1;
              for (int row = band * BAND_ROWS; row < Math.min(height, (band + 1) * BAND_ROWS); row++) {
                boolean changed = false;
                for (int index = row * width; index < (row + 1) * width; index++) {
                  final int value = toPremultiplied(pixels[index]);
                  if (buffer.get(index) != value) {
                    buffer.put(index, value);
                    changed = true;
                  }
                }
                if (changed) {
                  firstChanged[band] = firstChanged[band] < 0 ? row : firstChanged[band];
                  lastChanged[band] = row;
                }
              }
            });
    int firstRow = -1;
    int lastRow = -1;
    for (int band = 0; band < bands; band++) {
      if (firstChanged[band] >= 0) {
        firstRow = firstRow < 0 ? firstChanged[band] : firstRow;
        lastRow = lastChanged[band];
      }
    }
    return firstRow < 0 ? Rectangle2D.EMPTY : new Rectangle2D(0, firstRow, width, lastRow - firstRow + 1);
  }

  /**
   * An image of the size only (its points are not used: the canvas over it shows the picture).
   */
  WritableImage getSized(int newWidth, int newHeight) {
    if (image == null || newWidth != width || newHeight != height) {
      width = newWidth;
      height = newHeight;
      buffer = ByteBuffer.allocateDirect(4 * width * height).order(ByteOrder.nativeOrder()).asIntBuffer();
      pixelBuffer = new PixelBuffer<>(width, height, buffer, PixelFormat.getIntArgbPreInstance());
      image = new WritableImage(pixelBuffer);
    }
    return image;
  }

  /**
   * ARGB with the colours multiplied by the alpha (what the shared buffer holds).
   */
  private static int toPremultiplied(int pixel) {
    final int alpha = Colour.alphaOf(pixel);
    if (alpha == 255) {
      return pixel;
    }
    if (alpha == 0) {
      return 0;
    }
    final int red = Colour.redOf(pixel) * alpha / 255;
    final int green = Colour.greenOf(pixel) * alpha / 255;
    final int blue = Colour.blueOf(pixel) * alpha / 255;
    return alpha << 24 | red << 16 | green << 8 | blue;
  }
}
