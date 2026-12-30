package pop2.gfx;

import java.util.Arrays;
import pop2.logic.Bits;

/**
 * A picture in memory, and at the same time the surface on which the program draws: fills, lines and other pictures.
 *
 * <p>A picture as 32-bit ARGB pixels, row by row. The original's pictures are either fully transparent (alpha 0) or
 * opaque (alpha 255); hi-res replacements may have soft edges.
 *
 * <p>A drawing surface for hi-res pictures has the coordinates of a width x height picture but holds a picture `scale`
 * times as large; a picture drawn on it comes from its hi-res version (HighRes) or is enlarged point by point. Without
 * hi-res pictures (highRes null) the scale is 1 and nothing changes.
 *
 * <p>GPU ACCELERATED: a drawing surface can note what is drawn on it instead of drawing it ({@link #beginFrame}); the
 * window then draws the notes on the graphics card. Whoever needs the surface's points ({@link #getPixels}) gets them
 * drawn first (the notes are drawn as without the switch, and the rest of the picture goes on that way). Every change
 * counts up the picture's version, so that the graphics card knows when a picture it keeps has to be loaded anew.
 */
public final class Picture {

  /**
   * The alpha of an opaque point.
   */
  private static final int MAX_ALPHA = 255;

  private final int width;
  private final int height;

  /**
   * Inner points per point (1: a normal picture).
   */
  private final int scale;

  /**
   * The inner picture: (width * scale) x (height * scale), rows `stride` apart (a view: those of its surface).
   */
  private final int[] pixels;

  private final int stride;
  private final int rows;

  /**
   * Not null: a drawing surface for hi-res pictures.
   */
  private final HighRes highRes;

  /**
   * A surface without alpha channel (always opaque): sources are blended onto it as onto opaque points.
   */
  private final boolean opaque;

  /**
   * The notes of a surface whose drawing goes to the graphics card (null: drawn here); shared by its views.
   */
  private DrawList drawList;

  /**
   * The changes of the points: version and waiting notes (shared by the views).
   */
  private final PictureChanges changes;

  public int getWidth() {
    return width;
  }

  public int getHeight() {
    return height;
  }

  /**
   * Width of the inner picture.
   */
  public int getInnerWidth() {
    return stride;
  }

  public int getInnerHeight() {
    return rows;
  }

  public Picture(int width, int height) {
    this(width, height, new int[width * height]);
  }

  public Picture(int width, int height, int[] pixels) {
    this.width = width;
    this.height = height;
    this.pixels = pixels;
    scale = 1;
    highRes = null;
    opaque = false;
    stride = width;
    rows = height;
    changes = new PictureChanges();
  }

  /**
   * A drawing surface for hi-res pictures (highRes not null; else a normal picture) with scale inner points per point;
   * opaque: without alpha channel.
   */
  public Picture(int width, int height, int scale, HighRes highRes, boolean opaque) {
    this.width = width;
    this.height = height;
    this.scale = highRes == null ? 1 : scale;
    this.highRes = highRes;
    this.opaque = opaque;
    stride = width * this.scale;
    rows = height * this.scale;
    pixels = new int[stride * rows];
    changes = new PictureChanges();
  }

  private Picture(Picture surface, int scale) {
    width = surface.stride / scale;
    height = surface.rows / scale;
    this.scale = scale;
    highRes = surface.highRes;
    opaque = surface.opaque;
    pixels = surface.pixels;
    stride = surface.stride;
    rows = surface.rows;
    drawList = surface.drawList;
    changes = surface.changes;
  }

  /**
   * A copy of the picture with its points as they are now (for notes still to be drawn).
   */
  private Picture(Picture original, int[] copiedPixels) {
    width = original.width;
    height = original.height;
    scale = original.scale;
    highRes = original.highRes;
    opaque = original.opaque;
    pixels = copiedPixels;
    stride = original.stride;
    rows = original.rows;
    changes = new PictureChanges();
  }

  /**
   * A new picture on this surface: drawn at once, or noted (for the graphics card, or to be drawn here in bands on all
   * cores).
   */
  public void beginFrame(FrameDrawing drawing) {
    if (isRecorded() && !drawList.isForGpu()) {
      getPixels(); // (notes for the bands nobody needed yet: drawn now, as drawing at once would have done)
    }
    if (drawing == FrameDrawing.DIRECT) {
      drawList = null;
      return;
    }
    if (drawList == null) {
      drawList = new DrawList();
    }
    drawList.restart(drawing == FrameDrawing.GPU, getVersion());
  }

