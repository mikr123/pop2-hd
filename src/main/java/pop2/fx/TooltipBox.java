package pop2.fx;

import java.util.List;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import pop2.ui.App;
import pop2.ui.TooltipLine;
import pop2.ui.Tooltips;

/**
 * The tooltip of the button under the resting mouse (0.6 s), in a system font: a dark half-transparent box with a
 * golden edge; the first line is the title.
 */
final class TooltipBox {

  private static final String STYLE =
      "-fx-background-color: rgba(20, 20, 30, 0.882); -fx-border-color: rgb(200, 180, 120); -fx-border-width: 1;"
          + " -fx-padding: 4 7 4 7;";

  private static final Color TITLE_COLOUR = Color.rgb(255, 240, 200);
  private static final Color TEXT_COLOUR = Color.rgb(225, 225, 225);

  private final App app;
  private final WindowMouse mouse;
  private final VBox box = new VBox();
  private final Pane layer = new Pane(box);

  /**
   * Where the mouse rests, and since when (seconds).
   */
  private double restX = -1;

  private double restY = -1;
  private double restSince;

  TooltipBox(App app, WindowMouse mouse) {
    this.app = app;
    this.mouse = mouse;
    layer.setMouseTransparent(true);
    box.setVisible(false);
    box.setStyle(STYLE);
  }

  /**
   * The layer over the whole window in which the box moves.
   */
  Node getNode() {
    return layer;
  }

  /**
   * Shows or hides the box in a window of this size; now: the time in seconds.
   */
  void update(double width, double height, double now) {
    if (mouse.getX() != restX || mouse.getY() != restY) {
      restX = mouse.getX();
      restY = mouse.getY();
      restSince = now;
      mouse.forgetClick();
    }
    final boolean due = app.getSettings().isTooltipsOn() && !mouse.isClicked() && now - restSince >= Tooltips.DELAY;
    final List<TooltipLine> lines = due ? findLines() : List.of();
    if (lines.isEmpty()) {
      box.setVisible(false);
      return;
    }
    fill(lines, Math.max(13, Math.round(14 * Math.max(1.0, height / 640))));
    place(width, height);
    box.setVisible(true);
  }

  private List<TooltipLine> findLines() {
    try {
      final List<TooltipLine> lines = app.getTooltipLines(mouse.getPicturePoint().x(), mouse.getPicturePoint().y());
      return lines != null ? lines : List.of();
    } catch (RuntimeException failure) { // (a tooltip must never stop the game)
      return List.of();
    }
  }

  private void fill(List<TooltipLine> lines, double fontSize) {
    final Font font = Font.font("Segoe UI", fontSize);
    box.getChildren().clear();
    for (final TooltipLine line : lines) {
      final Text text = new Text(line.text());
      text.setFont(font);
      text.setFill(getColour(line, box.getChildren().isEmpty()));
      box.getChildren().add(text);
    }
    box.applyCss();
    box.autosize();
  }

  private static Color getColour(TooltipLine line, boolean title) {
    if (line.colour() != null) {
      return Color.web("#" + line.colour());
    }
    return title ? TITLE_COLOUR : TEXT_COLOUR;
  }

  /**
   * Right below the mouse; left of it or above it where the window ends.
   */
  private void place(double width, double height) {
    double x = restX + 14;
    double y = restY + 20;
    if (x + box.getWidth() > width - 2) {
      x = Math.max(2, restX - box.getWidth() - 6);
    }
    if (y + box.getHeight() > height - 2) {
      y = Math.max(2, restY - box.getHeight() - 6);
    }
    box.relocate(x, y);
  }
}
