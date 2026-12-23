package pop2.graphicstool;

import java.util.Arrays;
import pop2.gfx.Colour;
import pop2.gfx.Picture;
import pop2.gfx.Scaling;
import pop2.logic.Bits;

/**
 * What happens to a picture before and after the enlargement.
 *
 * <p>Before: its transparent parts get the colours at their edge (else the network would draw dark seams around every
 * figure), and it gets a border, which helps with tiny figures and at the edges. After: the border is cut off, the size
 * is exactly four times the original's, and the original's transparency is put back: blocks of the land with their
 * exact outline (they must fit together), everything else with a soft edge.
 */
final class PicturePreparation {

  static final int SCALE = 4;

  /**
   * Points of the border on each side.
   */
  private static final int BORDER = 8;

  /**
   * The soft edge: the smoothly enlarged alpha is made steeper around its middle.
   */
  private static final float EDGE_STEEPNESS = 1.6f;

  private static final int ALPHA_MIDDLE = 128;
  private static final int CHANNELS = 3;

  private PicturePreparation() {
  }

  /**
   * The opaque picture with its border, as it goes to Upscayl.
   */
  static Picture prepare(Picture original) {
    final int width = original.getWidth();
    final int height = original.getHeight();
    final int[] filled = fillTransparentParts(original);
    final int outWidth = width + 2 * BORDER;
    final int outHeight = height + 2 * BORDER;
    final int[] pixels = new int[outWidth * outHeight];
    for (int y = 0; y < outHeight; y++) {
      final int sourceY = Math.max(0, Math.min(height - 1, y - BORDER));
      for (int x = 0; x < outWidth; x++) {
        final int sourceX = Math.max(0, Math.min(width - 1, x - BORDER));
        pixels[y * outWidth + x] = filled[sourceY * width + sourceX];
      }
    }
    return new Picture(outWidth, outHeight, pixels);
  }

  /**
   * The colours grow from the opaque points into the transparent parts, step by step: each new point gets the mean of
   * its neighbours above, below, left and right that have a colour already.
   */
  private static int[] fillTransparentParts(Picture original) {
    final int width = original.getWidth();
    final int height = original.getHeight();
    final int count = width * height;
    final float[] colours = new float[CHANNELS * count];
    final boolean[] known = new boolean[count];
    int knownCount = 0;
    for (int index = 0; index < count; index++) {
      final int pixel = original.getPixels()[index];
      for (int channel = 0; channel < CHANNELS; channel++) {
        colours[CHANNELS * index + channel] = Bits.unsignedByte(pixel >> 8 * (2 - channel));
      }
      known[index] = Colour.alphaOf(pixel) > 0;
      knownCount += known[index] ? 1 : 0;
    }
    while (knownCount > 0 && knownCount < count) {
      final boolean[] knownBefore = known.clone();
      for (int y = 0; y < height; y++) {
        for (int x = 0; x < width; x++) {
          final int index = y * width + x;
          if (!knownBefore[index]) {
            final int[] neighbours = {
              y > 0 ? index - width : -1,
              y < height - 1 ? index + width : -1,
              x > 0 ? index - 1 : -1,
              x < width - 1 ? index + 1 : -1
            };
            if (setMeanColour(colours, index, neighbours, knownBefore)) {
              known[index] = true;
              knownCount++;
            }
          }
        }
      }
    }
    final int[] pixels = new int[count];
    for (int index = 0; index < count; index++) {
      pixels[index] =
          Colour.of(
              (int) Math.rint(colours[CHANNELS * index]),
              (int) Math.rint(colours[CHANNELS * index + 1]),
              (int) Math.rint(colours[CHANNELS * index + 2]));
    }
    return pixels;
  }

  private static boolean setMeanColour(float[] colours, int target, int[] neighbours, boolean[] known) {
    int count = 0;
    final float[] sums = new float[CHANNELS];
    for (final int neighbour : neighbours) {
      if (neighbour >= 0 && known[neighbour]) {
        count++;
        for (int channel = 0; channel < CHANNELS; channel++) {
          sums[channel] += colours[CHANNELS * neighbour + channel];
        }
      }
    }
    for (int channel = 0; count > 0 && channel < CHANNELS; channel++) {
      colours[CHANNELS * target + channel] = sums[channel] / count;
    }
    return count > 0;
  }

  /**
   * The finished hi-res picture from the enlarged one.
   */
  static Picture finish(Picture original, Picture enlarged, boolean exactOutline) {
    final int withBorderWidth = (original.getWidth() + 2 * BORDER) * SCALE;
    final int withBorderHeight = (original.getHeight() + 2 * BORDER) * SCALE;
    final int[] source =
        enlarged.getWidth() == withBorderWidth && enlarged.getHeight() == withBorderHeight
            ? enlarged.getPixels()
            : Scaling.scaleSmoothly(
                enlarged.getPixels(),
                enlarged.getWidth(),
                enlarged.getHeight(),
                withBorderWidth,
                withBorderHeight); // (a model with another factor)
    final int width = original.getWidth() * SCALE;
    final int height = original.getHeight() * SCALE;
    final int[] alpha = enlargeAlpha(original, exactOutline);
    final int[] pixels = new int[width * height];
    for (int y = 0; y < height; y++) {
      for (int x = 0; x < width; x++) {
        final int colour = source[(y + BORDER * SCALE) * withBorderWidth + x + BORDER * SCALE];
        pixels[y * width + x] = Colour.withAlpha(colour, alpha[y * width + x]);
      }
    }
    return new Picture(width, height, pixels);
  }

  private static int[] enlargeAlpha(Picture original, boolean exactOutline) {
    final int width = original.getWidth();
    final int height = original.getHeight();
    final int[] alpha = new int[width * height];
    int minimum = 255;
    for (int index = 0; index < alpha.length; index++) {
      alpha[index] = Colour.alphaOf(original.getPixels()[index]);
      minimum = Math.min(minimum, alpha[index]);
    }
    if (minimum == 255) {
      final int[] opaque = new int[alpha.length * SCALE * SCALE];
      Arrays.fill(opaque, 255);
      return opaque;
    }
    if (exactOutline) {
      return Scaling.scalePointwise(alpha, width, height, width * SCALE, height * SCALE);
    }
    final int[] big = CubicEnlarger.enlarge(alpha, width, height, SCALE);
    for (int index = 0; index < big.length; index++) {
      final float steep = (big[index] - ALPHA_MIDDLE) * EDGE_STEEPNESS + ALPHA_MIDDLE;
      big[index] = (int) Math.max(0f, Math.min(255f, steep));
    }
    return big;
  }
}