  /**
   * The picture's version when the noting of the current picture began (beginFrame; -1: no notes).
   */
  public int getFrameStartVersion() {
    return drawList == null ? -1 : drawList.getStartVersion();
  }

  /**
   * The notes of the current picture are not drawn: the surface already shows the same (the same notes, setting every
   * point, were drawn last, and nothing changed the surface since).
   */
  public void keepWithoutDrawing() {
    if (isRecorded()) {
      drawList.dropWithoutDrawing();
    }
  }

  /**
   * A copy of the points with which a picture noted for the graphics card goes on (continueFrame; kept and reused from
   * picture to picture).
   */
  private Picture startCopy;

  /**
   * What was drawn so far stays (drawn here at once, e.g. put together point by point); what is drawn from now on is
   * noted again (for the graphics card it first draws a copy of the points as they are).
   */
  public void continueFrame(FrameDrawing drawing) {
    if (drawing == FrameDrawing.DIRECT || isRecorded()) {
      return;
    }
    beginFrame(drawing);
    if (drawing == FrameDrawing.GPU) {
      if (startCopy == null || startCopy.pixels.length != pixels.length) {
        startCopy = new Picture(this, new int[pixels.length]);
      }
      if (java.util.Arrays.mismatch(pixels, startCopy.pixels) >= 0) { // (unchanged: the same version, not loaded anew)
        System.arraycopy(pixels, 0, startCopy.pixels, 0, pixels.length);
        startCopy.changes.countUp();
      }
      copyPoints(startCopy);
    }
  }

  /**
   * The points of a picture of the same size noted as they are (copied, not blended).
   */
  private void copyPoints(Picture same) {
    if (!isNoted(DrawCommand.image(this, same, 0, 0, 0, 0, width, height, false))) {
      draw(same, 0, 0, 0, 0, width, height, false);
    }
  }

  /**
   * Is what is drawn on this surface still only noted (for the graphics card or for the bands)?
   */
  public boolean isRecorded() {
    return drawList != null && drawList.isActive();
  }

  /**
   * Is what is drawn on this surface still only noted, for the graphics card?
   */
  public boolean isNotedForGpu() {
    return isRecorded() && drawList.isForGpu();
  }

  /**
   * Has the other picture the same size and points (only pictures of at most mostPoints inner points are compared;
   * larger ones count as different)?
   */
  boolean isSamePicture(Picture other, int mostPoints) {
    return width == other.width
        && height == other.height
        && scale == other.scale
        && stride == other.stride
        && rows == other.rows
        && stride * rows <= mostPoints
        && java.util.Arrays.equals(pixels, 0, stride * rows, other.pixels, 0, stride * rows);
  }

  /**
   * Does the picture share its points with the other one (the same surface or a view of it)?
   */
  public boolean isSharingPixels(Picture other) {
    return other.pixels == pixels;
  }

  /**
   * The notes of this surface (null: none).
   */
  public DrawList getDrawList() {
    return drawList;
  }

  public int getVersion() {
    return changes.getVersion();
  }

  public HighRes getHighRes() {
    return highRes;
  }

  /**
   * Notes a drawing on the graphics card's list, if this surface keeps one; false: draw it here.
   */
  private boolean isNoted(DrawCommand command) {
    final Picture source = command.getSource();
    if (source != null && source.isRecorded()) {
      source.getPixels(); // (a surface still only noted is drawn first: its points are needed)
    }
    noteChange();
    if (!isRecorded()) {
      return false;
    }
    drawList.add(command);
    if (source != null) {
      source.addWaitingNote(command);
    }
    return true;
  }

  /**
   * The points are about to change: the version counts up, and the notes still to draw this picture get a copy of it as
   * it is.
   */
  private void noteChange() {
    changes.countUp();
    if (!changes.isWaitedFor()) {
      return;
    }
    final int[] copiedPixels = pixels.clone();
    final java.util.Map<Picture, Picture> copies = new java.util.IdentityHashMap<>();
    for (final DrawCommand command : changes.takeWaitingNotes()) {
      command.setSource(copies.computeIfAbsent(command.getSource(), source -> new Picture(source, copiedPixels)));
    }
  }

  /**
   * A note on a surface that draws this picture waits until it is drawn (until then the picture is copied before it
   * changes).
   */
  void addWaitingNote(DrawCommand command) {
    changes.addWaitingNote(command);
  }

