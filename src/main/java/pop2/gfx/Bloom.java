package pop2.gfx;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import pop2.logic.Bits;

/**
 * A glow ("bloom") around fire, lava and lightning in the close-up: an extension of the program, display only.
 *
 * <p>While the close-up is drawn, the glowing parts are noted (ViewRender.glowKind: fire column, volcanic bombs, fire
 * burst, burning figures and trees; lava and lava-crater tiles; lightning; softly the settlements of the human deity).
 * After the close-up they are drawn again on a black picture at a quarter of the size, one per kind, blurred twice (a
 * small and a wide halo), tinted and added to the picture. Lava pulses slowly, lightning flickers with the game's tick.
 */
public final class Bloom {

  private static final int QUARTER = 4;

  /**
   * The highest value of a colour channel.
   */
  private static final int FULL = 255;

  /**
   * Work arrays kept from picture to picture: per kind the canvas at a quarter of the size.
   */
  private final int[][] canvasBuffers = new int[KINDS.length][];

  private float[] glowBuffer;

  private static final String[] KINDS = {"fire", "lava", "bolt", "home"};
  private static final double[] STRENGTH = {1.25, 0.85, 1.3, 0.38};
  private static final float[][] TINT = {
    {1.0f, 0.72f, 0.42f}, {1.0f, 0.52f, 0.22f}, {0.62f, 0.78f, 1.0f}, {0.15f, 0.40f, 1.0f}
  };

  /**
   * The glow comes from the shape alone, in white (the thin dark lightning, the settlements).
   */
  private static final boolean[] WHITE = {false, false, true, true};

  private final List<Item> items = new ArrayList<>();
  private int tick;

  /**
   * By what a shrunk part is found again, so that it need not be shrunk for every picture: the picture in a version,
   * its visible rows, in white or in its colours.
   */
  private record ShrunkKey(Picture picture, int version, int rows, boolean white) {
  }

  /**
   * A glowing part shrunk to a quarter, and where it goes on the picture on which the glow is put together.
   */
  private record PlacedPart(Picture shrunk, int x, int y) {
  }

  /**
   * The parts shrunk for the last picture: most parts stay the same from picture to picture and are not shrunk again
   * (the same points).
   */
  private Map<ShrunkKey, Picture> shrunkParts = new HashMap<>();

  /**
   * A new picture; tick: the game's tick counter (the lightning's flicker changes with the game).
   */
  public void beginPicture(int newTick) {
    items.clear();
    tick = newTick;
  }

  /**
   * A part that glows: picture, position, visible rows (-1: all).
   */
  public void addGlowingPart(String kind, Picture picture, int x, int y, int rows) {
    items.add(new Item(kind, picture, x, y, rows));
  }

  /**
   * Adds the glow of the noted parts to the surface; seconds: the clock for the lava's pulse. On a surface for the
   * graphics card the glow is noted there: the graphics card gets the glow at a quarter of the size and adds it
   * enlarged (drawn here when needed).
   */
  public void applyGlow(Picture target, double seconds) {
    if (items.isEmpty()) {
      return;
    }
    final List<Item> noted = List.copyOf(items);
    final int noteTick = tick;
    target.noteGlow(
        getGlowKey(noted, noteTick, seconds),
        () -> getGlowImage(target, noted, noteTick, seconds),
        () -> drawGlow(target, noted, noteTick, seconds));
  }

  /**
   * What makes a glow the same as an earlier one: its parts (picture, version, place, rows) and the strength of each
   * kind that has parts.
   */
  private record GlowKey(List<Item> items, List<Integer> versions, List<Double> gains) {
  }

