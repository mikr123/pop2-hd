package pop2.ui;

import java.util.Arrays;
import java.util.Random;
import pop2.logic.Bits;

/**
 * VIEW LARGE / MAXIMUM in the normal layout: the original's game screen (DATA/HQAZ.DAT, 640 x 400) rebuilt for a bigger
 * drawing surface with a bigger table.
 *
 * <p>The table is an isometric square: its pit has n x n cells (the original 8), top vertex B, cell (i, j) relative to
 * B at (32 (i - j), 16 (i + j)). The bigger picture is put together from the original's pixels: the left corner with
 * the panel of elements and effects and the right corner with the panel of behaviours where they stand in the original
 * relative to their corner (shifted by the extra cells d = n - 8 along the edges); the back corner as in the original;
 * the back edges and the plain part of the front edges continued with stretches of the original's edge; the pit in
 * tiles of the original's pit (its lighter left and darker right half); the map island and the colosseum at the top
 * corners (where the original's table edge covered their rocks, the rock fades into the dark); the sky from the clouds
 * between the islands, fading into black below.
 *
 * <p>Geometry (the original: 640 x 400 -> n = 8, B = (384, 126)): the right corner of the pit on the right edge of the
 * picture, the left corner at most 128 points from the left edge, 146 points from its bottom; n = ceil((w - 128) / 64).
 *
 * <p>For every point: the point of the 640 x 400 screen its pixel comes from (the dynamic parts -- map, crowd,
 * Colosseum figure, icons, gauges -- are drawn there by the normal code and copied each frame), the point of the
 * background for the sky, and for the clickable parts (panels, islands) the point of the 640 x 400 screen a click there
 * means.
 */
final class BigTable {

  private static final int[] ORIGINAL_VERTEX = {384, 126};
  private static final int[][] MAP_ISLAND = {
    {0, 60}, {30, 20}, {60, 0}, {190, 0}, {250, 15}, {300, 45}, {320, 75}, {320, 300}, {0, 300}
  };
  private static final int[][] COLOSSEUM = {{498, 0}, {640, 0}, {640, 230}, {478, 230}, {478, 80}, {498, 55}};
  private static final double[][] BAYER = {
    {0 / 16.0, 8 / 16.0, 2 / 16.0, 10 / 16.0},
    {12 / 16.0, 4 / 16.0, 14 / 16.0, 6 / 16.0},
    {3 / 16.0, 11 / 16.0, 1 / 16.0, 9 / 16.0},
    {15 / 16.0, 7 / 16.0, 13 / 16.0, 5 / 16.0}
  };

  /**
   * The sky is put together from stretches of the background's clouds, each this many points long; the lengths are
   * drawn by chance, but always the same (the sky must not change from picture to picture).
   */
  private static final int SHORTEST_STRETCH = 40;

  private static final int LONGEST_STRETCH = 89;

  private static final long SKY_SEED = 2;

  /**
   * Cells of the pit (n x n), its top vertex, the extra cells, the picture's size.
   */
  private final int cells;

  private final int vertexX;
  private final int vertexY;
  private final int width;
  private final int height;

  /**
   * Whole scale factor of the picture on the canvas, and the land's cells (k n).
   */
  private final int scale;

  private final int landCells;

  /**
   * Per point of the picture (row by row): the point of the 640 x 400 screen it shows (-1: none), the point of the
   * background for the sky (-1: black), the point of the 640 x 400 screen a click there means (-1: none).
   */
  private final int[] source;

  private final int[] skySource;
  private final int[] clickSource;

