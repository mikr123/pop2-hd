package pop2.fx;

import java.util.Random;
import java.util.stream.IntStream;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import pop2.gfx.Colour;
import pop2.logic.Position;

/**
 * The land of a level as a little relief that lies on a table, seen from its lower corner: made from the colours of the
 * overview map, which say nothing about heights, so the land rises from the coast inwards.
 */
final class LandRelief {

  /**
   * The size of the picture. The sea is a rhomb as wide as the picture, a third as high, at its lower edge; above it is
   * room for the mountains.
   */
  static final int WIDTH = 1290;

  static final int ROOM_ABOVE = 60;
  static final int HEIGHT = WIDTH / 3 + ROOM_ABOVE;

  /**
   * Points of the grid per cell, and in a row.
   */
  private static final int FINE = 4;

  private static final int GRID = Position.MAP_CELLS * FINE;

  private static final double HIGHEST = 46;

  /**
   * Radii of the blurs, in points of the grid: for the outline of the coast, and for how far inland the land rises.
   */
  private static final int COAST_BLUR = 2;

  private static final int[] RISES = {4, 9, 18};

  /**
   * Brighter values come ever closer to BRIGHT + BRIGHT_RANGE, so that snow and sand keep their shape.
   */
  private static final float BRIGHT = 105;

  private static final float BRIGHT_RANGE = 135;

  private static final float EDGE_SLOPE = 7;

  private static final float[] DEEP = {14, 50, 82};
  private static final float[] SHALLOW = {58, 142, 152};
  private static final float[] SAND = {196, 170, 118};
  private static final float FOAM = 225;

  /**
   * The colours of the overview map are dark: brighter by this.
   */
  private static final float BRIGHTER = 1.25f;

  /**
   * How much of their colour is taken away, to go with the painting around.
   */
  private static final float GREYER = 0.3f;

  private final float[] roughness = createRoughness();
  private final float[] heights = new float[GRID * GRID];
  private final float[] colours = new float[3 * GRID * GRID];
  private final int[] pixels = new int[WIDTH * HEIGHT];
  private final WritableImage image = new WritableImage(WIDTH, HEIGHT);

  /**
   * The picture for these colours of the cells (0: sea); always the same object.
   */
  Image draw(int[] land) {
    final float[] mask = new float[GRID * GRID];
    final float[][] tints = new float[3][GRID * GRID];
    for (int y = 0; y < GRID; y++) {
      for (int x = 0; x < GRID; x++) {
        final int colour = land[y / FINE * Position.MAP_CELLS + x / FINE];
        final int point = y * GRID + x;
        if (colour != 0) {
          mask[point] = 1;
          tints[0][point] = Colour.redOf(colour);
          tints[1][point] = Colour.greenOf(colour);
          tints[2][point] = Colour.blueOf(colour);
        }
      }
    }
    final float[] near = blur(blur(mask, COAST_BLUR), COAST_BLUR);
    IntStream.range(0, 3).parallel().forEach(part -> tints[part] = blur(blur(tints[part], COAST_BLUR), COAST_BLUR));
    final float[][] rises =
        IntStream.of(RISES).parallel().mapToObj(radius -> blur(blur(mask, radius), radius)).toArray(float[][]::new);
    for (int point = 0; point < heights.length; point++) {
      final float inland = near[point] + 0.16f * roughness[point] - 0.5f;
      float rise = 0;
      for (final float[] blurred : rises) {
        rise += Math.max(0, blurred[point] - 0.45f) / rises.length;
      }
      heights[point] =
          inland <= 0
              ? 0
              : getEdgeShare(point)
                  * (float) (HIGHEST * (0.10 * Math.min(1, inland * 5) + rise * (1.45 + 0.4 * roughness[point])));
    }
    IntStream.range(0, GRID).parallel().forEach(y -> colourRow(y, near, rises[1], tints));
    IntStream.range(0, WIDTH).parallel().forEach(this::drawColumn);
    image.getPixelWriter().setPixels(0, 0, WIDTH, HEIGHT, PixelFormat.getIntArgbInstance(), pixels, 0, WIDTH);
    return image;
  }

  /**
   * Land that ends at the edge of the map slopes down to it.
   */
  private static float getEdgeShare(int point) {
    final int x = point % GRID;
    final int y = point / GRID;
    final int distance = Math.min(Math.min(x, GRID - 1 - x), Math.min(y, GRID - 1 - y));
    return Math.min(1, distance / EDGE_SLOPE);
  }