  private static GlowKey getGlowKey(List<Item> noted, int noteTick, double seconds) {
    final List<Integer> versions = new ArrayList<>();
    for (final Item item : noted) {
      versions.add(item.picture().getVersion());
    }
    final List<Double> gains = new ArrayList<>();
    for (int kindIndex = 0; kindIndex < KINDS.length; kindIndex++) {
      final String kind = KINDS[kindIndex];
      final boolean present = noted.stream().anyMatch(item -> item.kind().equals(kind));
      gains.add(present ? getGain(kindIndex, noteTick, seconds) : 0.0); // (a kind without parts adds nothing)
    }
    return new GlowKey(noted, versions, gains);
  }

  /**
   * The strength of a kind: lava pulses slowly, lightning flickers with the game's tick.
   */
  private static double getGain(int kindIndex, int noteTick, double seconds) {
    double gain = STRENGTH[kindIndex];
    if (kindIndex == 1) {
      gain *= 0.8 + 0.2 * StrictMath.sin(seconds * 2.2);
    } else if (kindIndex == 2) {
      gain *= 0.8 + 0.4 * new SplittableRandom(noteTick).nextDouble();
    }
    return gain;
  }

  /**
   * The glow drawn here: at a quarter of the size, enlarged and added.
   */
  private void drawGlow(Picture target, List<Item> noted, int noteTick, double seconds) {
    final int smallWidth = target.getWidth() / QUARTER + 2;
    final int smallHeight = target.getHeight() / QUARTER + 2;
    final int[] small = getSmallGlow(smallWidth, smallHeight, noted, noteTick, seconds);
    if (small == null) {
      return;
    }
    final int stride = target.getInnerWidth();
    final int[] pixels = target.getPixelsToChange();
    Scaling.enlargeLight(
        small,
        smallWidth,
        smallHeight,
        QUARTER * target.getScale(),
        stride,
        target.getInnerHeight(),
        (x, y, colour) -> pixels[y * stride + x] = addLight(pixels[y * stride + x], colour));
  }

  /**
   * The glow for the graphics card: at a quarter of the size (null: nothing glows).
   */
  private GlowImage getGlowImage(Picture target, List<Item> noted, int noteTick, double seconds) {
    final int smallWidth = target.getWidth() / QUARTER + 2;
    final int smallHeight = target.getHeight() / QUARTER + 2;
    final int[] small = getSmallGlow(smallWidth, smallHeight, noted, noteTick, seconds);
    return small == null ? null : new GlowImage(small, smallWidth, smallHeight, QUARTER);
  }

  /**
   * The glow of all kinds at a quarter of the size, opaque, black where nothing glows (null: no kind glows). The parts
   * are shrunk first (kept from the last picture when unchanged), then the kinds' canvases and blurs are made on
   * several cores and added up.
   */
  private int[] getSmallGlow(int smallWidth, int smallHeight, List<Item> noted, int noteTick, double seconds) {
    final List<List<PlacedPart>> placed = getPlacedParts(noted);
    final int[][] smallBlurs = new int[KINDS.length][];
    final int[][] wideBlurs = new int[KINDS.length][];
    IntStream.range(0, KINDS.length)
        .parallel()
        .filter(kindIndex -> !placed.get(kindIndex).isEmpty())
        .forEach(
            kindIndex -> {
              final int[] canvas = getCanvas(kindIndex, smallWidth, smallHeight, placed.get(kindIndex));
              smallBlurs[kindIndex] = blur(canvas, smallWidth, smallHeight, 2);
              wideBlurs[kindIndex] = blur(canvas, smallWidth, smallHeight, 8);
            });
    float[] glow = null;
    for (int kindIndex = 0; kindIndex < KINDS.length; kindIndex++) {
      if (smallBlurs[kindIndex] == null) {
        continue;
      }
      final boolean white = WHITE[kindIndex];
      final int[] small = smallBlurs[kindIndex];
      final int[] wide = wideBlurs[kindIndex];
      final double gain = getGain(kindIndex, noteTick, seconds);
      final float[] factor = new float[3];
      for (int channel = 0; channel < 3; channel++) {
        factor[channel] = (float) gain * TINT[kindIndex][channel];
      }
      if (glow == null) {
        if (glowBuffer == null || glowBuffer.length != 3 * smallWidth * smallHeight) {
          glowBuffer = new float[3 * smallWidth * smallHeight];
        }
        glow = glowBuffer;
        java.util.Arrays.fill(glow, 0f);
      }
      final float[] sum = glow;
      Scaling.forEachRow(
          smallHeight,
          (long) smallWidth * smallHeight,
          row -> {
            for (int index = row * smallWidth; index < (row + 1) * smallWidth; index++) {
              addPointGlow(small, wide, white, factor, sum, index);
            }
          });
    }
    if (glow == null) {
      return null;
    }
    final int[] small = new int[smallWidth * smallHeight];
    for (int index = 0; index < small.length; index++) {
      if (glow[3 * index] == 0f && glow[3 * index + 1] == 0f && glow[3 * index + 2] == 0f) {
        small[index] = Colour.BLACK;
        continue;
      }
      int pixel = Colour.BLACK;
      for (int channel = 0; channel < 3; channel++) {
        final float value = Math.max(0f, Math.min(1f, glow[3 * index + channel])) * 255f;
        pixel |= ((int) value) << (16 - 8 * channel);
      }
      small[index] = pixel;
    }
    return small;
  }

