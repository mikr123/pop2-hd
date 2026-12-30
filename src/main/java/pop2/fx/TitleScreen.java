package pop2.fx;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.geometry.VPos;
import javafx.scene.Cursor;
import javafx.scene.ImageCursor;
import javafx.scene.Node;
import javafx.scene.effect.BoxBlur;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import pop2.install.ProgramFolder;
import pop2.ui.App;
import pop2.ui.MenuEntry;
import pop2.ui.ScreenPoint;

/**
 * The main menu in the painted look: a painting that fills the window, with the entries written on the stone tablet in
 * it. The painting (title.jpg) and its pointer (title_pointer.png) lie in the folder of the figures; without them, or
 * when the painted look is not wanted, the original's title picture is shown.
 */
final class TitleScreen {

  /**
   * All places are given for a painting of this size.
   */
  private static final double WIDTH = 1344;

  private static final double HEIGHT = 756;

  /**
   * What a window of any proportions has to show: the name of the game and the tablet.
   */
  private static final Rectangle2D NEEDED = new Rectangle2D(70, 26, 790, 712);

  /**
   * The free part of the tablet; the entries share its height.
   */
  private static final Rectangle2D TABLET = new Rectangle2D(312, 450, 306, 228);

  private static final double BULLET_X = 344;
  private static final double BULLET_RADIUS = 3.6;

  /**
   * The middle of capital letters is this much above that of their line.
   */
  private static final double CAPITALS_ABOVE = 2;

  private static final double TEXT_LEFT = 357;
  private static final double TEXT_RIGHT = 604;
  private static final double LARGEST_FONT = 26;

  /**
   * The height of the pointer, and where in it the tip lies (as parts of its size).
   */
  private static final double POINTER_HEIGHT = 46;

  private static final double TIP_X = 0.055;
  private static final double TIP_Y = 0.04;

  private static final BoxBlur OUT_OF_FOCUS = new BoxBlur(14, 14, 3);

  private record Row(MenuEntry entry, Circle bullet, Text label) {
  }

  private final App app;
  private final Path painting = ProgramFolder.findFigures().resolve("title.jpg");
  private final Path pointer = ProgramFolder.findFigures().resolve("title_pointer.png");
  private final boolean available = Files.isRegularFile(painting);
  private final ImageView view = new ImageView();
  private final Pane pane = new Pane(view);
  private final List<Row> rows = new ArrayList<>();
  private Cursor cursor = Cursor.DEFAULT;
  private long pointerSize;

  private PaintingPlace place;

  TitleScreen(App app) {
    this.app = app;
    pane.setMouseTransparent(true);
    pane.setVisible(false);
    pane.setStyle("-fx-background-color: black;");
    for (final MenuEntry entry : MenuEntry.values()) {
      final Row row = new Row(entry, new Circle(), new Text());
      row.label().setTextOrigin(VPos.CENTER);
      rows.add(row);
      pane.getChildren().addAll(row.bullet(), row.label());
    }
  }

  Node getNode() {
    return pane;
  }

  boolean isShown() {
    return pane.isVisible();
  }

  /**
   * The entries are shown too, not only the painting behind another page.
   */
  boolean isMenuShown() {
    return pane.isVisible() && rows.getFirst().label().isVisible();
  }

  Cursor getCursor() {
    return cursor;
  }

  /**
   * Shows it in a window of this size when the program is in the main menu, and marks the entry under the mouse. Behind
   * the pages of the menu lies the painting alone, out of focus.
   */
  void update(double width, double height, double mouseX, double mouseY) {
    final boolean menu = app.isMenuPainted();
    final boolean shown = available && (menu || app.isMenuPagePainted());
    fitPointer(height);
    if (shown) {
      if (menu != isMenuShown()) {
        rows.forEach(row -> row.bullet().setVisible(menu));
        rows.forEach(row -> row.label().setVisible(menu));
        view.setEffect(menu ? null : OUT_OF_FOCUS);
      }
      if (view.getImage() == null) {
        view.setImage(new Image(painting.toUri().toString()));
      }
      fitInto(width, height);
      final MenuEntry chosen = findEntry(mouseX, mouseY);
      rows.forEach(row -> mark(row, row.entry() == chosen));
    }
    pane.setVisible(shown);
  }

