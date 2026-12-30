package pop2.gfx;

import java.util.Arrays;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * One drawing noted for the graphics card: what, on which picture (a surface or a view of it, in its points) and with
 * which values. It can also be drawn here, as the picture draws it without the switch.
 */
public final class DrawCommand {

  /**
   * The kinds of drawing that can be noted: filling, pictures, lines, outlines, the glow.
   */
  public enum Kind {

    /**
     * The whole surface set to a colour.
     */
    FILL_ALL,
    /**
     * A rectangle set to a colour (also a single point).
     */
    FILL,
    /**
     * A part of a picture (blended, or copied when blend is false).
     */
    IMAGE,
    /**
     * A picture stretched to a rectangle.
     */
    SCALED,
    /**
     * A horizontal line.
     */
    LINE,
    /**
     * The outline of a polygon.
     */
    POLYGON,
    /**
     * The bloom's glow of the noted parts.
     */
    GLOW,
    /**
     * The land in 3D.
     */
    LAND
  }

  private final Kind kind;
  private final Picture target;
  private final int colour;
  private final int x;
  private final int y;
  private final int width;
  private final int height;
  private Picture source;
  private final int sourceX;
  private final int sourceY;
  private final int sourceWidth;
  private final int sourceHeight;
  private final boolean blend;
  private final int[][] corners;
  private final Glow glow;
  private final Land land;

  /**
   * The source's version when noted (whether a later picture's note draws the same).
   */
  private final int sourceVersion;

  /**
   * (drawn in bands) The source's points for the target (IMAGE; null: its own) or the stretched source (SCALED), made
   * once before the bands are drawn.
   */
  private int[] preparedPixels;

  private Picture preparedScaled;

  /**
   * (drawn in bands) The values as the row-wise drawing takes them: x, y, source x, y, width, height (IMAGE) or x1, x2,
   * y (LINE).
   */
  private int[] preparedArea;

  /**
   * The bloom's glow: what makes it the same as an earlier one (its parts and strengths), the glow at a quarter of the
   * size for the graphics card (made when asked for) and how it is drawn here (the bloom's own arithmetic).
   */
  private record Glow(Object key, Supplier<GlowImage> image, Runnable drawHere) {
  }

  /**
   * The land in 3D: the scene, who draws it and how it is drawn here (as the original does).
   */
  public record Land(LandScene scene, LandEngine engine, Runnable drawHere) {
  }

  private DrawCommand(
      Kind kind,
      Picture target,
      int colour,
      int[] area,
      Picture source,
      int[] sourceArea,
      boolean blend,
      int[][] corners,
      Glow glow,
      Land land) {
    this.kind = kind;
    this.target = target;
    this.colour = colour;
    this.x = area[0];
    this.y = area[1];
    this.width = area[2];
    this.height = area[3];
    this.source = source;
    this.sourceX = sourceArea[0];
    this.sourceY = sourceArea[1];
    this.sourceWidth = sourceArea[2];
    this.sourceHeight = sourceArea[3];
    this.blend = blend;
    this.corners = corners;
    this.glow = glow;
    this.land = land;
    this.sourceVersion = source == null ? 0 : source.getVersion();
  }

  private static final int[] NONE = {0, 0, 0, 0};

  static DrawCommand fillAll(Picture target, int colour) {
    return new DrawCommand(Kind.FILL_ALL, target, colour, NONE, null, NONE, false, null, null, null);
  }

  static DrawCommand fill(Picture target, int colour, int x, int y, int width, int height) {
    return new DrawCommand(
        Kind.FILL, target, colour, new int[] {x, y, width, height}, null, NONE, false, null, null, null);
  }

  static DrawCommand image(
      Picture target,
      Picture source,
      int x,
      int y,
      int sourceX,
      int sourceY,
      int sourceWidth,
      int sourceHeight,
      boolean blend) {
    return new DrawCommand(
        Kind.IMAGE,
        target,
        0,
        new int[] {x, y, 0, 0},
        source,
        new int[] {sourceX, sourceY, sourceWidth, sourceHeight},
        blend,
        null,
        null,
        null);
  }