  /**
   * Per kind its parts at a quarter of their size and their places on the canvas (a part shrunk for the last picture
   * and unchanged since is taken from there).
   */
  private List<List<PlacedPart>> getPlacedParts(List<Item> noted) {
    final Map<ShrunkKey, Picture> shrunkNow = new HashMap<>();
    final List<List<PlacedPart>> placed = new ArrayList<>();
    for (int kindIndex = 0; kindIndex < KINDS.length; kindIndex++) {
      final List<PlacedPart> mine = new ArrayList<>();
      for (final Item item : noted) {
        if (item.kind().equals(KINDS[kindIndex])) {
          final ShrunkKey key =
              new ShrunkKey(item.picture(), item.picture().getVersion(), item.rows(), WHITE[kindIndex]);
          Picture shrunk = shrunkNow.get(key);
          if (shrunk == null) {
            shrunk = shrunkParts.get(key);
            if (shrunk == null) {
              shrunk = shrinkPart(item, WHITE[kindIndex]);
            }
            shrunkNow.put(key, shrunk);
          }
          mine.add(new PlacedPart(shrunk, Math.floorDiv(item.x(), QUARTER), Math.floorDiv(item.y(), QUARTER)));
        }
      }
      placed.add(mine);
    }
    shrunkParts = shrunkNow;
    return placed;
  }

  /**
   * The canvas of a kind: black, its parts drawn on it (white: thicker, also one point left and right).
   */
  private int[] getCanvas(int kindIndex, int width, int height, List<PlacedPart> parts) {
    if (canvasBuffers[kindIndex] == null || canvasBuffers[kindIndex].length != width * height) {
      canvasBuffers[kindIndex] = new int[width * height];
    }
    final int[] canvas = canvasBuffers[kindIndex];
    java.util.Arrays.fill(canvas, Colour.BLACK);
    for (final PlacedPart part : parts) {
      if (WHITE[kindIndex]) {
        addPart(canvas, width, height, part.shrunk(), part.x() - 1, part.y());
        addPart(canvas, width, height, part.shrunk(), part.x() + 1, part.y());
        addPart(canvas, width, height, part.shrunk(), part.x(), part.y());
      } else {
        blendPart(canvas, width, height, part.shrunk(), part.x(), part.y());
      }
    }
    return canvas;
  }