  void removeWaitingNote(DrawCommand command) {
    changes.removeWaitingNote(command);
  }

  /**
   * The same inner picture with `newScale` inner points per point (a multiple of this scale): drawing on the view draws
   * on this surface, newScale / scale times as large.
   */
  public Picture view(int newScale) {
    return new Picture(this, newScale);
  }

  /**
   * A drawing surface for hi-res pictures?
   */
  public boolean isHighRes() {
    return highRes != null;
  }

  /**
   * Colour numbers (Formats.TRANSPARENT = no pixel) through a palette of ARGB values.
   */
  public static Picture fromIndexed(byte[] colourNumbers, int width, int height, int[] palette) {
    final int[] pixels = new int[width * height];
    for (int index = 0; index < pixels.length; index++) {
      final int colourNumber = Bits.unsignedByte(colourNumbers[index]);
      pixels[index] = colourNumber == Formats.TRANSPARENT ? 0 : palette[colourNumber];
    }
    return new Picture(width, height, pixels);
  }

  /**
   * The top `rows` rows (a sinking tree, a cut-off lightning column).
   */
  public Picture topRows(int rows) {
    final int rowCount = Math.max(0, Math.min(height, rows));
    final int[] topPixels = new int[width * rowCount];
    System.arraycopy(pixels, 0, topPixels, 0, topPixels.length);
    return new Picture(width, rowCount, topPixels);
  }

  public void fill(int colour) {
    if (isRecorded()) {
      drawList.clear(); // (everything noted before is covered)
    }
    if (!isNoted(DrawCommand.fillAll(this, colour))) {
      fillAllPixels(colour);
    }
  }

  void fillAllPixels(int colour) {
    fillAllRows(colour, 0, getInnerHeight());
  }

  /**
   * The inner rows fromRow to toRow (excluded) of the whole surface in a colour.
   */
  void fillAllRows(int colour, int fromRow, int toRow) {
    java.util.Arrays.fill(pixels, fromRow * stride, toRow * stride, colour);
  }

  public void fill(int colour, int x, int y, int fillWidth, int fillHeight) {
    if (!isNoted(DrawCommand.fill(this, colour, x, y, fillWidth, fillHeight))) {
      fillPixels(colour, x, y, fillWidth, fillHeight);
    }
  }

  void fillPixels(int colour, int x, int y, int fillWidth, int fillHeight) {
    fillRows(colour, x, y, fillWidth, fillHeight, 0, getInnerHeight());
  }

  /**
   * A rectangle in a colour, only in the inner rows fromRow to toRow (excluded).
   */
  void fillRows(int colour, int x, int y, int fillWidth, int fillHeight, int fromRow, int toRow) {
    final int stride = getInnerWidth();
    final int clipLeft = Math.max(0, x * scale);
    final int clipTop = Math.max(fromRow, y * scale);
    final int clipRight = Math.min(stride, (x + fillWidth) * scale);
    final int clipBottom = Math.min(toRow, Math.min(getInnerHeight(), (y + fillHeight) * scale));
    for (int row = clipTop; row < clipBottom; row++) {
      java.util.Arrays.fill(pixels, row * stride + clipLeft, row * stride + Math.max(clipLeft, clipRight), colour);
    }
  }

  /**
   * One point (scale x scale inner points).
   */
  public void setPixel(int x, int y, int colour) {
    if (isNoted(DrawCommand.fill(this, colour, x, y, 1, 1))) {
      return;
    }
    if (scale == 1) {
      if (0 <= x && x < width && 0 <= y && y < height) {
        pixels[y * stride + x] = colour;
      }
      return;
    }
    fillPixels(colour, x, y, 1, 1);
  }

  /**
   * Draw src at (x, y), clipped; source over destination (alpha).
   */
  public void blit(Picture source, int x, int y) {
    blit(source, x, y, 0, 0, source.width, source.height);
  }

  /**
   * Draw the part (sx, sy, sw, sh) of src at (x, y), clipped.
   */
  public void blit(Picture source, int x, int y, int sourceX, int sourceY, int sourceWidth, int sourceHeight) {
    if (!isNoted(DrawCommand.image(this, source, x, y, sourceX, sourceY, sourceWidth, sourceHeight, true))) {
      draw(source, x, y, sourceX, sourceY, sourceWidth, sourceHeight, true);
    }
  }

