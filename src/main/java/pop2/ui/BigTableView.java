package pop2.ui;

import static pop2.ui.OriginalScreen.HEIGHT;
import static pop2.ui.OriginalScreen.WIDTH;

import java.util.stream.IntStream;
import pop2.gfx.Colour;
import pop2.gfx.HighRes;
import pop2.gfx.Picture;
import pop2.logic.World;

/**
 * VIEW LARGE / MAXIMUM in the normal layout: the bigger table (built once per canvas and world type), its frame put
 * together from the 640 x 400 screen and the sky, the earth walls at its front corners, and where a point of it lies.
 */
final class BigTableView {

  /**
   * The original's close-up has 8 x 8 cells; the table's land keeps it in its middle.
   */
  private static final int ORIGINAL_CELLS = 8;

  /**
   * With hi-res pictures the canvas is at most 4 times as fine (unless k alone is more).
   */
  private static final int MAX_FINENESS = 4;

  /**
   * (01BA:28EA) An earth wall: the lowest 16 h - 1 rows of a 128-point strip of the background (from y 270).
   */
  private static final int WALL_WIDTH = 128;

  private static final int WALL_STRIP_TOP = 270;
  private static final int WALL_ROWS = 64;

  private final World world;

  /**
   * The table for the current canvas and world type, and its key.
   */
  private BigTable table;

  private int tableKey = -1;

  /**
   * The frame and the fine surfaces, kept from picture to picture.
   */
  private Picture frame;

  private Picture fineLowRes;
  private Picture fineCanvas;

  BigTableView(World world) {
    this.world = world;
  }

  /**
   * The table for a canvas, built at canvas / k (k = whole factor, height / 400) and scaled by k; the land is drawn 1:1
   * (k n x k n cells).
   */
  BigTable getTable(int canvasWidth, int canvasHeight, int style, int[] backgroundPixels) {
    final int key = (canvasWidth * 4096 + canvasHeight) * 4 + style;
    if (table == null || tableKey != key) {
      final int scale = Math.max(1, Math.min(canvasHeight / HEIGHT, canvasWidth / WIDTH));
      table = new BigTable(backgroundPixels, canvasWidth / scale, canvasHeight / scale, scale);
      tableKey = key;
    }
    return table;
  }

  /**
   * The cell at the back corner of the table, so that the original's 8 x 8 close-up (corner originX, originY) lies in
   * its middle, and the anchor of that cell on the canvas.
   */
  static TableOrigin getOrigin(BigTable table, int originX, int originY) {
    final int half = (table.getLandCells() - ORIGINAL_CELLS) / 2;
    return new TableOrigin(
        originX - half,
        originY - half,
        table.getScale() * table.getVertexX() - 32,
        table.getScale() * table.getVertexY() + 32 * half);
  }

  /**
   * A point of the canvas (hi-res) -> the point of the 640 x 400 screen shown there when it is a panel or an island,
   * else null.
   */
  static ScreenPoint getShownScreenPoint(BigTable table, int x, int y) {
    final int frameX = Math.floorDiv(x, table.getScale());
    final int frameY = Math.floorDiv(y, table.getScale());
    if (!(0 <= frameY && frameY < table.getHeight() && 0 <= frameX && frameX < table.getWidth())) {
      return null;
    }
    final int value = table.getClickSource()[frameY * table.getWidth() + frameX];
    return value < 0 ? null : new ScreenPoint(value % WIDTH, value / WIDTH);
  }

  /**
   * R of the canvas with hi-res pictures: as fine as it appears (canvasFineness), the frame then k R times as fine as
   * built.
   */
  private static int getCanvasScale(BigTable table, int canvasFineness) {
    return Math.max(1, Math.min(canvasFineness, MAX_FINENESS / table.getScale()));
  }

  /**
   * The 640 x 400 screen the table copies its panels and islands from: without hi-res pictures the original's,
   * otherwise as fine as they appear (k x canvas R).
   */
  Picture getLowResSurface(BigTable table, Picture original, HighRes highRes, int canvasFineness) {
    if (highRes == null) {
      return original;
    }
    final int scale = table.getScale() * getCanvasScale(table, canvasFineness);
    if (fineLowRes == null || fineLowRes.getScale() != scale) {
      fineLowRes = new Picture(WIDTH, HEIGHT, scale, highRes, true);
    }
    return fineLowRes;
  }

  /**
   * The lo-res frame: the dynamic parts from the 640 x 400 screen drawn without land (map, colosseum, panels), the
   * static ones (sky) from the background.
   */
  Picture composeFrame(BigTable bigTable, Picture lowRes, Picture background) {
    if (frame == null || frame.getWidth() != bigTable.getWidth() || frame.getHeight() != bigTable.getHeight()) {
      frame = new Picture(bigTable.getWidth(), bigTable.getHeight()); // (every point is set again below)
    }
    final int[] framePixels = frame.getPixelsToChange();
    final int[] sources = bigTable.getSource();
    final int[] skySources = bigTable.getSkySource();
    final int[] lowResPixels = lowRes.getPixels();
    final int[] backgroundPixels = background.getPixels();
    final int width = bigTable.getWidth();
    // the rows at the same time on all cores
    IntStream.range(0, framePixels.length / width)
        .parallel()
        .forEach(
            row -> {
              for (int index = row * width; index < (row + 1) * width; index++) {
                final int source = sources[index];
                final int sky = skySources[index];
                framePixels[index] =
                    source >= 0 ? lowResPixels[source] : sky >= 0 ? backgroundPixels[sky] : Colour.BLACK;
              }
            });
    return frame;
  }