  /**
   * The glow of one point of the small picture for one kind, added to the sum (nothing where neither blur has light).
   */
  private static void addPointGlow(int[] small, int[] wide, boolean white, float[] factor, float[] sum, int index) {
    if (Colour.isBlackRgb(small[index] | wide[index])) {
      return; // no glow here: the entries stay 0
    }
    for (int channel = 0; channel < 3; channel++) {
      final int shift = 16 - 8 * channel;
      final float near = Bits.unsignedByte(small[index] >> shift);
      final float far = Bits.unsignedByte(wide[index] >> shift);
      final float value = white ? (0.25f * near + 0.9f * far) / 255.0f : (0.55f * near + 0.75f * far) / 255.0f;
      sum[3 * index + channel] += value * factor[channel];
    }
  }

  /**
   * Light added to a colour: each channel at most full, the alpha stays.
   */
  private static int addLight(int colour, int light) {
    final int red = Math.min(FULL, Colour.redOf(colour) + Colour.redOf(light));
    final int green = Math.min(FULL, Colour.greenOf(colour) + Colour.greenOf(light));
    final int blue = Math.min(FULL, Colour.blueOf(colour) + Colour.blueOf(light));
    return Colour.withAlpha(Colour.of(red, green, blue), Colour.alphaOf(colour));
  }

  /**
   * The part at a quarter of its size (white: its shape in white on black, without alpha).
   */
  private static Picture shrinkPart(Item item, boolean white) {
    final Picture picture = item.picture();
    final int width = picture.getWidth();
    final int height = item.rows() >= 0 ? Math.min(item.rows(), picture.getHeight()) : picture.getHeight();
    final int[] source = new int[width * height];
    final int[] pixels = picture.getPixels();
    final int stride = picture.getInnerWidth();
    for (int y = 0; y < height; y++) {
      for (int x = 0; x < width; x++) {
        final int pixel = pixels[y * stride + x];
        if (white) { // (how much the point covers, as light)
          final int cover = Colour.alphaOf(pixel);
          source[y * width + x] = Colour.of(cover, cover, cover);
        } else {
          source[y * width + x] = pixel;
        }
      }
    }
    final int newWidth = Math.max(1, width / QUARTER);
    final int newHeight = Math.max(1, height / QUARTER);
    return new Picture(newWidth, newHeight, Scaling.scaleSmoothly(source, width, height, newWidth, newHeight));
  }

  private static void addPart(int[] canvas, int width, int height, Picture part, int x, int y) {
    for (int row = Math.max(0, -y); row < part.getHeight() && y + row < height; row++) {
      for (int column = Math.max(0, -x); column < part.getWidth() && x + column < width; column++) {
        final int index = (y + row) * width + x + column;
        canvas[index] = addLight(canvas[index], part.getPixels()[row * part.getWidth() + column]);
      }
    }
  }

  private static void blendPart(int[] canvas, int width, int height, Picture part, int x, int y) {
    for (int row = Math.max(0, -y); row < part.getHeight() && y + row < height; row++) {
      for (int column = Math.max(0, -x); column < part.getWidth() && x + column < width; column++) {
        final int index = (y + row) * width + x + column;
        final int colour = part.getPixels()[row * part.getWidth() + column];
        final int alpha = Colour.alphaOf(colour);
        if (alpha == 255) {
          canvas[index] = colour;
        } else if (alpha != 0) {
          canvas[index] = Picture.blendOver(colour, canvas[index], true);
        }
      }
    }
  }

  /**
   * Blurred by shrinking to 1 / factor and enlarging again.
   */
  private static int[] blur(int[] pixels, int width, int height, int factor) {
    final int smallWidth = Math.max(1, width / factor);
    final int smallHeight = Math.max(1, height / factor);
    final int[] small = Scaling.scaleSmoothly(pixels, width, height, smallWidth, smallHeight);
    return Scaling.scaleSmoothly(small, smallWidth, smallHeight, width, height);
  }

  /**
   * A part of the picture that glows, noted while the close-up is drawn: its kind (fire, lava, bolt, home), its
   * picture, its place and how many of its rows are visible (-1: all).
   */
  private record Item(String kind, Picture picture, int x, int y, int rows) {
  }
}
