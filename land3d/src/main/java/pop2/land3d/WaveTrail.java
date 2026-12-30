package pop2.land3d;

import com.jme3.math.FastMath;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.nio.ByteBuffer;
import java.util.Arrays;
import pop2.logic.Position;

/**
 * What tidal waves leave behind: foam that floats on the water for a while, and wet land. A map for the shaders of the
 * land and the sea (WaveTrail.glsllib).
 */
final class WaveTrail {

  /**
   * (Also in WaveTrail.glsllib.)
   */
  private static final int POINTS_PER_CELL = 4;

  private static final int SIDE = Position.MAP_CELLS * POINTS_PER_CELL + 1;
  private static final int BYTES_PER_POINT = 2;

  private static final float FOAM_SECONDS = 3.6f;
  private static final float WET_SECONDS = 14;

  /**
   * How far foam and water reach behind the crest of a wave and before it (cells).
   */
  private static final float FOAM_BEHIND = 1.6f;

  private static final float FOAM_BEFORE = 1.35f;
  private static final float WET_BEFORE = 1.5f;

  private final float[] foam = new float[SIDE * SIDE];
  private final float[] wet = new float[SIDE * SIDE];
  private final ByteBuffer pixels = BufferUtils.createByteBuffer(BYTES_PER_POINT * SIDE * SIDE);

  /**
   * (There is no format of two channels but this one: the shader finds them in red and alpha.)
   */
  private final Image image = new Image(Image.Format.Luminance8Alpha8, SIDE, SIDE, pixels, ColorSpace.Linear);

  private final Texture2D texture = new Texture2D(image);

  /**
   * Seconds until everything has vanished.
   */
  private float left;

  WaveTrail() {
    texture.setMagFilter(Texture.MagFilter.Bilinear);
    texture.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
    texture.setWrap(Texture.WrapMode.EdgeClamp);
  }

  Texture2D getTexture() {
    return texture;
  }

  /**
   * Whether there is anything to see.
   */
  boolean isVisible() {
    return left > 0;
  }

  void clear() {
    left = 0;
    Arrays.fill(foam, 0);
    Arrays.fill(wet, 0);
  }

  void fade(float seconds) {
    if (left <= 0) {
      return;
    }
    left -= seconds;
    for (int point = 0; point < foam.length; point++) {
      foam[point] = Math.max(0, foam[point] - seconds / FOAM_SECONDS);
      wet[point] = Math.max(0, wet[point] - seconds / WET_SECONDS);
    }
  }

  /**
   * A piece of a wave, one cell wide, is there now.
   *
   * @param x the middle of its crest
   * @param wayX where it runs, one of the four directions
   */
  void add(float x, float z, int wayX, int wayZ, float strength) {
    left = WET_SECONDS;
    final int reach = Math.round(WET_BEFORE * POINTS_PER_CELL) + 1;
    final int column = Math.round(x * POINTS_PER_CELL);
    final int row = Math.round(z * POINTS_PER_CELL);
    for (int pointZ = Math.max(0, row - reach); pointZ <= Math.min(SIDE - 1, row + reach); pointZ++) {
      for (int pointX = Math.max(0, column - reach); pointX <= Math.min(SIDE - 1, column + reach); pointX++) {
        final float fromX = (float) pointX / POINTS_PER_CELL - x;
        final float fromZ = (float) pointZ / POINTS_PER_CELL - z;
        final float before = fromX * wayX + fromZ * wayZ;
        final float beside = Math.abs(fromX * wayZ + fromZ * wayX);
        if (beside < 0.51f) {
          final int point = pointZ * SIDE + pointX;
          final float foaming = before < 0 ? 1 + before / FOAM_BEHIND : 1 - before / FOAM_BEFORE;
          foam[point] = Math.max(foam[point], strength * FastMath.clamp(1.4f * foaming, 0, 1));
          wet[point] = Math.max(wet[point], strength * FastMath.clamp(3 * (1 - before / WET_BEFORE), 0, 1));
        }
      }
    }
  }

  void upload() {
    for (int point = 0; point < foam.length; point++) {
      pixels.put(BYTES_PER_POINT * point, (byte) Math.round(255 * foam[point]));
      pixels.put(BYTES_PER_POINT * point + 1, (byte) Math.round(255 * wet[point]));
    }
    image.setUpdateNeeded();
  }
}
