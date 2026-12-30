package pop2.fx;

import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import pop2.ui.App;
import pop2.ui.ScreenMode;
import pop2.ui.ScreenPoint;

/**
 * The mouse in the window: passes it on to the program as points of the picture it is on, and scrolls the map at the
 * window's edges.
 */
final class WindowMouse {

  /**
   * Points of the window's edge that scroll.
   */
  private static final int EDGE = 2;

  /**
   * The mouse buttons as the program counts them.
   */
  private static final int LEFT_BUTTON = 1;

  private static final int RIGHT_BUTTON = 3;

  private final App app;
  private final PictureLayer base;
  private final PictureLayer overlay;
  private final TitleScreen title;
  private final TabletLayer tablets;

  /**
   * Where the mouse is in the window, and whether it is there.
   */
  private double x;

  private double y;
  private boolean inside;

  /**
   * Pressed since it moved last: no tooltip then.
   */
  private boolean clicked;

  WindowMouse(App app, PictureLayer base, PictureLayer overlay, TitleScreen title, TabletLayer tablets) {
    this.app = app;
    this.base = base;
    this.overlay = overlay;
    this.title = title;
    this.tablets = tablets;
  }

  /**
   * Takes the mouse of the window from now on; view: everything the window shows.
   */
  void listen(Stage stage, Scene scene, Node view) {
    scene.setOnMouseMoved(this::rememberPlace);
    scene.setOnMouseDragged(this::rememberPlace);
    view.setOnMouseMoved(event -> move(event));
    view.setOnMouseDragged(
        event -> {
          final ScreenPoint point = findPicturePoint(event.getSceneX(), event.getSceneY());
          app.dragged(point.x(), point.y());
        });
    view.setOnMousePressed(event -> press(event, stage));
    view.setOnMouseReleased(event -> app.released(getButton(event)));
    view.setOnMouseExited(event -> inside = false);
    view.setOnMouseEntered(
        event -> {
          // the mouse's real position from the start: a window that opens under a resting
          // mouse gets no move, and the edge scrolling would otherwise see (0, 0), the top left corner
          inside = true;
          rememberPlace(event);
          move(event);
        });
  }

  private void rememberPlace(MouseEvent event) {
    x = event.getSceneX();
    y = event.getSceneY();
  }

  private void move(MouseEvent event) {
    final ScreenPoint point = findPicturePoint(event.getSceneX(), event.getSceneY());
    app.mouseMoved(point.x(), point.y());
  }

  private void press(MouseEvent event, Stage stage) {
    clicked = true;
    if (event.getButton() != MouseButton.PRIMARY && event.getButton() != MouseButton.SECONDARY) {
      return;
    }
    final ScreenPoint point = findPicturePoint(event.getSceneX(), event.getSceneY());
    if (!app.pressed(point.x(), point.y(), getButton(event))) {
      stage.close(); // QUIT TO DESKTOP
    }
  }

  private static int getButton(MouseEvent event) {
    return event.getButton() == MouseButton.SECONDARY ? RIGHT_BUTTON : LEFT_BUTTON;
  }

  /**
   * The mouse on the 640 x 400 screen (the original's mouse handler limits it to 319 x 199 lo-res).
   */
  private ScreenPoint findPicturePoint(double sceneX, double sceneY) {
    if (tablets.isShown()) {
      return tablets.toPicturePoint(sceneX, sceneY);
    }
    if (title.isMenuShown()) {
      return title.toPicturePoint(sceneX, sceneY);
    }
    return getLayer().toPicturePoint(sceneX, sceneY, app.getMouseSurfaceSize());
  }

  /**
   * The picture the mouse works on.
   */
  private PictureLayer getLayer() {
    return app.getMode() == ScreenMode.GAME ? base : overlay;
  }

  /**
   * How large a point of the picture under the mouse appears in the window.
   */
  double getPictureScale() {
    return getLayer().getShownWidth() / app.getMouseSurfaceSize().width();
  }

  /**
   * The mouse at the window's edges scrolls the map; the window has this size.
   */
  void scrollAtEdge(double width, double height) {
    if (inside && app.getMode() == ScreenMode.GAME && !app.isDeveloperView()) {
      app.getControls().scrollAtEdge(y < EDGE, y >= height - EDGE, x < EDGE, x >= width - EDGE);
    }
  }

  double getX() {
    return x;
  }

  double getY() {
    return y;
  }

  /**
   * Where it is on the picture shown now.
   */
  ScreenPoint getPicturePoint() {
    return findPicturePoint(x, y);
  }

  boolean isClicked() {
    return clicked;
  }

  void forgetClick() {
    clicked = false;
  }
}