  private void colourRow(int y, float[] near, float[] wide, float[][] tints) {
    for (int x = 0; x < GRID; x++) {
      final int point = y * GRID + x;
      final float rough = roughness[point];
      final float inland = near[point] + 0.16f * rough - 0.5f;
      final float light = getLight(x, y);
      final float grey = (tints[0][point] + tints[1][point] + tints[2][point]) / 3;
      for (int part = 0; part < 3; part++) {
        final float value;
        if (inland > 0) {
          final float tint = tints[part][point] + (grey - tints[part][point]) * GREYER;
          final float ground = BRIGHTER * tint / Math.max(0.2f, near[point]) * (1 + 0.18f * rough);
          final float beach = Math.max(0, 1 - inland / 0.16f);
          value = soften((ground + (SAND[part] - ground) * beach) * light);
        } else {
          final float shallow = Math.min(1, 1.5f * wide[point] + 1.2f * near[point]);
          final float water = DEEP[part] + (SHALLOW[part] - DEEP[part]) * shallow;
          final float foam = inland > -0.07f ? 0.55f : 0;
          value = (water + (FOAM - water) * foam) * (1 + 0.07f * rough);
        }
        colours[3 * point + part] = value;
      }
    }
  }

  private static float soften(float value) {
    final float over = value - BRIGHT;
    return over <= 0 ? value : BRIGHT + over / (1 + over / BRIGHT_RANGE);
  }

  /**
   * How much light falls on a point; it comes from the left, as from the sun in the painting behind.
   */
  private float getLight(int x, int y) {
    final int left = Math.max(0, x - 1);
    final int right = Math.min(GRID - 1, x + 1);
    final int back = Math.max(0, y - 1);
    final int front = Math.min(GRID - 1, y + 1);
    final float alongX = heights[y * GRID + right] - heights[y * GRID + left];
    final float alongY = heights[front * GRID + x] - heights[back * GRID + x];
    return Math.clamp(1 + 0.17f * (alongX - 0.75f * alongY), 0.4f, 1.4f);
  }

  /**
   * One column of the picture, from the front to the back: what lies behind is seen only above what lies before it.
   */
  private void drawColumn(int column) {
    final double across = (column + 0.5) / WIDTH * 2 - 1;
    final double half = WIDTH / 6.0;
    final double middle = ROOM_ABOVE + half;
    final double reach = half * (1 - Math.abs(across));
    int free = Math.min(HEIGHT, (int) Math.ceil(middle + reach));
    for (int row = 0; row < HEIGHT; row++) {
      pixels[row * WIDTH + column] = 0;
    }
    for (double ground = middle + reach; ground >= middle - reach; ground -= 0.5) {
      final double along = (ground - middle) / half;
      final double x = Math.clamp((along + across + 1) / 2 * GRID - 0.5, 0, GRID - 1.001);
      final double y = Math.clamp((along - across + 1) / 2 * GRID - 0.5, 0, GRID - 1.001);
      final int top = Math.max(0, (int) Math.round(ground - mix(heights, 1, 0, x, y)));
      if (top < free) {
        final int colour = Colour.of(getChannel(0, x, y), getChannel(1, x, y), getChannel(2, x, y));
        for (int row = top; row < free; row++) {
          pixels[row * WIDTH + column] = colour;
        }
        free = top;
      }
    }
  }

  private int getChannel(int part, double x, double y) {
    return (int) Math.clamp(mix(colours, 3, part, x, y), 0, 255);
  }

  /**
   * The value between the four points of the grid around a place.
   */
  private static double mix(float[] values, int parts, int part, double x, double y) {
    final int column = (int) x;
    final int row = (int) y;
    final double right = x - column;
    final double down = y - row;
    final int point = (row * GRID + column) * parts + part;
    final int below = point + GRID * parts;
    return (values[point] * (1 - right) + values[point + parts] * right) * (1 - down)
        + (values[below] * (1 - right) + values[below + parts] * right) * down;
  }

  private static float[] blur(float[] values, int radius) {
    return blurRows(blurRows(values, radius), radius);
  }

  /**
   * Blurs along the rows and turns the picture on its side, so that two of these blur in both directions.
   */
  private static float[] blurRows(float[] values, int radius) {
    final float[] blurred = new float[values.length];
    for (int row = 0; row < GRID; row++) {
      float sum = 0;
      for (int offset = -radius; offset <= radius; offset++) {
        sum += values[row * GRID + Math.clamp(offset, 0, GRID - 1)];
      }
      for (int column = 0; column < GRID; column++) {
        blurred[column * GRID + row] = sum / (2 * radius + 1);
        sum += values[row * GRID + Math.min(GRID - 1, column + radius + 1)];
        sum -= values[row * GRID + Math.max(0, column - radius)];
      }
    }
    return blurred;
  }

  /**
   * Unevenness from -1 to 1 in several sizes, the same every time.
   */
  private static float[] createRoughness() {
    final Random random = new Random(7);
    final float[] sum = new float[GRID * GRID];
    float largest = 0;
    for (final int radius : new int[] {1, 2, 5}) {
      final float[] noise = new float[GRID * GRID];
      for (int point = 0; point < noise.length; point++) {
        noise[point] = random.nextFloat() - 0.5f;
      }
      final float[] smooth = blur(blur(noise, radius), radius);
      for (int point = 0; point < sum.length; point++) {
        sum[point] += smooth[point] * (2 * radius + 1);
        largest = Math.max(largest, Math.abs(sum[point]));
      }
    }
    for (int point = 0; point < sum.length; point++) {
      sum[point] = Math.clamp(1.7f * sum[point] / largest, -1, 1);
    }
    return sum;
  }
}