  static DrawCommand scaled(Picture target, Picture source, int x, int y, int width, int height) {
    return new DrawCommand(
        Kind.SCALED, target, 0, new int[] {x, y, width, height}, source, NONE, true, null, null, null);
  }

  /**
   * A horizontal line: from x (x1) to width (x2, included) at y, height = line width.
   */
  static DrawCommand line(Picture target, int colour, int x1, int x2, int y, int lineWidth) {
    return new DrawCommand(
        Kind.LINE, target, colour, new int[] {x1, y, x2, lineWidth}, null, NONE, false, null, null, null);
  }

  /**
   * A polygon's outline: corners, height = line width.
   */
  static DrawCommand polygon(Picture target, int colour, int[][] corners, int lineWidth) {
    return new DrawCommand(
        Kind.POLYGON, target, colour, new int[] {0, 0, 0, lineWidth}, null, NONE, false, corners, null, null);
  }

  /**
   * The bloom's glow: key, what makes it the same as an earlier one (equals); image, the glow at a quarter of the size
   * for the graphics card; drawHere, the glow drawn on the picture.
   */
  static DrawCommand glow(Picture target, Object key, Supplier<GlowImage> image, Runnable drawHere) {
    return new DrawCommand(Kind.GLOW, target, 0, NONE, null, NONE, true, null, new Glow(key, image, drawHere), null);
  }

  static DrawCommand land(Picture target, Land land) {
    return new DrawCommand(Kind.LAND, target, 0, NONE, null, NONE, true, null, null, land);
  }

  /**
   * Drawn on the picture itself, as without the switch.
   */
  void drawHere() {
    if (isBandable()) {
      prepare();
      drawRows(0, target.getInnerHeight());
      return;
    }
    switch (kind) {
      case FILL_ALL -> target.fillAllPixels(colour);
      case FILL -> target.fillPixels(colour, x, y, width, height);
      case IMAGE -> target.draw(source, x, y, sourceX, sourceY, sourceWidth, sourceHeight, blend);
      case SCALED -> target.drawScaled(source, x, y, width, height);
      case LINE -> target.drawLinePixels(colour, x, width, y, height);
      case POLYGON -> target.drawPolygonPixels(colour, corners, height);
      case GLOW -> glow.drawHere().run();
      case LAND -> land.drawHere().run();
    }
  }

  /**
   * Can the note be drawn in bands of rows, each by itself (it changes each point of the target on its own and does not
   * read the target)? Not: the outline of a polygon, the glow, a picture drawn from the same surface.
   */
  boolean isBandable() {
    return switch (kind) {
      case FILL_ALL, FILL, LINE -> true;
      case IMAGE, SCALED -> !target.isSharingPixels(source);
      case POLYGON, GLOW, LAND -> false;
    };
  }

  /**
   * Before the bands: the source's points for the target made once (they are only read in the bands).
   */
  void prepare() {
    if (kind == Kind.IMAGE) {
      preparedPixels = target.getSourcePixels(source);
      preparedArea = new int[] {x, y, sourceX, sourceY, sourceWidth, sourceHeight};
    } else if (kind == Kind.SCALED) {
      preparedScaled = target.getScaledInner(source, width, height);
    } else if (kind == Kind.LINE) {
      preparedArea = new int[] {x, width, y};
    }
  }

  /**
   * The note drawn only in the target's inner rows fromRow to toRow (excluded); after prepare.
   */
  void drawRows(int fromRow, int toRow) {
    switch (kind) {
      case FILL_ALL -> target.fillAllRows(colour, fromRow, toRow);
      case FILL -> target.fillRows(colour, x, y, width, height, fromRow, toRow);
      case IMAGE -> target.drawRows(preparedPixels, source, preparedArea, blend, fromRow, toRow);
      case SCALED -> target.drawInnerRows(preparedScaled, x, y, fromRow, toRow);
      case LINE -> target.drawLineRows(colour, preparedArea, height, fromRow, toRow);
      case POLYGON, GLOW, LAND -> throw new IllegalStateException("not drawn in bands: " + kind);
    }
  }

