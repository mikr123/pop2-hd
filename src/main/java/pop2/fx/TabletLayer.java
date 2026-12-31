package pop2.fx;

import java.util.List;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.layout.Pane;
import pop2.gfx.Picture;
import pop2.ui.MenuSheet;
import pop2.ui.OriginalScreen;
import pop2.ui.ScreenArea;
import pop2.ui.ScreenPoint;

/**
 * Requesters as stone tablets in the window, in the place of those that the program would draw itself. Drawn anew only
 * when something on them changes.
 */
final class TabletLayer {

  /**
   * Everything the picture on the canvas depends on.
   *
   * @param scale points of the window per point of the sheet
   * @param left where the sheet's point (0, 0) lies in the window
   */
  private record View(
      List<MenuSheet.Item> items,
      MenuSheet.Item chosen,
      double width,
      double height,
      double scale,
      double left,
      double top) {
  }

  private final TabletPainter painter;
  private final Canvas canvas = new Canvas();
  private final Pane pane = new Pane(canvas);
  private View shown;

  TabletLayer(TabletPainter painter) {
    this.painter = painter;
    pane.setMouseTransparent(true);
    pane.setVisible(false);
  }

  Node getNode() {
    return pane;
  }

  boolean isShown() {
    return pane.isVisible();
  }

  /**
   * In the middle of a window of this size, with what lies behind darkened. The scale is the same for all sheets.
   */
  void showInWindow(MenuSheet sheet, double width, double height, double mouseX, double mouseY) {
    final double scale =
        Math.min(
            width / (OriginalScreen.WIDTH + 2 * TabletPainter.OVERHANG_X),
            height / (OriginalScreen.HEIGHT + 2 * TabletPainter.OVERHANG_Y));
    double minX = OriginalScreen.WIDTH;
    double minY = OriginalScreen.HEIGHT;
    double maxX = 0;
    double maxY = 0;
    for (final MenuSheet.Item item : sheet.getItems()) {
      if (item instanceof MenuSheet.Tablet tablet) {
        final ScreenArea area = tablet.area();
        minX = Math.min(minX, area.x());
        minY = Math.min(minY, area.y());
        maxX = Math.max(maxX, area.x() + area.width());
        maxY = Math.max(maxY, area.y() + area.height());
      }
    }
    final double left = (width - scale * (minX + maxX)) / 2;
    final double top = (height - scale * (minY + maxY)) / 2;
    show(sheet, true, width, height, scale, left, top, mouseX, mouseY);
  }

  /**
   * On a picture that the window shows; its points are those of the sheet.
   */
  void showOn(MenuSheet sheet, PictureLayer layer, Picture picture, double mouseX, double mouseY) {
    if (sheet.getItems().isEmpty()) {
      hide();
      return;
    }
    final Bounds area = layer.getShownArea();
    final double scale = area.getWidth() / picture.getWidth();
    show(sheet, false, area.getMaxX(), area.getMaxY(), scale, area.getMinX(), area.getMinY(), mouseX, mouseY);
  }

  private void hide() {
    pane.setVisible(false);
    shown = null;
  }

  private void show(
      MenuSheet sheet,
      boolean veiled,
      double width,
      double height,
      double scale,
      double left,
      double top,
      double mouseX,
      double mouseY) {
    if (sheet.getItems().isEmpty()) {
      hide();
      return;
    }
    final MenuSheet.Item chosen = findChosen(sheet.getItems(), (mouseX - left) / scale, (mouseY - top) / scale);
    final View view = new View(List.copyOf(sheet.getItems()), chosen, width, height, scale, left, top);
    pane.setVisible(true);
    if (view.equals(shown)) {
      return;
    }
    shown = view;
    canvas.setWidth(width);
    canvas.setHeight(height);
    painter.paint(canvas, view.items(), chosen, veiled, scale, left, top);
  }

  /**
   * What a click at this point of the sheet works on; only the uppermost requester takes clicks.
   */
  private static MenuSheet.Item findChosen(List<MenuSheet.Item> items, double x, double y) {
    MenuSheet.Item chosen = null;
    for (final MenuSheet.Item item : items) {
      switch (item) {
        case MenuSheet.Tablet tablet -> chosen = null;
        case MenuSheet.Button button when isInside(button.area(), x, y) -> chosen = item;
        case MenuSheet.Marker marker when isInside(marker.area(), x, y) -> chosen = item;
        default -> {}
      }
    }
    return chosen;
  }

  private static boolean isInside(ScreenArea area, double x, double y) {
    return area.x() <= x && x < area.x() + area.width() && area.y() <= y && y < area.y() + area.height();
  }

  /**
   * The point of the sheet under a point of the window.
   */
  ScreenPoint toPicturePoint(double sceneX, double sceneY) {
    return new ScreenPoint(
        (int) Math.floor((sceneX - shown.left()) / shown.scale()),
        (int) Math.floor((sceneY - shown.top()) / shown.scale()));
  }
}