  /**
   * bare: the original's background (640 x 400 ARGB); width x height: the picture (canvas / scale).
   */
  BigTable(int[] bare, int width, int height, int scale) {
    this.width = width;
    this.height = height;
    this.scale = scale;
    cells = Math.max(8, -Math.floorDiv(128 - width, 64));
    vertexX = width - 32 * cells;
    vertexY = height - 146 - 16 * cells;
    landCells = scale * cells;
    final int extra = cells - 8;
    final int size = width * height;
    source = new int[size];
    clickSource = new int[size];
    Arrays.fill(source, -1);
    Arrays.fill(clickSource, -1);
    for (int y = 0; y < height; y++) {
      for (int x = 0; x < width; x++) {
        final double sum = (y - vertexY) / 16.0;
        final double difference = (x - vertexX) / 32.0;
        final double column = (sum + difference) / 2;
        final double row = (sum - difference) / 2;
        double sourceColumn = column;
        double sourceRow = row;
        final boolean leftCorner = row >= cells - 1 && column < 6.5;
        final boolean leftEdge = row >= cells && column >= 6.5 && !leftCorner;
        final boolean rightCorner = column >= cells - 1 && row < 8.5 && !leftCorner && !leftEdge;
        final boolean rightEdge = column >= cells && row >= 8.5 && !leftCorner && !leftEdge;
        final boolean used = leftCorner || leftEdge || rightCorner || rightEdge;
        final boolean backCorner = column < 1.5 && row < 1.5 && !used;
        final boolean backLeft = column < 1.5 && !used && !backCorner;
        final boolean backRight = row < 1.5 && !used && !backCorner && !backLeft;
        final boolean pit = !(used || backCorner || backLeft || backRight);
        if (leftCorner) {
          sourceRow = row - extra;
        }
        if (leftEdge) {
          sourceColumn = wrap(column, 7.0, 0.75);
          sourceRow = row - extra;
        }
        if (rightCorner || rightEdge) {
          sourceColumn = column - extra;
        }
        if (rightEdge) {
          sourceRow = wrap(row, 7.375, 0.625);
        }
        if (backLeft) {
          sourceRow = wrap(row, 1.5, 5.5);
        }
        if (backRight) {
          sourceColumn = wrap(column, 1.5, 5.5);
        }
        int sourceX = (int) Math.rint(ORIGINAL_VERTEX[0] + 32 * (sourceColumn - sourceRow));
        int sourceY = (int) Math.rint(ORIGINAL_VERTEX[1] + 16 * (sourceColumn + sourceRow));
        if (pit) {
          // its left half lighter, its right half darker, as in the original -- tiles of a piece of each half, along
          // the table's axes (the streaks of the earth run along them)
          final boolean left = column < row;
          final double pitColumn = left ? repeat(column, 0.5, 3.0) : repeat(column, 4.0, 3.5);
          final double pitRow = left ? repeat(row, 4.0, 3.5) : repeat(row, 0.5, 3.0);
          sourceX = (int) Math.rint(ORIGINAL_VERTEX[0] + 32 * (pitColumn - pitRow));
          sourceY = (int) Math.rint(ORIGINAL_VERTEX[1] + 16 * (pitColumn + pitRow));
        }
        final boolean inside = sourceX >= 0 && sourceX < 640 && sourceY >= 0 && sourceY < 400;
        final boolean frame =
            sourceY >= 100 + (385 - sourceX) / 2.0 && sourceY >= 100 + (sourceX - 385) / 2.0 && inside;
        final int index = y * width + x;
        if (frame) {
          source[index] = sourceY * 640 + sourceX;
          final boolean inPit = column >= 0 && column < cells && row >= 0 && row < cells;
          if ((leftCorner || rightCorner) && !inPit) {
            clickSource[index] = source[index];
          }
        }
      }
    }
    skySource = buildSky(bare, width, height);
    // the islands at the top corners; where the table edge covered the rock, it fades into the dark (ordered dither)
    addIsland(MAP_ISLAND, true, 0);
    addIsland(COLOSSEUM, false, width - 640);
  }

  /**
   * The value moved by whole periods into the range from low to low + period.
   */
  private static double repeat(double value, double low, double period) {
    final double beyond = value - low;
    return low + beyond - period * Math.floor(beyond / period);
  }

  /**
   * Up to low the value itself, from there on repeating with the period.
   */
  private static double wrap(double value, double low, double period) {
    return value < low ? value : repeat(value, low, period);
  }

  private void addIsland(int[][] polygon, boolean left, int shiftX) {
    final boolean[] mask = buildPolygonMask(polygon, 640, 400);
    for (int y = 0; y < 400; y++) {
      for (int x = 0; x < 640; x++) {
        final double edge = 100 + (left ? 385 - x : x - 385) / 2.0 - 1;
        if (!mask[y * 640 + x] || !(y < edge)) {
          continue;
        }
        final double fade = Math.min(1.0, Math.max(0.0, (edge - y) / 28.0));
        final boolean keep = fade > BAYER[y % 4][x % 4];
        final int targetX = x + shiftX;
        if (!(y < height && targetX >= 0 && targetX < width)) {
          continue;
        }
        final int index = y * width + targetX;
        if (!keep) {
          skySource[index] = -1;
        } else if (source[index] < 0) { // (the table lies in front)
          source[index] = y * 640 + x;
          clickSource[index] = y * 640 + x;
        }
      }
    }
  }

  /**
   * A filled polygon as Pillow's ImageDraw draws it (polygon_generic): per row the crossings of the edges (an edge's
   * lower end counted twice, except on the last row), between two crossings from ROUND_UP to ROUND_DOWN; horizontal
   * edges as lines.
   */
  static boolean[] buildPolygonMask(int[][] polygon, int width, int height) {
    final boolean[] mask = new boolean[width * height];
    final int count = polygon.length;
    final java.util.List<float[]> edges = new java.util.ArrayList<>();
    int top = Integer.MAX_VALUE;
    int bottom = Integer.MIN_VALUE;
    for (int index = 0; index < count; index++) {
      int x0 = polygon[index][0];
      int y0 = polygon[index][1];
      int x1 = polygon[(index + 1) % count][0];
      int y1 = polygon[(index + 1) % count][1];
      top = Math.min(top, y0);
      bottom = Math.max(bottom, y0);
      if (y0 == y1) {
        fillLine(mask, width, height, y0, Math.min(x0, x1), Math.max(x0, x1));
        continue;
      }
      if (y0 > y1) {
        final int swapX = x0;
        final int swapY = y0;
        x0 = x1;
        y0 = y1;
        x1 = swapX;
        y1 = swapY;
      }
      edges.add(new float[] {y0, y1, x0, (float) (x1 - x0) / (float) (y1 - y0)});
    }
    for (int y = top; y <= bottom; y++) {
      final java.util.List<Float> crossings = new java.util.ArrayList<>();
      for (final float[] edge : edges) {
        if (edge[0] <= y && y <= edge[1]) {
          final float crossing = (y - edge[0]) * edge[3] + edge[2];
          crossings.add(crossing);
          if (y == edge[1] && y < bottom) {
            crossings.add(crossing);
          }
        }
      }
      crossings.sort(null);
      for (int index = 1; index < crossings.size(); index += 2) {
        final int start = roundUp(crossings.get(index - 1));
        final int end = roundDown(crossings.get(index));
        if (end >= start) {
          fillLine(mask, width, height, y, start, end);
        }
      }
    }
    return mask;
  }

