package pop2.gfx;

/**
 * Which piece of the map a close-up shows and where on the picture: made once per picture, it gives the place of every
 * cell.
 *
 * @param originX the column of the first cell shown
 * @param originY the row of the first cell shown
 * @param anchorX where the first cell shown lies on the picture (points to the right)
 * @param anchorY where the first cell shown lies on the picture (points down)
 */
public record CloseUp(int originX, int originY, int anchorX, int anchorY) {

  public CellPlace getPlace(int x, int y) {
    return new CellPlace(x, y, this);
  }

  /**
   * The same piece of the map this many points higher on the picture.
   */
  public CloseUp raise(int points) {
    return new CloseUp(originX, originY, anchorX, anchorY - points);
  }

  /**
   * Where the zero point of the logic units lies on the picture.
   */
  PixelOffset getLogicOrigin() {
    return new PixelOffset(anchorX + 32 - 384, anchorY + 18 - 144);
  }
}