  /**
   * Copy a part without blending (the original's block copies of the background). On a surface for hi-res pictures
   * blended as any picture: the hi-res version, shrunk smoothly, may be a little see-through at its edges, and what was
   * drawn before stays underneath.
   */
  public void copy(Picture source, int x, int y, int sourceX, int sourceY, int sourceWidth, int sourceHeight) {
    final boolean blend = highRes != null;
    if (!isNoted(DrawCommand.image(this, source, x, y, sourceX, sourceY, sourceWidth, sourceHeight, blend))) {
      draw(source, x, y, sourceX, sourceY, sourceWidth, sourceHeight, blend);
    }
  }

  /**
   * The source as drawn on this surface, (width * scale) x (height * scale), or null: its own pixels (enlarged point by
   * point while drawing when it is a normal picture on a surface for hi-res pictures).
   */
  int[] getSourcePixels(Picture source) {
    if (highRes == null) {
      return null;
    }
    if (source.highRes != null) { // another surface: its inner picture, enlarged point by point
      return source.scale == scale
          ? null
          : Scaling.scalePointwise(
              source.pixels,
              source.getInnerWidth(),
              source.getInnerHeight(),
              source.width * scale,
              source.height * scale);
    }
    return highRes.getScaled(source, source.width * scale, source.height * scale);
  }

  void draw(Picture source, int x, int y, int sourceX, int sourceY, int sourceWidth, int sourceHeight, boolean blend) {
    drawRows(
        getSourcePixels(source),
        source,
        new int[] {x, y, sourceX, sourceY, sourceWidth, sourceHeight},
        blend,
        0,
        getInnerHeight());
  }

  /**
   * A part of a picture (area: x, y, source x, y, width, height) with its points for this surface (getSourcePixels;
   * null: its own), only in the inner rows fromRow to toRow (excluded).
   */
  void drawRows(int[] sourcePixels, Picture source, int[] area, boolean blend, int fromRow, int toRow) {
    final int x = area[0];
    final int y = area[1];
    final int sourceX = area[2];
    final int sourceY = area[3];
    final int sourceWidth = area[4];
    final int sourceHeight = area[5];
    int[] image = sourcePixels;
    int factor = 1; // (source points enlarged while drawing)
    if (image == null) {
      image = source.pixels;
      if (highRes != null && source.highRes == null) {
        factor = scale;
      }
    }
    final int sourceStride = image == source.pixels ? source.stride : source.width * scale;
    final int partWidth = Math.min(sourceWidth, source.width - sourceX) * scale;
    final int partHeight = Math.min(sourceHeight, source.height - sourceY) * scale;
    final int left = x * scale;
    final int top = y * scale;
    final int stride = getInnerWidth();
    final int clipLeft = Math.max(0, left);
    final int clipTop = Math.max(fromRow, top);
    final int clipRight = Math.min(stride, left + partWidth);
    final int clipBottom = Math.min(toRow, Math.min(getInnerHeight(), top + partHeight));
    final int innerSourceX = sourceX * scale;
    final int innerSourceY = sourceY * scale;
    for (int row = clipTop; row < clipBottom; row++) {
      final int sourceRow = (innerSourceY + row - top) / factor;
      int targetIndex = row * stride + clipLeft;
      if (factor == 1) { // the same points without a division per point
        final int sourceIndex = sourceRow * sourceStride + innerSourceX + clipLeft - left;
        if (!blend) {
          System.arraycopy(image, sourceIndex, pixels, targetIndex, clipRight - clipLeft);
          continue;
        }
        for (int column = 0; column < clipRight - clipLeft; column++, targetIndex++) {
          final int colour = image[sourceIndex + column];
          final int alpha = Colour.alphaOf(colour);
          if (alpha == 255) {
            pixels[targetIndex] = colour;
          } else if (alpha != 0) {
            pixels[targetIndex] = blendOver(colour, pixels[targetIndex], opaque);
          }
        }
        continue;
      }
      for (int column = clipLeft; column < clipRight; column++, targetIndex++) {
        final int colour = image[sourceRow * sourceStride + (innerSourceX + column - left) / factor];
        if (!blend) {
          pixels[targetIndex] = colour;
          continue;
        }
        final int alpha = Colour.alphaOf(colour);
        if (alpha == 255) {
          pixels[targetIndex] = colour;
        } else if (alpha != 0) {
          pixels[targetIndex] = blendOver(colour, pixels[targetIndex], opaque);
        }
      }
    }
  }