  /**
   * The frame scale x scale times onto the canvas (black first): one row made, the others copied.
   */
  static void scaleFrame(BigTable bigTable, Picture frame, Picture canvas, int canvasWidth) {
    canvas.fill(Colour.BLACK);
    final int[] canvasPixels = canvas.getPixelsToChange();
    final int[] framePixels = frame.getPixels();
    final int scale = bigTable.getScale();
    // the rows of the frame at the same time on all cores
    IntStream.range(0, bigTable.getHeight())
        .parallel()
        .forEach(
            frameRow -> {
              final int firstRow = frameRow * scale * canvasWidth;
              int target = firstRow;
              for (int x = 0; x < bigTable.getWidth(); x++) {
                final int pixel = framePixels[frameRow * bigTable.getWidth() + x];
                for (int repeat = 0; repeat < scale; repeat++) {
                  canvasPixels[target++] = pixel;
                }
              }
              for (int repeat = 1; repeat < scale; repeat++) {
                System.arraycopy(
                    canvasPixels, firstRow, canvasPixels, firstRow + repeat * canvasWidth, bigTable.getWidth() * scale);
              }
            });
  }

  /**
   * The frame put together at the canvas' inner size straight from the fine 640 x 400 screen: every point takes the
   * same sub-point of its source point (the parts are moved, not stretched); the sky from the hi-res background.
   * Returns the canvas.
   */
  Picture composeFine(
      BigTable bigTable,
      Picture lowRes,
      Picture background,
      HighRes highRes,
      int canvasFineness,
      int canvasWidth,
      int canvasHeight) {
    final int canvasScale = getCanvasScale(bigTable, canvasFineness);
    final int fine = bigTable.getScale() * canvasScale;
    if (fineCanvas == null
        || fineCanvas.getScale() != canvasScale
        || fineCanvas.getWidth() != canvasWidth
        || fineCanvas.getHeight() != canvasHeight) {
      fineCanvas = new Picture(canvasWidth, canvasHeight, canvasScale, highRes, true);
    }
    final Picture canvas = fineCanvas;
    canvas.fill(Colour.BLACK);
    final int[] sky = highRes.getSkyPixels(background, WIDTH * fine, HEIGHT * fine);
    final int fineWidth = WIDTH * fine;
    final int stride = canvas.getInnerWidth();
    final int[] canvasPixels = canvas.getPixelsToChange();
    final int[] sources = bigTable.getSource();
    final int[] skySources = bigTable.getSkySource();
    final int[] lowResPixels = lowRes.getPixels(); // (fetched once, not for every point)
    final int tableWidth = bigTable.getWidth();
    final int columns = Math.min(tableWidth * fine, stride);
    // the rows at the same time on all cores
    IntStream.range(0, Math.min(bigTable.getHeight() * fine, canvas.getInnerHeight()))
        .parallel()
        .forEach(
            y -> {
              for (int x = 0; x < columns; x++) {
                final int coarse = (y / fine) * tableWidth + x / fine;
                final int source = sources[coarse];
                final int skySource = skySources[coarse];
                final int point = source >= 0 ? source : skySource;
                int colour = Colour.BLACK;
                if (point >= 0) {
                  final int index = ((point / WIDTH) * fine + y % fine) * fineWidth + (point % WIDTH) * fine + x % fine;
                  colour = source >= 0 ? lowResPixels[index] : Colour.opaque(sky[index]);
                }
                canvasPixels[y * stride + x] = colour;
              }
            });
    return canvas;
  }

  /**
   * How many times finer than built the fine canvas' frame is (for the paint palette on it).
   */
  static int getFrameFineness(BigTable bigTable, int canvasFineness) {
    return bigTable.getScale() * getCanvasScale(bigTable, canvasFineness);
  }

  /**
   * (01BA:28EA) The earth walls at the front corners: the lowest 16 h - 1 rows of a 128-point strip of the background,
   * as in the original relative to the left / right corner of the table.
   */
  void drawWalls(BigTable bigTable, TableOrigin origin, Picture canvas, Picture background) {
    final int scale = bigTable.getScale();
    final int cells = bigTable.getLandCells();
    final int leftX = scale * (bigTable.getVertexX() - 32 * bigTable.getCells());
    final int rightX = scale * (bigTable.getVertexX() + 32 * bigTable.getCells());
    final int cornerY = scale * (bigTable.getVertexY() + 16 * bigTable.getCells());
    final int[][] walls = {
      {origin.cellX(), origin.cellY() + cells, 256, leftX},
      {origin.cellX() + cells, origin.cellY() + cells, 384, rightX - WALL_WIDTH}
    };
    for (final int[] wall : walls) {
      final int rows = 16 * world.getPointHeight(wall[0], wall[1]) - 1;
      if (rows > 0) {
        final int top = WALL_ROWS - rows;
        canvas.copy(background, wall[3], cornerY - 49 + top, wall[2], WALL_STRIP_TOP + top, WALL_WIDTH, rows);
      }
    }
  }
}
