package pop2.fx;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.effect.BlendMode;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.transform.Affine;
import pop2.gfx.Colour;
import pop2.gfx.DrawCommand;
import pop2.gfx.GlowImage;
import pop2.gfx.HighRes;
import pop2.gfx.Picture;
import pop2.gfx.TextureShrinking;

/**
 * GPU ACCELERATED: draws the notes of a surface (pop2.gfx.DrawList) on a JavaFX canvas, which the graphics card draws.
 * Every picture drawn becomes a texture once and is loaded anew only when it changed; with hi-res pictures the hi-res
 * version is the texture, shrunk beforehand to the size it has on the screen (TextureShrinking) when that is smaller,
 * and the graphics card scales it smoothly (the original's pixels are enlarged point by point); the bloom's glow is
 * made here at a quarter of the size (pop2.gfx.Bloom, as without the switch) and the graphics card adds it enlarged.
 * Everything goes onto one canvas, the graphics card's only work per picture.
 *
 * <p>The result looks like the picture drawn without the switch, but not point for point: runs without a window always
 * draw without it.
 */
final class GpuRenderer {

  /**
   * A picture as the graphics card keeps it, which version of the picture that is, and whether it was made for smooth
   * drawing. Tells whether the picture has to be loaded anew.
   */
  private record Texture(int version, boolean smooth, WritableImage image) {
  }

  /**
   * The texture chosen for a picture: the image, its points per point of the picture, smoothed or point by point, and
   * the margin around the picture in the image (in points of the image).
   */
  private record Chosen(WritableImage image, double scaleX, double scaleY, boolean smooth, int margin) {
  }

  /**
   * Debugging aid (-Dpop2.debugGpuFullSizeTextures=true): hi-res textures always in their full size, the graphics card
   * shrinks them (as before the shrinking beforehand), to compare the two.
   */
  private static final boolean DEBUG_FULL_SIZE_TEXTURES = Boolean.getBoolean("pop2.debugGpuFullSizeTextures");

  /**
   * Shrunk hi-res textures are made for sizes in steps of 1 / SIZE_STEPS screen points per point of the original.
   */
  private static final int SIZE_STEPS = 256;

  /**
   * Sizes kept per hi-res picture at most (then made anew: the window was resized).
   */
  private static final int MAX_SIZES_PER_PICTURE = 3;

  /**
   * Smooth textures get a margin of one point around the picture, and every see-through point next to a visible one
   * takes its colour: smoothing mixes neighbouring points, and without this the edges of pictures side by side would
   * become half see-through and show dark seams.
   */
  private static final int SMOOTH_MARGIN = 1;

  /**
   * The middle of a texture's first point.
   */
  private static final double HALF_POINT = 0.5;

  /**
   * From this many points a picture drawn point by point is loaded through a shared buffer (only its changed rows).
   */
  private static final int LARGE_PICTURE = 65536;