  private void fitPointer(double height) {
    final long size = Math.round(POINTER_HEIGHT * height / HEIGHT);
    if (size != pointerSize) {
      pointerSize = size;
      cursor = createCursor(size);
    }
  }

  private void fitInto(double width, double height) {
    final PaintingPlace fitted = PaintingPlace.find(width, height, WIDTH, HEIGHT, NEEDED);
    if (fitted.equals(place) && rows.getFirst().label().getText().equals(rows.getFirst().entry().getLabel())) {
      return;
    }
    place = fitted;
    view.setFitWidth(WIDTH * place.scale());
    view.setFitHeight(HEIGHT * place.scale());
    view.relocate(place.left(), place.top());
    arrangeRows();
  }

  private void arrangeRows() {
    rows.forEach(row -> row.label().setText(row.entry().getLabel()));
    final Font font = findFont();
    for (final Row row : rows) {
      final double middle = place.top() + place.scale() * getMiddle(row.entry());
      row.bullet().setRadius(place.scale() * BULLET_RADIUS);
      row.bullet().setCenterX(place.left() + place.scale() * BULLET_X);
      row.bullet().setCenterY(middle - place.scale() * CAPITALS_ABOVE);
      row.label().setFont(font);
      row.label().setX(place.left() + place.scale() * TEXT_LEFT);
      row.label().setY(middle);
    }
  }

  private static double getMiddle(MenuEntry entry) {
    return TABLET.getMinY() + TABLET.getHeight() * (entry.ordinal() + 0.5) / MenuEntry.values().length;
  }

  /**
   * In the same size for all entries, so that the longest one has room.
   */
  private Font findFont() {
    final Font largest = StoneLook.createFont(place.scale() * LARGEST_FONT);
    double widest = 0;
    for (final Row row : rows) {
      row.label().setFont(largest);
      widest = Math.max(widest, row.label().getLayoutBounds().getWidth());
    }
    final double share = Math.min(1, place.scale() * (TEXT_RIGHT - TEXT_LEFT) / widest);
    return StoneLook.createFont(place.scale() * LARGEST_FONT * share);
  }

  private void mark(Row row, boolean chosen) {
    final Color colour = chosen ? StoneLook.getChosen() : StoneLook.getPlain();
    if (colour.equals(row.label().getFill())) {
      return;
    }
    for (final var shape : List.of(row.bullet(), row.label())) {
      shape.setFill(colour);
      // (a dark rim all around: the stone is nearly as bright as the letters)
      final DropShadow rim = new DropShadow(2.6 * place.scale(), 0, 0.4 * place.scale(), StoneLook.getShadow());
      rim.setSpread(0.62);
      final Color light = chosen ? StoneLook.getGlow() : StoneLook.getShadow();
      final DropShadow around = new DropShadow((chosen ? 13 : 6) * place.scale(), 0, place.scale(), light);
      around.setInput(rim);
      shape.setEffect(around);
    }
  }

  private Cursor createCursor(long height) {
    if (!Files.isRegularFile(pointer)) {
      return Cursor.DEFAULT;
    }
    final Image image = new Image(pointer.toUri().toString(), 0, height, true, true);
    return new ImageCursor(image, TIP_X * image.getWidth(), TIP_Y * image.getHeight());
  }

  private MenuEntry findEntry(double x, double y) {
    final Point2D point = new Point2D((x - place.left()) / place.scale(), (y - place.top()) / place.scale());
    if (!TABLET.contains(point)) {
      return null;
    }
    final double row = (point.getY() - TABLET.getMinY()) / TABLET.getHeight() * MenuEntry.values().length;
    return MenuEntry.values()[Math.min(MenuEntry.values().length - 1, (int) row)];
  }

  /**
   * The place of the entry under a point of the window as the program knows it, on the 640 x 400 screen.
   */
  ScreenPoint toPicturePoint(double x, double y) {
    final MenuEntry entry = findEntry(x, y);
    return entry == null ? new ScreenPoint(0, 0) : entry.getPlace();
  }
}
