package pop2.fx;

import java.util.ArrayList;
import java.util.List;
import pop2.gfx.DrawCommand;
import pop2.gfx.DrawList;
import pop2.gfx.Picture;

/**
 * What one layer of the window (the base picture or the overlay) showed last, to leave out a picture that would look
 * exactly the same: its notes are the same as the last ones (the same sources, unchanged), so the graphics card's
 * canvas is not drawn anew, or (drawn here in bands) the surface already holds that picture and is neither drawn nor
 * loaded anew. Saves energy whenever nothing moves (menus, pause, a quiet game without SMOOTH ANIMATIONS).
 */
final class ShownPicture {

  /**
   * The picture shown last (null: none, or one drawn at once without notes).
   */
  private Picture picture;

  private List<DrawCommand> commands;

  /**
   * Shown by the graphics card (else drawn here).
   */
  private boolean byGpu;

  /**
   * Drawn here: the surface's version after it was drawn (anything drawn on it since changes it).
   */
  private int version;

  /**
   * On the graphics card: the canvas's size and the points of the screen per point of the window.
   */
  private double canvasWidth;

  private double canvasHeight;
  private double outputScale;

  /**
   * Drawn here: this frame's picture was left as it was (neither drawn nor loaded anew).
   */
  private boolean kept;

  /**
   * Nothing is known (the next picture is drawn).
   */
  void forget() {
    picture = null;
    commands = null;
    kept = false;
  }

  boolean isKept() {
    return kept;
  }

  /**
   * Is the picture, noted for the bands, the one drawn last: the same notes, the first one setting every point (it does
   * not depend on what was there), and the surface unchanged since?
   */
  boolean isSameHere(Picture next) {
    final DrawList list = next.getDrawList();
    return picture != null
        && !byGpu
        && picture.isSharingPixels(next)
        && next.getFrameStartVersion() == version
        && list.isCoveringAll()
        && list.isSameDrawing(commands);
  }

  /**
   * Is the picture, noted for the graphics card, the one on the canvas: the same notes, the canvas as large?
   */
  boolean isSameOnCanvas(Picture next, double width, double height, double scale) {
    return picture != null
        && byGpu
        && picture.isSharingPixels(next)
        && width == canvasWidth
        && height == canvasHeight
        && scale == outputScale
        && next.getDrawList().isSameDrawing(commands);
  }

  /**
   * The notes of a picture before they are drawn here (drawing them ends the notes).
   */
  static List<DrawCommand> copyNotes(Picture noted) {
    return new ArrayList<>(noted.getDrawList().getCommands());
  }

  /**
   * The picture was drawn here, or left as it was (keptAsItWas): its notes, its version now.
   */
  void rememberHere(Picture shown, List<DrawCommand> notes, boolean keptAsItWas) {
    picture = shown;
    commands = notes;
    byGpu = false;
    version = shown.getVersion();
    kept = keptAsItWas;
  }

  /**
   * The picture was drawn on the canvas.
   */
  void rememberOnCanvas(Picture shown, double width, double height, double scale) {
    picture = shown;
    commands = copyNotes(shown);
    byGpu = true;
    kept = false;
    canvasWidth = width;
    canvasHeight = height;
    outputScale = scale;
  }
}