  private static int roundUp(float value) {
    return value >= 0 ? (int) Math.floor(value + 0.5f) : -(int) Math.floor(Math.abs(value) + 0.5f);
  }

  private static int roundDown(float value) {
    return value >= 0 ? (int) Math.ceil(value - 0.5f) : -(int) Math.ceil(Math.abs(value) - 0.5f);
  }

  private static void fillLine(boolean[] mask, int width, int height, int y, int start, int end) {
    if (y < 0 || y >= height) {
      return;
    }
    for (int x = Math.max(0, start); x <= Math.min(width - 1, end); x++) {
      mask[y * width + x] = true;
    }
  }

  /**
   * Columns of the clouds between the islands, joined where they fit best; below them a stretch of the darkest clouds,
   * all fading into black. As points of the background (row by row, -1 black).
   */
  private static int[] buildSky(int[] bare, int width, int height) {
    final int rows = 100;
    final int stripWidth = 466 - 318;
    final int[] out = new int[width * height];
    Arrays.fill(out, -1);
    int x = 0;
    int column = 0;
    final Random random = new Random(SKY_SEED);
    while (x < width) {
      final int stretch = random.nextInt(SHORTEST_STRETCH, LONGEST_STRETCH + 1);
      final int length = Math.min(Math.min(stretch, stripWidth - column - 1), width - x);
      for (int y = 0; y < Math.min(rows, height); y++) {
        for (int offset = 0; offset < length; offset++) {
          out[y * width + x + offset] = y * 640 + 318 + column + offset;
        }
      }
      x += length;
      final int next = Math.min(column + length, stripWidth - 1);
      int best = -1;
      long bestDifference = Long.MAX_VALUE;
      for (int candidate = 0; candidate < stripWidth - 40; candidate++) {
        if (Math.abs(candidate - (column + length)) < 4) {
          continue;
        }
        long difference = 0;
        for (int y = 0; y < rows; y++) {
          difference += getColourDifference(bare[y * 640 + 318 + candidate], bare[y * 640 + 318 + next]);
        }
        if (difference < bestDifference) {
          bestDifference = difference;
          best = candidate;
        }
      }
      column = best;
    }
    if (height > rows) {
      final int top = 78;
      long bestDifference = Long.MAX_VALUE;
      int shift = 0;
      for (int candidate = 0; candidate < width; candidate += 2) {
        long difference = 0;
        for (int index = 0; index < width; index++) {
          final int rolled = out[top * width + Math.floorMod(index - candidate, width)];
          difference += getColourDifference(bare[rolled], bare[out[(rows - 1) * width + index]]);
        }
        if (difference < bestDifference) {
          bestDifference = difference;
          shift = candidate;
        }
      }
      final int copied = Math.min(rows - top, height - rows);
      for (int row = 0; row < copied; row++) {
        for (int index = 0; index < width; index++) {
          out[(rows + row) * width + index] = out[(top + row) * width + Math.floorMod(index - shift, width)];
        }
      }
    }
    for (int y = Math.max(0, rows - 10); y < height; y++) {
      final double fade = 1 - (y - rows + 10) / 60.0;
      for (int index = 0; index < width; index++) {
        if (!(fade > BAYER[y % 4][index % 4])) {
          out[y * width + index] = -1;
        }
      }
    }
    return out;
  }

  private static int getColourDifference(int first, int second) {
    int sum = 0;
    for (int shift = 0; shift <= 16; shift += 8) {
      sum += Math.abs(Bits.unsignedByte(first >> shift) - Bits.unsignedByte(second >> shift));
    }
    return sum;
  }

  int getCells() {
    return cells;
  }

  int getVertexX() {
    return vertexX;
  }

  int getVertexY() {
    return vertexY;
  }

  int getWidth() {
    return width;
  }

  int getHeight() {
    return height;
  }

  int getScale() {
    return scale;
  }

  int getLandCells() {
    return landCells;
  }

  int[] getSource() {
    return source;
  }

  int[] getSkySource() {
    return skySource;
  }

  int[] getClickSource() {
    return clickSource;
  }
}
