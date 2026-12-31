package pop2.fx;

import java.util.List;
import javafx.animation.AnimationTimer;
import javafx.beans.binding.DoubleBinding;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.input.KeyCombination;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import pop2.gfx.Picture;
import pop2.ui.App;

/**
 * The window of the game: the two pictures, the status line under them and the tooltips over them. Everything in it is
 * drawn anew once per frame.
 */
final class GameWindow {

  /**
   * The size of the window when it is not full screen.
   */
  private static final int WIDTH = 1024;

  private static final int HEIGHT = 768;
  private static final int STATUS_LINE_HEIGHT = 20;

  /**
   * The original's screens are this many times as wide as high.
   */
  private static final double SCREEN_PROPORTION = 1.6;

  private static final double NANOS_PER_SECOND = 1e9;

  private final Stage stage;
  private final App app;
  private final StartOptions options;
  private final PictureLayer base;
  private final PictureLayer overlay;
  private final TitleScreen title;
  private final JudgementScreen judgement;

  /**
   * The palette of the paint mode on the game screen, and the requesters over everything.
   */
  private final TabletLayer palette;

  private final TabletLayer tablets;
  private final Text status = new Text();
  private final StackPane root = new StackPane();
  private final Scene scene = new Scene(root, WIDTH, HEIGHT, Color.BLACK);
  private final WindowMouse mouse;
  private final TooltipBox tooltip;
  private final PointerCursor pointer;
  private final GameClock clock;
  private final DebugFrameTimes debugFrameTimes = new DebugFrameTimes();

  GameWindow(Stage stage, App app, StartOptions options) {
    this.stage = stage;
    this.app = app;
    this.options = options;
    final GpuRenderer renderer = new GpuRenderer();
    base = new PictureLayer(renderer);
    overlay = new PictureLayer(renderer);
    title = new TitleScreen(app);
    judgement = new JudgementScreen(app);
    app.setJudgementShown(judgement.isAvailable());
    final TabletPainter painter = new TabletPainter(app);
    palette = new TabletLayer(painter);
    tablets = new TabletLayer(painter);
    app.setSheetsShown(painter.isAvailable());
    mouse = new WindowMouse(app, base, overlay, title, tablets);
    tooltip = new TooltipBox(app, mouse);
    pointer = new PointerCursor(app);
    clock = new GameClock(app);
    arrange();
    mouse.listen(stage, scene, root);
    new WindowKeys(app, stage).listen(scene);
    app.getGame().setMouse(app.getControls()::getMouseSum); // (the computer deity mixes the mouse into one decision)
  }

  private void arrange() {
    status.setFill(Color.WHITE);
    status.setFont(Font.font("Monospaced", 14));
    status.setMouseTransparent(true);
    StackPane.setAlignment(status, Pos.BOTTOM_LEFT);
    final DoubleBinding pictureHeight = root.heightProperty().subtract(STATUS_LINE_HEIGHT);
    for (final PictureLayer layer : List.of(base, overlay)) {
      layer.fitInto(root.widthProperty(), pictureHeight);
      root.getChildren().addAll(layer.getNodes());
    }
    root.getChildren()
        .addAll(title.getNode(), judgement.getNode(), palette.getNode(), tablets.getNode(), status, tooltip.getNode());
    root.setStyle("-fx-background-color: black;");
  }

  /**
   * Opens the window, in full screen at the desktop's resolution or with --window as one that the mouse can resize (Alt
   * + Enter switches), and starts the game in it.
   */
  void show() {
    stage.setTitle(pop2.text.Text.get("window.title"));
    stage.setScene(scene);
    stage.setResizable(true);
    stage.setFullScreenExitKeyCombination(KeyCombination.NO_MATCH); // (Esc belongs to the game)
    stage.setFullScreenExitHint("");
    stage.setFullScreen(!options.isGiven("--window"));
    stage.show();
    new AnimationTimer() {
      @Override
      public void handle(long nowNanos) {
        if (clock.takeDueFrame(nowNanos)) {
          runFrame(nowNanos);
        }
      }
    }.start();
  }

  private void runFrame(long nowNanos) {
    final int programFrames = clock.startFrame(nowNanos);
    for (int frame = 0; frame < programFrames; frame++) {
      clock.runProgramFrame();
      if (options.isExtended()) {
        mouse.scrollAtEdge(scene.getWidth(), scene.getHeight());
      }
    }
    clock.runTicks();
    app.getScreen().followWorldType();
    fitDisplay();
    draw(nowNanos);
    title.update(root.getWidth(), root.getHeight(), mouse.getX(), mouse.getY());
    judgement.update(root.getWidth(), root.getHeight(), nowNanos / NANOS_PER_SECOND);
    palette.showOn(app.getPaletteSheet(), base, app.getBase(), mouse.getX(), mouse.getY());
    tablets.showInWindow(app.getMenuSheet(), root.getWidth(), root.getHeight(), mouse.getX(), mouse.getY());
    updatePointer();
    // (on the painting only what the player has to know)
    status.setText((isPainted() ? "" : debugFrameTimes.getLine()) + StatusLine.create(app));
    tooltip.update(root.getWidth(), root.getHeight(), nowNanos / NANOS_PER_SECOND);
  }

  /**
   * Whether a menu is shown in the painted look.
   */
  private boolean isPainted() {
    return title.isShown() || judgement.isShown() || tablets.isShown();
  }

  private void updatePointer() {
    if (isPainted()) {
      pointer.replace(root, title.getCursor());
    } else if (app.getSettings().isSystemPointer()) {
      pointer.update(root, mouse.getPictureScale());
    } else {
      pointer.replace(root, null); // (the game draws its own)
    }
  }

  /**
   * Tells the program how large its pictures appear: VIEW LARGE / MAXIMUM take half of / all of the window, hi-res
   * pictures are drawn as fine as the screen.
   */
  private void fitDisplay() {
    final int width = (int) root.getWidth();
    final int height = (int) Math.max(1, root.getHeight() - STATUS_LINE_HEIGHT);
    app.getDisplay().setSize(width, height);
    app.getDisplay().setOriginalScreenWidth((int) Math.min(width, height * SCREEN_PROPORTION));
    app.getDisplay().setScale(stage.getOutputScaleX());
  }

  private void draw(long nowNanos) {
    final long drawStart = System.nanoTime();
    app.draw();
    base.drawNoted(app.getBase());
    overlay.drawNoted(app.getOverlay());
    final long showStart = System.nanoTime();
    final boolean baseAnew = show(base, app.getBase());
    final boolean overlayAnew = show(overlay, app.getOverlay());
    final long end = System.nanoTime();
    debugFrameTimes.addFrame(
        nowNanos, showStart - drawStart, end - showStart, app.isGpuDrawing(), baseAnew || overlayAnew);
  }

  private boolean show(PictureLayer layer, Picture picture) {
    if (picture != null) {
      debugFrameTimes.countShownPicture(picture.isNotedForGpu());
    }
    return layer.show(picture, stage.getOutputScaleX());
  }
}