  /**
   * The source stretched to (x, y, w, h): its hi-res version in that size, or enlarged point by point.
   */
  public void blitScaled(Picture source, int x, int y, int scaledWidth, int scaledHeight) {
    if (!isNoted(DrawCommand.scaled(this, source, x, y, scaledWidth, scaledHeight))) {
      drawScaled(source, x, y, scaledWidth, scaledHeight);
    }
  }

  void drawScaled(Picture source, int x, int y, int scaledWidth, int scaledHeight) {
    drawInnerRows(getScaledInner(source, scaledWidth, scaledHeight), x, y, 0, getInnerHeight());
  }

  /**
   * The source stretched to scaledWidth x scaledHeight points of this surface, as an inner picture.
   */
  Picture getScaledInner(Picture source, int scaledWidth, int scaledHeight) {
    int[] image = highRes != null ? highRes.getScaled(source, scaledWidth * scale, scaledHeight * scale) : null;
    if (image == null) {
      image =
          Scaling.scalePointwise(source.pixels, source.width, source.height, scaledWidth * scale, scaledHeight * scale);
    }
    return new Picture(scaledWidth * scale, scaledHeight * scale, image);
  }

  /**
   * An inner picture (already in this surface's scale) drawn at the point (x, y), only in the inner rows fromRow to
   * toRow (excluded).
   */
  void drawInnerRows(Picture inner, int x, int y, int fromRow, int toRow) {
    final int stride = getInnerWidth();
    for (int row = Math.max(0, fromRow - y * scale); row < inner.height; row++) {
      final int targetRow = y * scale + row;
      if (targetRow >= Math.min(toRow, getInnerHeight())) {
        break;
      }
      for (int column = Math.max(0, -x * scale); column < inner.width; column++) {
        final int targetColumn = x * scale + column;
        if (targetColumn >= stride) {
          break;
        }
        final int colour = inner.pixels[row * inner.width + column];
        final int alpha = Colour.alphaOf(colour);
        final int index = targetRow * stride + targetColumn;
        if (alpha == 255) {
          pixels[index] = colour;
        } else if (alpha != 0) {
          pixels[index] = blendOver(colour, pixels[index], opaque);
        }
      }
    }
  }

  /**
   * A horizontal line over the points x1 to x2 (both included), `lineWidth` points thick, y in the middle (the upper
   * one of two middle rows).
   */
  public void drawHorizontalLine(int colour, int x1, int x2, int y, int lineWidth) {
    if (!isNoted(DrawCommand.line(this, colour, x1, x2, y, lineWidth))) {
      drawLinePixels(colour, x1, x2, y, lineWidth);
    }
  }

  void drawLinePixels(int colour, int x1, int x2, int y, int lineWidth) {
    drawLineRows(colour, new int[] {x1, x2, y}, lineWidth, 0, getInnerHeight());
  }

  /**
   * The horizontal line (ends: x1, x2, y) only in the inner rows fromRow to toRow (excluded).
   */
  void drawLineRows(int colour, int[] ends, int lineWidth, int fromRow, int toRow) {
    final int x1 = ends[0];
    final int x2 = ends[1];
    final int y = ends[2];
    final int top = getLineTop(y, lineWidth) * scale;
    final int stride = getInnerWidth();
    final int bottom = Math.min(toRow, Math.min(getInnerHeight(), top + lineWidth * scale));
    final int left = Math.max(0, x1 * scale);
    final int right = Math.min(stride, (x2 + 1) * scale);
    for (int row = Math.max(fromRow, Math.max(0, top)); row < bottom && left < right; row++) {
      Arrays.fill(pixels, row * stride + left, row * stride + right, colour);
    }
  }

  /**
   * The first row (or column) of a line `lineWidth` points thick around `middle`.
   */
  public static int getLineTop(int middle, int lineWidth) {
    return middle - (lineWidth - 1) / 2;
  }

  /**
   * The outline of a polygon, `lineWidth` points thick, in the points of this picture (two corners: the line between
   * them).
   */
  public void drawPolygonOutline(int colour, int[][] corners, int lineWidth) {
    if (!isNoted(DrawCommand.polygon(this, colour, corners, lineWidth))) {
      drawPolygonPixels(colour, corners, lineWidth);
    }
  }

