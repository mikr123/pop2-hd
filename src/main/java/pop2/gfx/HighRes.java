package pop2.gfx;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.BiFunction;
import javax.imageio.ImageIO;

/**
 * Hi-res replacement pictures from a folder "highres" (made by {@code pop2.graphicstool.GraphicsUpscaler}): every
 * picture the program makes from the original files is registered with the name of its hi-res version; drawn on a
 * surface for hi-res pictures (Picture with highRes), the hi-res version takes its place in the size the surface needs.
 * A missing file, or one that shrunk to the original size does not look like the original (spoilt by the upscaler),
 * leaves the original, enlarged point by point.
 *
 * <p>Folders: blocks_n_world, sprites_n_world, icons_panel, icons_fullscreen, faces, font, pointers, screens, lowres,
 * elements, crowd.
 */
public final class HighRes {

  private static final String[] WORLDS = {"fertile", "winter", "barren", "sludge"};

  /**
   * A put-together picture for the graphics card is made at this many times the original's size.
   */
  private static final int TEXTURE_FACTOR = 4;

  /**
   * The hi-res versions of the blocks of the land lie in folders named so (blocks_n_world).
   */
  private static final String LAND_BLOCK_FOLDERS = "blocks_";

  private final Path root;
  private final Map<Picture, Entry> entries = new IdentityHashMap<>();

  public HighRes(Path root) {
    this.root = root;
  }

  /**
   * The folder: given, beside the program (the working folder) or in the game folder; null when there is none.
   */
  public static Path findFolder(String given, Path gameDir) {
    for (final Path folder :
        new Path[] {
          given == null || given.isEmpty() ? null : Path.of(given), Path.of("highres"), gameDir.resolve("highres")
        }) {
      if (folder != null && Files.isDirectory(folder)) {
        return folder.toAbsolutePath();
      }
    }
    return null;
  }

  /**
   * The original picture has the hi-res version root/name.
   */
  public Picture register(Picture picture, String name) {
    if (picture != null) {
      entries.put(picture, new Entry(name, null, false));
    }
    return picture;
  }

  /**
   * The picture is shown as the one in this file, which need not look like the original.
   */
  public Picture registerReplacement(Picture picture, Path file) {
    entries.put(picture, new Entry(file.toAbsolutePath().toString(), null, true));
    return picture;
  }

  /**
   * The picture is put together from registered pictures; make(width, height) gives its version in that size.
   */
  public Picture registerComposite(Picture picture, BiFunction<Integer, Integer, int[]> make) {
    if (picture != null) {
      entries.put(picture, new Entry(null, make, false));
    }
    return picture;
  }

  private Picture load(Entry entry, Picture original) {
    if (entry.isLoaded()) {
      return entry.getHiRes();
    }
    entry.setLoaded(true);
    final Path path = root.resolve(entry.getName());
    if (!Files.isRegularFile(path)) {
      return null;
    }
    try {
      final BufferedImage image = ImageIO.read(path.toFile());
      if (image == null) {
        return null;
      }
      final int width = image.getWidth();
      final int height = image.getHeight();
      final int[] pixels = image.getRGB(0, 0, width, height, null, 0, width);
      final Picture picture = new Picture(width, height, pixels);
      if (entry.isReplacement()
          || isLikeOriginal(picture, original)) { // (else spoilt by the upscaler: the original stays)
        entry.setHiRes(picture);
      }
    } catch (IOException | RuntimeException failure) {
      entry.setHiRes(null);
    }
    return entry.getHiRes();
  }

  /**
   * A hi-res picture shrunk to the original size must look like the original (over its opaque points): mean colour
   * difference at most 32, and it must not have turned black where the original is not. Tiny pictures (under 30 opaque
   * points) are not judged.
   */
  public static boolean isLikeOriginal(Picture hiRes, Picture original) {
    final int width = original.getWidth();
    final int height = original.getHeight();
    final int[] small = Scaling.scaleSmoothly(hiRes.getPixels(), hiRes.getWidth(), hiRes.getHeight(), width, height);
    long count = 0;
    double difference = 0;
    long blackOriginal = 0;
    for (int index = 0; index < width * height; index++) {
      final int pixel = original.getPixels()[index];
      if (Colour.alphaOf(pixel) > 128) {
        count++;
        difference +=
            Math.abs(Colour.redOf(pixel) - Colour.redOf(small[index]))
                + Math.abs(Colour.greenOf(pixel) - Colour.greenOf(small[index]))
                + Math.abs(Colour.blueOf(pixel) - Colour.blueOf(small[index]));
        if (Math.max(Colour.redOf(pixel), Math.max(Colour.greenOf(pixel), Colour.blueOf(pixel))) <= 8) {
          blackOriginal++;
        }
      }
    }
    if (count < 30) {
      return true;
    }
    if (difference / (3.0 * count) > 32.0) {
      return false;
    }
    long hiCount = 0;
    long hiBlack = 0;
    for (final int pixel : hiRes.getPixels()) {
      if (Colour.alphaOf(pixel) > 128) {
        hiCount++;
        if (Math.max(Colour.redOf(pixel), Math.max(Colour.greenOf(pixel), Colour.blueOf(pixel))) <= 8) {
          hiBlack++;
        }
      }
    }
    final double blackHi = hiCount == 0 ? 1.0 : hiBlack / (double) hiCount;
    final double blackSource = blackOriginal / (double) count;
    return !(blackHi >= 0.99 && blackSource < 0.95);
  }