  private static final int[][] NEIGHBOURS = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1}};

  private final Map<Picture, Texture> textures = new WeakHashMap<>();

  private final LandLayer landLayer = new LandLayer();

  /**
   * The glow's texture (a new one when its size changed).
   */
  private WritableImage glowTexture;

  /**
   * Large pictures (the big table, put together here) are loaded through a shared buffer: only their changed rows.
   */
  private final Map<Picture, FrameUpload> largeTextures = new WeakHashMap<>();

  /**
   * Hi-res pictures shrunk to the size on the screen: per hi-res picture, per size step.
   */
  private final Map<Picture, Map<Integer, WritableImage>> shrunkTextures = new WeakHashMap<>();

  /**
   * JavaFX 12 or newer can draw images point by point (older ones always smooth).
   */
  private final boolean smoothingSwitchable = JavaFxVersion.isSmoothingSwitchable();

  /**
   * Draws the notes of the surface on the canvas (the whole surface on the whole canvas), the bloom's glow added where
   * it is noted; outputScale: device points per canvas point (edges lie on whole device points).
   */
  void draw(Canvas canvas, Picture surface, double outputScale) {
    final double unit = canvas.getWidth() / surface.getInnerWidth();
    drawCommands(canvas, surface.getDrawList().getCommands(), unit, new Grid(outputScale));
  }

  /**
   * The notes on a canvas, cleared first (see-through).
   */
  private void drawCommands(Canvas canvas, List<DrawCommand> commands, double unit, Grid grid) {
    final GraphicsContext graphics = canvas.getGraphicsContext2D();
    resetGraphics(graphics);
    graphics.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
    for (final DrawCommand command : commands) {
      final double factor = command.getTarget().getScale() * unit; // (canvas points per point of the picture drawn on)
      switch (command.getKind()) {
        case FILL_ALL -> fill(graphics, command.getColour(), 0, 0, canvas.getWidth(), canvas.getHeight());
        case FILL ->
            fill(
                graphics,
                command.getColour(),
                grid.snap(command.getX() * factor),
                grid.snap(command.getY() * factor),
                grid.snap((command.getX() + command.getWidth()) * factor),
                grid.snap((command.getY() + command.getHeight()) * factor));
        case IMAGE -> drawImage(graphics, command, factor, grid);
        case SCALED -> drawScaled(graphics, command, factor, grid);
        case LINE -> drawLine(graphics, command, factor, grid);
        case POLYGON -> drawPolygon(graphics, command, factor);
        case GLOW -> drawGlow(graphics, command.getGlowImage(), factor);
        case LAND -> landLayer.draw(graphics, command, factor, grid.outputScale());
      }
    }
  }

  private static void resetGraphics(GraphicsContext graphics) {
    graphics.setTransform(new Affine());
    graphics.setGlobalAlpha(1);
    graphics.setGlobalBlendMode(BlendMode.SRC_OVER);
    graphics.setEffect(null);
  }

  /**
   * Keeps edges sharp when the size on the screen is not a whole multiple.
   *
   * <p>Device points: canvas coordinates rounded to whole points of the screen (no soft edges between pictures side by
   * side).
   */
  private record Grid(double outputScale) {

    double snap(double value) {
      return Math.round(value * outputScale) / outputScale;
    }
  }

  /**
   * A rectangle set to a colour (the colour replaces what is there, as on the picture).
   */
  private static void fill(GraphicsContext graphics, int colour, double left, double top, double right, double bottom) {
    if (right <= left || bottom <= top) {
      return;
    }
    final int alpha = Colour.alphaOf(colour);
    if (alpha < 255) {
      graphics.clearRect(left, top, right - left, bottom - top);
    }
    if (alpha > 0) {
      graphics.setFill(toColour(colour));
      graphics.fillRect(left, top, right - left, bottom - top);
    }
  }

  private static Color toColour(int colour) {
    return Color.rgb(
        Colour.redOf(colour), Colour.greenOf(colour), Colour.blueOf(colour), Colour.alphaOf(colour) / 255.0);
  }

  private void drawImage(GraphicsContext graphics, DrawCommand command, double factor, Grid grid) {
    final Picture source = command.getSource();
    final int partWidth = Math.min(command.getSourceWidth(), source.getWidth() - command.getSourceX());
    final int partHeight = Math.min(command.getSourceHeight(), source.getHeight() - command.getSourceY());
    if (partWidth <= 0 || partHeight <= 0) {
      return;
    }
    final Chosen chosen = choose(command.getTarget(), source, factor * grid.outputScale());
    if (chosen == null) {
      return;
    }
    final double left = grid.snap(command.getX() * factor);
    final double top = grid.snap(command.getY() * factor);
    final double right = grid.snap((command.getX() + partWidth) * factor);
    final double bottom = grid.snap((command.getY() + partHeight) * factor);
    if (!command.isBlend()) {
      graphics.clearRect(left, top, right - left, bottom - top); // (a copy replaces what is there)
    }
    setSmoothing(graphics, chosen.smooth());
    graphics.drawImage(
        chosen.image(),
        chosen.margin() + command.getSourceX() * chosen.scaleX(),
        chosen.margin() + command.getSourceY() * chosen.scaleY(),
        partWidth * chosen.scaleX(),
        partHeight * chosen.scaleY(),
        left,
        top,
        right - left,
        bottom - top);
  }

  private void drawScaled(GraphicsContext graphics, DrawCommand command, double factor, Grid grid) {
    final Picture source = command.getSource();
    if (source.getWidth() == 0 || source.getHeight() == 0) {
      return;
    }
    final double screenScale =
        Math.max(command.getWidth() / (double) source.getWidth(), command.getHeight() / (double) source.getHeight())
            * factor
            * grid.outputScale();
    final Chosen chosen = choose(command.getTarget(), source, screenScale);
    if (chosen == null) {
      return;
    }
    final double left = grid.snap(command.getX() * factor);
    final double top = grid.snap(command.getY() * factor);
    setSmoothing(graphics, chosen.smooth());
    graphics.drawImage(
        chosen.image(),
        chosen.margin(),
        chosen.margin(),
        source.getWidth() * chosen.scaleX(),
        source.getHeight() * chosen.scaleY(),
        left,
        top,
        grid.snap((command.getX() + command.getWidth()) * factor) - left,
        grid.snap((command.getY() + command.getHeight()) * factor) - top);
  }

  /**
   * A horizontal line as the picture draws it: x1 to x2 (included), the thickness around y.
   */
  private static void drawLine(GraphicsContext graphics, DrawCommand command, double factor, Grid grid) {
    final int top = Picture.getLineTop(command.getY(), command.getHeight());
    fill(
        graphics,
        command.getColour(),
        grid.snap(command.getX() * factor),
        grid.snap(top * factor),
        grid.snap((command.getWidth() + 1) * factor),
        grid.snap((top + command.getHeight()) * factor));
  }

  private static void drawPolygon(GraphicsContext graphics, DrawCommand command, double factor) {
    final int[][] corners = command.getCorners();
    final double[] xs = new double[corners.length];
    final double[] ys = new double[corners.length];
    for (int index = 0; index < corners.length; index++) {
      xs[index] = (corners[index][0] + 0.5) * factor;
      ys[index] = (corners[index][1] + 0.5) * factor;
    }
    graphics.setStroke(toColour(command.getColour()));
    graphics.setLineWidth(command.getHeight() * factor);
    if (corners.length <= 2) {
      graphics.strokePolyline(xs, ys, corners.length);
    } else {
      graphics.strokePolygon(xs, ys, corners.length);
    }
  }

  /**
   * The bloom's glow (at a quarter of the size, opaque, black where nothing glows) enlarged smoothly over the picture
   * and added to it (each colour at most full). Light point (x, y) is full at the picture's point (x, y) times the
   * glow's enlargement; factor: canvas points per point of the picture.
   */
  private void drawGlow(GraphicsContext graphics, GlowImage glow, double factor) {
    if (glow == null || glow.width() < 2 || glow.height() < 2) {
      return;
    }
    if (glowTexture == null || glowTexture.getWidth() != glow.width() || glowTexture.getHeight() != glow.height()) {
      glowTexture = new WritableImage(glow.width(), glow.height());
    }
    glowTexture
        .getPixelWriter()
        .setPixels(0, 0, glow.width(), glow.height(), PixelFormat.getIntArgbInstance(), glow.pixels(), 0, glow.width());
    final double scale = glow.pointsPerPixel() * factor;
    graphics.setGlobalBlendMode(BlendMode.ADD);
    setSmoothing(graphics, true);
    graphics.drawImage(
        glowTexture,
        HALF_POINT,
        HALF_POINT,
        glow.width() - 1,
        glow.height() - 1,
        0,
        0,
        (glow.width() - 1) * scale,
        (glow.height() - 1) * scale);
    graphics.setGlobalBlendMode(BlendMode.SRC_OVER);
  }

  /**
   * The texture for a picture drawn on a surface: with hi-res pictures its hi-res version (smoothed; shrunk beforehand
   * when it is larger than on the screen), else its own points (enlarged point by point); null for an empty picture.
   * screenScale: points of the screen per point of the picture.
   */
  private Chosen choose(Picture target, Picture source, double screenScale) {
    final HighRes highRes = target.getHighRes();
    if (highRes != null && !source.isHighRes()) {
      final Picture hiRes = highRes.getTexture(source);
      if (hiRes != null && source.getWidth() > 0 && source.getHeight() > 0) {
        return chooseHighRes(hiRes, source, screenScale, highRes.isLandBlock(source));
      }
    }
    // (JavaFX before 12 always smooths: then the picture's own points need the margin too)
    final boolean smooth = !smoothingSwitchable;
    final WritableImage image = getImage(source, smooth);
    return image == null
        ? null
        : new Chosen(image, source.getScale(), source.getScale(), smooth, smooth ? SMOOTH_MARGIN : 0);
  }

  /**
   * The hi-res texture: in full size when the screen shows it at least as large, else shrunk to the size on the screen
   * (rounded to a size step); a block of the land with hard edges (see TextureShrinking.shrink) and grown by one point
   * into its see-through neighbours: each block's place is rounded to whole points of the screen on its own, and
   * without the overlap a point between two blocks could stay uncovered (dark dots and lines along the seams).
   */
  private Chosen chooseHighRes(Picture hiRes, Picture source, double screenScale, boolean landBlock) {
    final int step = (int) Math.round(screenScale * SIZE_STEPS);
    final int width = Math.max(1, (int) Math.round(source.getWidth() * (double) step / SIZE_STEPS));
    final int height = Math.max(1, (int) Math.round(source.getHeight() * (double) step / SIZE_STEPS));
    if (DEBUG_FULL_SIZE_TEXTURES || width >= hiRes.getWidth() || height >= hiRes.getHeight()) {
      final WritableImage image = getImage(hiRes, true);
      return image == null
          ? null
          : new Chosen(
              image,
              hiRes.getWidth() / (double) source.getWidth(),
              hiRes.getHeight() / (double) source.getHeight(),
              true,
              SMOOTH_MARGIN);
    }
    final Map<Integer, WritableImage> sizes = shrunkTextures.computeIfAbsent(hiRes, picture -> new HashMap<>());
    WritableImage image = sizes.get(step);
    if (image == null) {
      if (sizes.size() >= MAX_SIZES_PER_PICTURE) {
        sizes.clear();
      }
      final int[] shrunk =
          TextureShrinking.shrink(
              hiRes.getPixels(), hiRes.getInnerWidth(), hiRes.getInnerHeight(), width, height, landBlock);
      final int imageWidth = width + 2 * SMOOTH_MARGIN;
      final int imageHeight = height + 2 * SMOOTH_MARGIN;
      image = new WritableImage(imageWidth, imageHeight);
      image
          .getPixelWriter()
          .setPixels(
              0,
              0,
              imageWidth,
              imageHeight,
              PixelFormat.getIntArgbInstance(),
              landBlock ? getExtended(shrunk, width, height) : getBordered(shrunk, width, height),
              0,
              imageWidth);
      sizes.put(step, image);
    }
    return new Chosen(
        image, width / (double) source.getWidth(), height / (double) source.getHeight(), true, SMOOTH_MARGIN);
  }

  /**
   * The picture with a margin of one point, each point of the margin the nearest point of the picture (pictures side by
   * side get no half see-through edge where they meet; see-through points inside stay see-through: at the size of the
   * screen a point taking a neighbour's colour would show).
   */
  private static int[] getBordered(int[] pixels, int width, int height) {
    final int borderedWidth = width + 2 * SMOOTH_MARGIN;
    final int borderedHeight = height + 2 * SMOOTH_MARGIN;
    final int[] bordered = new int[borderedWidth * borderedHeight];
    for (int row = 0; row < borderedHeight; row++) {
      final int y = Math.max(0, Math.min(height - 1, row - SMOOTH_MARGIN));
      for (int column = 0; column < borderedWidth; column++) {
        final int x = Math.max(0, Math.min(width - 1, column - SMOOTH_MARGIN));
        bordered[row * borderedWidth + column] = pixels[y * width + x];
      }
    }
    return bordered;
  }

  /**
   * The texture of a picture's inner points (for smooth drawing with the margin), loaded anew when the picture changed.
   */
  private WritableImage getImage(Picture picture, boolean smooth) {
    final int width = picture.getInnerWidth();
    final int height = picture.getInnerHeight();
    if (width == 0 || height == 0) {
      return null;
    }
    if (!smooth && width * height >= LARGE_PICTURE) {
      return getLargeImage(picture, width, height);
    }
    final Texture known = textures.get(picture);
    if (known != null && known.version() == picture.getVersion() && known.smooth() == smooth) {
      return known.image();
    }
    final int margin = smooth ? SMOOTH_MARGIN : 0;
    final int imageWidth = width + 2 * margin;
    final int imageHeight = height + 2 * margin;
    final WritableImage image =
        known != null && known.image().getWidth() == imageWidth && known.image().getHeight() == imageHeight
            ? known.image()
            : new WritableImage(imageWidth, imageHeight);
    final int[] pixels = smooth ? getExtended(picture.getPixels(), width, height) : picture.getPixels();
    image
        .getPixelWriter()
        .setPixels(0, 0, imageWidth, imageHeight, PixelFormat.getIntArgbInstance(), pixels, 0, imageWidth);
    textures.put(picture, new Texture(picture.getVersion(), smooth, image));
    return image;
  }

  /**
   * The texture of a large picture drawn point by point (the big table, put together here every picture): loaded
   * through a shared buffer, only the rows that changed (FrameUpload), and only when the picture changed.
   */
  private WritableImage getLargeImage(Picture picture, int width, int height) {
    final FrameUpload upload = largeTextures.computeIfAbsent(picture, unused -> new FrameUpload());
    final Texture known = textures.get(picture);
    if (known != null && known.version() == picture.getVersion() && !known.smooth()) {
      return upload.getSized(width, height);
    }
    final WritableImage image = upload.show(picture);
    textures.put(picture, new Texture(picture.getVersion(), false, image));
    return image;
  }

  /**
   * The picture with a margin of one point, each see-through point (margin included) next to a visible one set to that
   * one's colour.
   */
  private static int[] getExtended(int[] pixels, int width, int height) {
    final int extendedWidth = width + 2 * SMOOTH_MARGIN;
    final int extendedHeight = height + 2 * SMOOTH_MARGIN;
    final int[] extended = new int[extendedWidth * extendedHeight];
    for (int row = 0; row < extendedHeight; row++) {
      for (int column = 0; column < extendedWidth; column++) {
        final int x = column - SMOOTH_MARGIN;
        final int y = row - SMOOTH_MARGIN;
        final int own = x >= 0 && x < width && y >= 0 && y < height ? pixels[y * width + x] : 0;
        extended[row * extendedWidth + column] =
            Colour.alphaOf(own) == 0 ? getVisibleNeighbour(pixels, width, height, x, y) : own;
      }
    }
    return extended;
  }

  /**
   * The colour of the first visible neighbour of a point (sides before corners), else see-through.
   */
  private static int getVisibleNeighbour(int[] pixels, int width, int height, int x, int y) {
    for (final int[] step : NEIGHBOURS) {
      final int neighbourX = x + step[0];
      final int neighbourY = y + step[1];
      if (neighbourX >= 0 && neighbourX < width && neighbourY >= 0 && neighbourY < height) {
        final int colour = pixels[neighbourY * width + neighbourX];
        if (Colour.alphaOf(colour) != 0) {
          return colour;
        }
      }
    }
    return 0;
  }

  private void setSmoothing(GraphicsContext graphics, boolean smooth) {
    if (smoothingSwitchable) {
      graphics.setImageSmoothing(smooth);
    }
  }
}
