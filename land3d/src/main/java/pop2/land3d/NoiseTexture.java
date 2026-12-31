package pop2.land3d;

import com.jme3.math.FastMath;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.nio.ByteBuffer;
import java.nio.ShortBuffer;
import java.util.SplittableRandom;
import java.util.stream.IntStream;

/**
 * Smooth random values for Noise.glsllib: single ones, and four layers of them, each twice as fine and half as strong
 * as the one before. Looking them up is several times faster than calculating them for every pixel.
 */
final class NoiseTexture {

  /**
   * The random values repeat after so many. (Also in Noise.glsllib.)
   */
  private static final int VALUES = 64;

  private static final int PIXELS_PER_VALUE = 32;
  private static final int SIZE = VALUES * PIXELS_PER_VALUE;
  private static final int LAYERS = 4;

  /**
   * Red the single layer, green all of them; 16 bits each.
   */
  private static final int CHANNELS = 2;

  private final float[][][] layers = new float[LAYERS][][];

  private NoiseTexture() {
    final SplittableRandom random = new SplittableRandom(4);
    int values = VALUES;
    for (int layer = 0; layer < LAYERS; layer++) {
      layers[layer] = new float[values][values];
      values *= 2;
      for (final float[] row : layers[layer]) {
        for (int index = 0; index < row.length; index++) {
          row[index] = (float) random.nextDouble();
        }
      }
    }
  }

  static Texture2D create() {
    return new NoiseTexture().createTexture();
  }

  private Texture2D createTexture() {
    final short[] values = new short[CHANNELS * SIZE * SIZE];
    IntStream.range(0, SIZE).parallel().forEach(row -> fillRow(row, values));
    final ByteBuffer pixels = BufferUtils.createByteBuffer(Short.BYTES * values.length);
    final ShortBuffer numbers = pixels.asShortBuffer();
    numbers.put(values);
    final Texture2D texture = new Texture2D(new Image(Image.Format.RG16F, SIZE, SIZE, pixels, ColorSpace.Linear));
    texture.setMagFilter(Texture.MagFilter.Bilinear);
    texture.setMinFilter(Texture.MinFilter.Trilinear);
    texture.setWrap(Texture.WrapMode.Repeat);
    return texture;
  }

  private void fillRow(int row, short[] values) {
    for (int column = 0; column < SIZE; column++) {
      final float x = (float) column / PIXELS_PER_VALUE;
      final float y = (float) row / PIXELS_PER_VALUE;
      float sum = 0;
      float share = 0.5f;
      float whole = 0;
      int finer = 1;
      for (int layer = 0; layer < LAYERS; layer++) {
        sum += share * getValue(layers[layer], x * finer, y * finer);
        whole += share;
        share /= 2;
        finer *= 2;
      }
      final int index = CHANNELS * (row * SIZE + column);
      values[index] = FastMath.convertFloatToHalf(getValue(layers[0], x, y));
      values[index + 1] = FastMath.convertFloatToHalf(sum / whole);
    }
  }

  /**
   * Between the random values around the place; the last ones are followed by the first.
   */
  private static float getValue(float[][] values, float x, float y) {
    final int column = (int) x;
    final int row = (int) y;
    final float partX = smoothTwice(x - column);
    final float partY = smoothTwice(y - row);
    final int nextColumn = (column + 1) % values.length;
    final float[] upper = values[row];
    final float[] lower = values[(row + 1) % values.length];
    final float above = upper[column] + (upper[nextColumn] - upper[column]) * partX;
    final float below = lower[column] + (lower[nextColumn] - lower[column]) * partX;
    return above + (below - above) * partY;
  }

  /**
   * Without a bend and without a sudden change of the bend at either end: the light would show it.
   */
  private static float smoothTwice(float part) {
    return part * part * part * (part * (part * 6 - 15) + 10);
  }
}