  /**
   * Keeps the transparency of the original where the hi-res picture has none (font glyphs, with their background left
   * out): the original's alpha smoothly enlarged and made steeper.
   */
  private static int[] applyMask(int[] hiRes, int hiWidth, int hiHeight, Picture original) {
    int minimumAlpha = 255;
    for (final int pixel : original.getPixels()) {
      minimumAlpha = Math.min(minimumAlpha, Colour.alphaOf(pixel));
    }
    if (minimumAlpha == 255) {
      return hiRes;
    }
    for (final int pixel : hiRes) {
      if (Colour.alphaOf(pixel) < 255) {
        return hiRes;
      }
    }
    final int[] mask = new int[original.getPixels().length];
    for (int index = 0; index < mask.length; index++) {
      mask[index] = (original.getPixels()[index] & Colour.ALPHA_MASK) | Colour.RGB_MASK; // (white, with the alpha)
    }
    final int[] big = Scaling.scaleSmoothly(mask, original.getWidth(), original.getHeight(), hiWidth, hiHeight);
    final int[] out = new int[hiRes.length];
    for (int index = 0; index < out.length; index++) {
      final float value = (float) (Colour.alphaOf(big[index]) - 128) * 1.6f + 128f;
      final int alpha = (int) Math.max(0f, Math.min(255f, value));
      out[index] = Colour.withAlpha(hiRes[index], alpha);
    }
    return out;
  }

  /**
   * The version of the picture in the given size, or null (not registered).
   */
  public int[] getScaled(Picture original, int width, int height) {
    final Entry entry = entries.get(original);
    if (entry == null) {
      return null;
    }
    final long key = (long) width << 32 | height;
    int[] pixels = entry.getSizes().get(key);
    if (pixels != null) {
      return pixels;
    }
    if (entry.getMake() != null) {
      pixels = entry.getMake().apply(width, height);
    } else {
      final Picture hiRes = load(entry, original);
      if (hiRes == null) {
        pixels = Scaling.scalePointwise(original.getPixels(), original.getWidth(), original.getHeight(), width, height);
      } else {
        int[] hiPixels = hiRes.getPixels();
        int hiWidth = hiRes.getWidth();
        int hiHeight = hiRes.getHeight();
        final int factor =
            original.getWidth() == 0 ? 1 : Math.max(1, (int) Math.rint(hiWidth / (double) original.getWidth()));
        if ((hiWidth != factor * original.getWidth() || hiHeight != factor * original.getHeight())
            && hiWidth >= factor * original.getWidth()
            && hiHeight >= factor * original.getHeight()) { // (faces: the original leaves the last row out)
          final int[] cropped = new int[factor * original.getWidth() * factor * original.getHeight()];
          for (int row = 0; row < factor * original.getHeight(); row++) {
            System.arraycopy(
                hiPixels, row * hiWidth, cropped, row * factor * original.getWidth(), factor * original.getWidth());
          }
          hiPixels = cropped;
          hiWidth = factor * original.getWidth();
          hiHeight = factor * original.getHeight();
        }
        hiPixels = entry.isReplacement() ? hiPixels : applyMask(hiPixels, hiWidth, hiHeight, original);
        pixels =
            hiWidth == width && hiHeight == height
                ? hiPixels
                : Scaling.scaleSmoothly(hiPixels, hiWidth, hiHeight, width, height);
      }
    }
    entry.getSizes().put(key, pixels);
    return pixels;
  }