  void drawPolygonPixels(int colour, int[][] corners, int lineWidth) {
    for (int index = 0; index < corners.length; index++) {
      final int[] from = corners[index];
      final int[] to = corners[(index + 1) % corners.length];
      drawSlantedLine(colour, from, to, lineWidth);
    }
  }

  /**
   * A line between two points (both included): evenly spaced points along its longer direction, each a square of the
   * line's thickness, in the finer points of the inner picture.
   */
  private void drawSlantedLine(int colour, int[] from, int[] to, int lineWidth) {
    final int side = lineWidth * scale;
    final int startX = getLineTop(from[0], lineWidth) * scale;
    final int startY = getLineTop(from[1], lineWidth) * scale;
    final int wayX = (to[0] - from[0]) * scale;
    final int wayY = (to[1] - from[1]) * scale;
    final int steps = Math.max(1, Math.max(Math.abs(wayX), Math.abs(wayY)));
    for (int step = 0; step <= steps; step++) {
      final double part = step / (double) steps;
      fillInner(colour, startX + (int) Math.round(wayX * part), startY + (int) Math.round(wayY * part), side);
    }
  }

  /**
   * A square of the inner picture set to a colour, clipped.
   */
  private void fillInner(int colour, int left, int top, int side) {
    final int right = Math.min(getInnerWidth(), left + side);
    for (int y = Math.max(0, top); y < Math.min(getInnerHeight(), top + side); y++) {
      for (int x = Math.max(0, left); x < right; x++) {
        pixels[y * stride + x] = colour;
      }
    }
  }

  /**
   * A colour laid over an opaque one: mixed by its alpha, the result opaque.
   */
  public static int blendOpaque(int source, int target) {
    final int alpha = Colour.alphaOf(source);
    return Colour.of(
        mix(Colour.redOf(source), Colour.redOf(target), alpha, MAX_ALPHA),
        mix(Colour.greenOf(source), Colour.greenOf(target), alpha, MAX_ALPHA),
        mix(Colour.blueOf(source), Colour.blueOf(target), alpha, MAX_ALPHA));
  }

  /**
   * A colour laid over another one. onOpaque: the other one belongs to a picture without see-through points. Else the
   * result covers what either of them covers, and each colour counts by the share it has in that.
   */
  static int blendOver(int source, int target, boolean onOpaque) {
    if (onOpaque || Colour.isOpaque(target)) {
      return blendOpaque(source, target);
    }
    final int sourceAlpha = Colour.alphaOf(source);
    // (measured in parts of 255 * 255)
    final int sourceShare = sourceAlpha * MAX_ALPHA;
    final int covered = sourceShare + Colour.alphaOf(target) * (MAX_ALPHA - sourceAlpha);
    if (covered == 0) {
      return 0;
    }
    final int colour =
        Colour.of(
            mix(Colour.redOf(source), Colour.redOf(target), sourceShare, covered),
            mix(Colour.greenOf(source), Colour.greenOf(target), sourceShare, covered),
            mix(Colour.blueOf(source), Colour.blueOf(target), sourceShare, covered));
    return Colour.withAlpha(colour, (covered + MAX_ALPHA / 2) / MAX_ALPHA);
  }

  /**
   * Two colour values mixed, the first with `share` of `whole`, rounded.
   */
  private static int mix(int first, int second, int share, int whole) {
    return (first * share + second * (whole - share) + whole / 2) / whole;
  }

  public int getScale() {
    return scale;
  }

  /**
   * The points (on a surface for the graphics card, what was noted is drawn first; the rest of the picture is then
   * drawn here).
   */
  public int[] getPixels() {
    if (isRecorded()) {
      noteChange();
      drawList.drawHere(rows);
    }
    return pixels;
  }

  /**
   * The points, to be changed directly (counted as a change of the picture).
   */
  public int[] getPixelsToChange() {
    final int[] changing = getPixels();
    noteChange();
    return changing;
  }

  /**
   * The land of a close-up in 3D: noted for the graphics card, or drawn here at once as the original does.
   */
  public void drawLand(DrawCommand.Land land) {
    if (!isNoted(DrawCommand.land(this, land))) {
      land.drawHere().run();
    }
  }

  /**
   * The bloom's glow: noted for the graphics card, or drawn here at once.
   */
  void noteGlow(Object key, java.util.function.Supplier<GlowImage> image, Runnable drawHere) {
    if (!isNoted(DrawCommand.glow(this, key, image, drawHere))) {
      drawHere.run();
    }
  }
}