  public Kind getKind() {
    return kind;
  }

  /**
   * The picture drawn on: the surface or a view of it (its scale gives the size of its points).
   */
  public Picture getTarget() {
    return target;
  }

  public int getColour() {
    return colour;
  }

  public int getX() {
    return x;
  }

  public int getY() {
    return y;
  }

  /**
   * Width (FILL, SCALED) or the right end x2 (LINE).
   */
  public int getWidth() {
    return width;
  }

  /**
   * Height (FILL, SCALED) or the line width (LINE, POLYGON).
   */
  public int getHeight() {
    return height;
  }

  public Picture getSource() {
    return source;
  }

  /**
   * (the picture drawn replaced by a copy of it as it was when noted, before it changes)
   */
  void setSource(Picture source) {
    this.source = source;
  }

  /**
   * The note is drawn or dropped: the picture it draws need not be kept as it is any more.
   */
  void release() {
    if (source != null) {
      source.removeWaitingNote(this);
    }
  }

  public int getSourceX() {
    return sourceX;
  }

  public int getSourceY() {
    return sourceY;
  }

  public int getSourceWidth() {
    return sourceWidth;
  }

  public int getSourceHeight() {
    return sourceHeight;
  }

  /**
   * Blended (false: the part replaces what is there).
   */
  public boolean isBlend() {
    return blend;
  }

  public int[][] getCorners() {
    return corners;
  }

  /**
   * The glow at a quarter of the size, made when asked for (null: nothing glows).
   */
  public GlowImage getGlowImage() {
    return glow.image().get();
  }

  public Land getLand() {
    return land;
  }

  /**
   * Does the note draw the same as an earlier picture's note: the same kind on the same surface with the same values,
   * the same source unchanged since (the glow: the same parts and strengths)? The land in 3D never does: its water
   * moves.
   */
  boolean isSameAs(DrawCommand earlier) {
    return kind != Kind.LAND
        && kind == earlier.kind
        && target.isSharingPixels(earlier.target)
        && target.getScale() == earlier.target.getScale()
        && colour == earlier.colour
        && x == earlier.x
        && y == earlier.y
        && width == earlier.width
        && height == earlier.height
        && isSameSource(earlier)
        && sourceX == earlier.sourceX
        && sourceY == earlier.sourceY
        && sourceWidth == earlier.sourceWidth
        && sourceHeight == earlier.sourceHeight
        && blend == earlier.blend
        && Arrays.deepEquals(corners, earlier.corners)
        && (glow == null
            ? earlier.glow == null
            : earlier.glow != null && Objects.equals(glow.key(), earlier.glow.key()));
  }

  /**
   * Both notes draw the same points: the same source unchanged since, or (a picture made anew for each picture, small)
   * two sources with the same points, each unchanged since it was noted.
   */
  private boolean isSameSource(DrawCommand earlier) {
    if (source == null || earlier.source == null) {
      return source == earlier.source;
    }
    if (source.getVersion() != sourceVersion || earlier.source.getVersion() != earlier.sourceVersion) {
      return false;
    }
    return source == earlier.source || source.isSamePicture(earlier.source, MOST_POINTS_COMPARED);
  }

  /**
   * Two different small sources are compared point by point (larger ones count as different).
   */
  private static final int MOST_POINTS_COMPARED = 16384;

  /**
   * Does the note set every point of its surface (filled, or a picture copied over all of it), so that what was there
   * before does not matter?
   */
  boolean isCoveringAll() {
    if (kind == Kind.FILL_ALL) {
      return true;
    }
    if (kind != Kind.IMAGE || blend) {
      return false;
    }
    final int partWidth = Math.min(sourceWidth, source.getWidth() - sourceX);
    final int partHeight = Math.min(sourceHeight, source.getHeight() - sourceY);
    return x <= 0 && y <= 0 && x + partWidth >= target.getWidth() && y + partHeight >= target.getHeight();
  }
}