  /**
   * For the graphics card: the hi-res version of a registered picture in its own size (with the original's
   * transparency, cut to whole times the original's size), a put-together picture made at four times the original's
   * size; null when there is none (the original is drawn, enlarged point by point).
   */
  public Picture getTexture(Picture original) {
    final Entry entry = entries.get(original);
    if (entry == null) {
      return null;
    }
    if (entry.isTextureMade()) {
      return entry.getTexture();
    }
    entry.setTextureMade(true);
    if (entry.getMake() != null) {
      final int width = TEXTURE_FACTOR * original.getWidth();
      final int height = TEXTURE_FACTOR * original.getHeight();
      entry.setTexture(new Picture(width, height, entry.getMake().apply(width, height)));
      return entry.getTexture();
    }
    final Picture hiRes = load(entry, original);
    if (hiRes == null || original.getWidth() == 0 || original.getHeight() == 0) {
      return null;
    }
    final int factor = Math.max(1, (int) Math.rint(hiRes.getWidth() / (double) original.getWidth()));
    final int width = Math.min(hiRes.getWidth(), factor * original.getWidth());
    final int height = Math.min(hiRes.getHeight(), factor * original.getHeight());
    final int[] cropped = new int[width * height];
    for (int row = 0; row < height; row++) {
      System.arraycopy(hiRes.getPixels(), row * hiRes.getWidth(), cropped, row * width, width);
    }
    entry.setTexture(
        new Picture(width, height, entry.isReplacement() ? cropped : applyMask(cropped, width, height, original)));
    return entry.getTexture();
  }

  /**
   * Whether the picture is a block of the land (blocks side by side meet without a gap).
   */
  public boolean isLandBlock(Picture original) {
    final Entry entry = entries.get(original);
    return entry != null && entry.getName() != null && entry.getName().startsWith(LAND_BLOCK_FOLDERS);
  }

  /**
   * The background in the given size for the sky of the bigger table (its hi-res version, else enlarged point by
   * point).
   */
  public int[] getSkyPixels(Picture background, int width, int height) {
    final int[] pixels = getScaled(background, width, height);
    return pixels != null
        ? pixels
        : Scaling.scalePointwise(background.getPixels(), background.getWidth(), background.getHeight(), width, height);
  }

  /**
   * An element gauge in the given size from the hi-res lit and plain picture: the left half lit from the bottom in e >>
   * 4 of 16 steps, the right half in e & 15 steps.
   */
  public static int[] buildElementGauge(
      HighRes highRes, Picture lit, Picture plain, int experience, int width, int height) {
    int[] litPixels = highRes.getScaled(lit, width, height);
    if (litPixels == null) {
      litPixels = Scaling.scalePointwise(lit.getPixels(), lit.getWidth(), lit.getHeight(), width, height);
    }
    int[] out = highRes.getScaled(plain, width, height);
    out =
        (out == null
                ? Scaling.scalePointwise(plain.getPixels(), plain.getWidth(), plain.getHeight(), width, height)
                : out)
            .clone();
    final int[][] halves = {{0, width / 2, experience / 16}, {width / 2, width, experience % 16}};
    for (final int[] half : halves) {
      final int top = height * (16 - half[2]) / 16;
      if (half[2] > 0) {
        for (int y = top; y < height; y++) {
          for (int x = half[0]; x < half[1]; x++) {
            final int colour = litPixels[y * width + x];
            final int alpha = Colour.alphaOf(colour);
            if (alpha == 255) {
              out[y * width + x] = colour;
            } else if (alpha != 0) {
              out[y * width + x] = Picture.blendOver(colour, out[y * width + x], false);
            }
          }
        }
      }
    }
    return out;
  }

  /**
   * What is known about one registered picture: the name of its hi-res version or how to make it, the version once
   * loaded, and the sizes already made, so that nothing is loaded or scaled twice.
   */
  private static final class Entry {

    private final String name;
    private final BiFunction<Integer, Integer, int[]> make;
    private final boolean replacement;
    private final Map<Long, int[]> sizes = new HashMap<>();
    private boolean loaded;
    private Picture hiRes;
    private boolean textureMade;
    private Picture texture;

    Entry(String name, BiFunction<Integer, Integer, int[]> make, boolean replacement) {
      this.name = name;
      this.make = make;
      this.replacement = replacement;
    }

    private String getName() {
      return name;
    }

    private BiFunction<Integer, Integer, int[]> getMake() {
      return make;
    }

    private boolean isReplacement() {
      return replacement;
    }

    private Map<Long, int[]> getSizes() {
      return sizes;
    }

    private boolean isLoaded() {
      return loaded;
    }

    private void setLoaded(boolean loaded) {
      this.loaded = loaded;
    }

    private Picture getHiRes() {
      return hiRes;
    }

    private void setHiRes(Picture hiRes) {
      this.hiRes = hiRes;
    }

    private boolean isTextureMade() {
      return textureMade;
    }

    private void setTextureMade(boolean textureMade) {
      this.textureMade = textureMade;
    }

    private Picture getTexture() {
      return texture;
    }

    private void setTexture(Picture texture) {
      this.texture = texture;
    }
  }

  public static String[] getWorlds() {
    return WORLDS;
  }
}
