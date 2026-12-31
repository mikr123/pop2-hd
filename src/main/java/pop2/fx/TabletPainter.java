package pop2.fx;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javafx.geometry.VPos;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.image.Image;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;
import pop2.gfx.Colour;
import pop2.install.ProgramFolder;
import pop2.ui.App;
import pop2.ui.MenuSheet;
import pop2.ui.ScreenArea;

/**
 * Paints requesters as stone tablets with golden letters. The stone is a picture (menu_tablet.png in the folder of the
 * figures) that is put together in the size of the requester from its corners, edges and middle.
 */
final class TabletPainter {

  /**
   * How far the stone reaches beyond a requester, in its points.
   */
  static final double OVERHANG_X = 16;

  static final double OVERHANG_Y = 23;

  /**
   * Where the picture of the stone is cut: behind the left corner, before the right one, and the same downwards.
   */
  private static final double CUT_LEFT = 150;

  private static final double CUT_RIGHT = 1355;
  private static final double CUT_TOP = 170;
  private static final double CUT_BOTTOM = 1178;

  /**
   * Points of a requester per pixel of the stone's edges.
   */
  private static final double STONE_SCALE = 0.212;

  /**
   * How wide the edges of the stone are; the requester's own frame lies under them.
   */
  private static final double INNER_EDGE = 14;

  private static final double PILLAR_EDGE = 132 * STONE_SCALE;
  private static final double TOP_EDGE = 168 * STONE_SCALE;
  private static final double BOTTOM_EDGE = 169 * STONE_SCALE;

  private static final double TEXT_SIZE = 16.5;
  private static final double HEADING_SIZE = 19;
  private static final double NOTE_SIZE = 12.5;

  /**
   * The middle of capital letters is this part of their size above that of their line.
   */
  private static final double CAPITALS_ABOVE = 0.07;

  private static final Color VEIL = Color.rgb(8, 6, 4, 0.5);
  private static final Color SHADE = Color.rgb(20, 12, 6, 0.3);
  private static final Color SUNKEN = Color.rgb(22, 15, 9, 0.62);
  private static final Color DARK_EDGE = Color.rgb(28, 18, 10);
  private static final Color LIGHT_EDGE = Color.rgb(196, 172, 128, 0.75);
  private static final Color GOLD = Color.rgb(222, 172, 78);
  private static final Color DULL_GOLD = Color.rgb(140, 112, 66);
  private static final Color RED = Color.rgb(196, 92, 62);
  private static final Color SHADED = Color.rgb(20, 14, 9, 0.68);

  private final App app;
  private final Path file = ProgramFolder.findFigures().resolve("menu_tablet.png");
  private Image stone;

  /**
   * The canvas painted on, and where the sheet lies on it.
   */
  private GraphicsContext graphics;

  private double scale;
  private double left;
  private double top;

  TabletPainter(App app) {
    this.app = app;
  }

  boolean isAvailable() {
    return Files.isRegularFile(file);
  }

  /**
   * Paints the items; chosen: the one under the mouse; veiled: what lies behind is darkened.
   */
  void paint(
      Canvas canvas,
      List<MenuSheet.Item> items,
      MenuSheet.Item chosen,
      boolean veiled,
      double newScale,
      double newLeft,
      double newTop) {
    if (stone == null) {
      stone = new Image(file.toUri().toString());
    }
    graphics = canvas.getGraphicsContext2D();
    scale = newScale;
    left = newLeft;
    top = newTop;
    graphics.clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
    graphics.setStroke(DARK_EDGE);
    graphics.setLineJoin(StrokeLineJoin.ROUND);
    graphics.setLineCap(StrokeLineCap.ROUND);
    for (final MenuSheet.Item item : items) {
      switch (item) {
        case MenuSheet.Tablet tablet -> {
          if (veiled) {
            graphics.setFill(VEIL);
            graphics.fillRect(0, 0, canvas.getWidth(), canvas.getHeight());
          }
          paintTablet(tablet);
        }
        case MenuSheet.Line line -> paintLine(line);
        case MenuSheet.Note note -> paintNote(note);
        case MenuSheet.Button button -> paintButton(button, item.equals(chosen));
        case MenuSheet.Marker marker -> paintMarker(marker, item.equals(chosen));
        case MenuSheet.Field field -> paintField(field);
        case MenuSheet.Slider slider -> paintSlider(slider);
        case MenuSheet.Recess recess -> paintRecess(recess.area());
        case MenuSheet.Image image -> paintImage(image);
      }
    }
  }

  private double toX(double x) {
    return left + scale * x;
  }

  private double toY(double y) {
    return top + scale * y;
  }

  // -- the stone -----------------------------------------------------------------------------------------------------

  private void paintTablet(MenuSheet.Tablet tablet) {
    final ScreenArea area = tablet.area();
    final double x0 = area.x() + INNER_EDGE - PILLAR_EDGE;
    final double x3 = area.x() + area.width() - INNER_EDGE + PILLAR_EDGE;
    final double y0 = area.y() + (tablet.hanging() ? 0 : INNER_EDGE) - TOP_EDGE;
    final double y3 = area.y() + area.height() - INNER_EDGE + BOTTOM_EDGE;
    final double x1 = x0 + STONE_SCALE * CUT_LEFT;
    final double x2 = x3 - STONE_SCALE * (stone.getWidth() - CUT_RIGHT);
    final double y1 = y0 + STONE_SCALE * CUT_TOP;
    final double y2 = y3 - STONE_SCALE * (stone.getHeight() - CUT_BOTTOM);
    paintStone(CUT_LEFT, CUT_TOP, CUT_RIGHT, CUT_BOTTOM, x1, y1, x2, y2);
    paintRow(0, CUT_TOP, x0, x1, x2, x3, y0, y1);
    paintRow(CUT_BOTTOM, stone.getHeight(), x0, x1, x2, x3, y2, y3);
    paintColumn(0, CUT_LEFT, x0, x1, y1, y2);
    paintColumn(CUT_RIGHT, stone.getWidth(), x2, x3, y1, y2);
    graphics.setFill(SHADE);
    final double inside = area.x() + INNER_EDGE;
    graphics.fillRect(toX(inside), toY(y1), scale * (area.x() + area.width() - INNER_EDGE - inside), scale * (y2 - y1));
  }

  /**
   * The top or bottom: the corners as they are, between them the edge as often as it fits.
   */
  private void paintRow(double from, double to, double x0, double x1, double x2, double x3, double y0, double y1) {
    paintStone(0, from, CUT_LEFT, to, x0, y0, x1, y1);
    paintStone(CUT_RIGHT, from, stone.getWidth(), to, x2, y0, x3, y1);
    final int times = countTimes(x2 - x1, CUT_RIGHT - CUT_LEFT);
    for (int index = 0; index < times; index++) {
      final double begin = x1 + (x2 - x1) * index / times;
      final double end = x1 + (x2 - x1) * (index + 1) / times;
      // (every other one mirrored, so that neighbours meet in the same stone)
      final boolean mirrored = index % 2 == 1;
      paintStone(CUT_LEFT, from, CUT_RIGHT, to, mirrored ? end : begin, y0, mirrored ? begin : end, y1);
    }
  }

  private void paintColumn(double from, double to, double x0, double x1, double y1, double y2) {
    final int times = countTimes(y2 - y1, CUT_BOTTOM - CUT_TOP);
    for (int index = 0; index < times; index++) {
      final double begin = y1 + (y2 - y1) * index / times;
      final double end = y1 + (y2 - y1) * (index + 1) / times;
      final boolean mirrored = index % 2 == 1;
      paintStone(from, CUT_TOP, to, CUT_BOTTOM, x0, mirrored ? end : begin, x1, mirrored ? begin : end);
    }
  }

  private static int countTimes(double length, double pixels) {
    return (int) Math.max(1, Math.round(length / (STONE_SCALE * pixels)));
  }

  /**
   * A part of the stone's picture on an area of the sheet; an area that runs backwards mirrors it.
   */
  private void paintStone(
      double fromX, double fromY, double toX, double toY, double x0, double y0, double x1, double y1) {
    // (whole points of the window, so that no gap shows between the parts)
    final double windowX0 = Math.rint(toX(x0));
    final double windowY0 = Math.rint(toY(y0));
    graphics.drawImage(
        stone,
        fromX,
        fromY,
        toX - fromX,
        toY - fromY,
        windowX0,
        windowY0,
        Math.rint(toX(x1)) - windowX0,
        Math.rint(toY(y1)) - windowY0);
  }

  // -- what stands on it ---------------------------------------------------------------------------------------------

  private void paintLine(MenuSheet.Line line) {
    final ScreenArea area = line.area();
    final double middle = area.y() + area.height() / 2.0;
    if (line.role() == MenuSheet.Role.HEADING) {
      write(line.text(), area.x() + area.width() / 2.0, middle - 1, HEADING_SIZE, TextAlignment.CENTER, false);
    } else {
      write(line.text(), area.x(), middle, TEXT_SIZE, TextAlignment.LEFT, false);
    }
  }

  private void write(String text, double x, double middle, double size, TextAlignment alignment, boolean chosen) {
    write(
        text,
        x,
        middle,
        StoneLook.createFont(scale * size),
        alignment,
        chosen ? StoneLook.getChosen() : StoneLook.getPlain());
  }

  private void write(String text, double x, double middle, Font font, TextAlignment alignment, Color colour) {
    graphics.setFont(font);
    graphics.setTextAlign(alignment);
    graphics.setTextBaseline(VPos.CENTER);
    final double windowY = toY(middle) + CAPITALS_ABOVE * font.getSize();
    graphics.setStroke(StoneLook.getShadow());
    graphics.setLineWidth(0.17 * font.getSize());
    graphics.strokeText(text, toX(x), windowY + 0.04 * font.getSize());
    graphics.setFill(colour);
    graphics.fillText(text, toX(x), windowY);
  }

  private void paintNote(MenuSheet.Note note) {
    final ScreenArea area = note.area();
    final double size = note.small() ? NOTE_SIZE : TEXT_SIZE;
    final Color colour = note.small() ? StoneLook.getChosen() : StoneLook.getPlain();
    final Font font = StoneLook.createFont(scale * size);
    final double lineHeight = size * 1.12;
    double middle = area.y() + lineHeight / 2;
    String line = "";
    for (final String word : note.text().split("\\s+")) {
      final String longer = (line + " " + word).strip();
      if (measure(longer, font) > scale * area.width()) {
        write(line, area.x(), middle, font, TextAlignment.LEFT, colour);
        middle += lineHeight;
        line = word;
      } else {
        line = longer;
      }
    }
    write(line, area.x(), middle, font, TextAlignment.LEFT, colour);
  }

  private static double measure(String text, Font font) {
    final Text measured = new Text(text);
    measured.setFont(font);
    return measured.getLayoutBounds().getWidth();
  }

  private void paintButton(MenuSheet.Button button, boolean chosen) {
    final ScreenArea area = button.area();
    final double x = area.x() + 2;
    final double y = area.y() + 6;
    final double width = area.width() - 4;
    final double height = area.height() - 12;
    if (chosen) {
      paintGlow(x, y, width, height, 6);
    }
    fillRaised(x, y, width, height, 5);
    graphics.setStroke(chosen ? StoneLook.getPlain() : GOLD);
    graphics.setLineWidth(scale);
    graphics.strokeRoundRect(toX(x + 3), toY(y + 3), scale * (width - 6), scale * (height - 6), scale * 5, scale * 5);
    write(button.text(), area.x() + area.width() / 2.0, y + height / 2, TEXT_SIZE, TextAlignment.CENTER, chosen);
  }

  private void paintGlow(double x, double y, double width, double height, double round) {
    for (int step = 5; step > 0; step--) {
      graphics.setStroke(StoneLook.getGlow().deriveColor(0, 1, 1, 0.16));
      graphics.setLineWidth(scale * 2.2 * step);
      graphics.strokeRoundRect(toX(x), toY(y), scale * width, scale * height, scale * round, scale * round);
    }
  }

  /**
   * A plate that stands out from the stone, lit from above.
   */
  private void fillRaised(double x, double y, double width, double height, double round) {
    graphics.setFill(DARK_EDGE);
    graphics.fillRoundRect(
        toX(x - 1), toY(y - 0.5), scale * (width + 2), scale * (height + 2.5), scale * round, scale * round);
    graphics.setFill(LIGHT_EDGE);
    graphics.fillRoundRect(toX(x), toY(y), scale * width, scale * height, scale * round, scale * round);
    graphics.setFill(
        new LinearGradient(
            0,
            0,
            0,
            1,
            true,
            CycleMethod.NO_CYCLE,
            new Stop(0, Color.rgb(134, 114, 86)),
            new Stop(1, Color.rgb(78, 62, 44))));
    graphics.fillRoundRect(toX(x), toY(y + 1), scale * width, scale * (height - 1), scale * round, scale * round);
  }

  /**
   * A part that lies deeper than the stone, dark above and lit at its lower edge.
   */
  private void fillSunken(double x, double y, double width, double height, double round) {
    graphics.setFill(LIGHT_EDGE);
    graphics.fillRoundRect(toX(x), toY(y + 1), scale * width, scale * height, scale * round, scale * round);
    graphics.setFill(DARK_EDGE);
    graphics.fillRoundRect(toX(x), toY(y), scale * width, scale * height, scale * round, scale * round);
    graphics.setFill(Color.rgb(66, 52, 37));
    graphics.fillRoundRect(
        toX(x + 1), toY(y + 1.6), scale * (width - 2), scale * (height - 2.4), scale * round, scale * round);
  }

  private void paintRecess(ScreenArea area) {
    graphics.setFill(SUNKEN);
    graphics.fillRoundRect(
        toX(area.x() + 5), toY(area.y() + 5), scale * (area.width() - 10), scale * (area.height() - 10), 0, 0);
    graphics.setStroke(DARK_EDGE);
    graphics.setLineWidth(3 * scale);
    graphics.strokeRect(
        toX(area.x() + 5), toY(area.y() + 5), scale * (area.width() - 10), scale * (area.height() - 10));
    graphics.setStroke(DULL_GOLD);
    graphics.setLineWidth(1.2 * scale);
    graphics.strokeRect(
        toX(area.x() + 5), toY(area.y() + 5), scale * (area.width() - 10), scale * (area.height() - 10));
  }

  private void paintField(MenuSheet.Field field) {
    final ScreenArea area = field.area();
    fillSunken(area.x() - 6, area.y() + 0.5, area.width() + 8, area.height() - 2, 3);
    final double middle = area.y() + area.height() / 2.0;
    final Font font = StoneLook.createFont(scale * TEXT_SIZE);
    final double room = scale * (area.width() - 4);
    final double width = measure(field.text(), font);
    final Font fitted = width > room ? StoneLook.createFont(scale * TEXT_SIZE * room / width) : font;
    write(field.text(), area.x(), middle, fitted, TextAlignment.LEFT, StoneLook.getPlain());
    if (field.typing()) {
      graphics.setFill(StoneLook.getChosen());
      final double cursor = toX(area.x()) + Math.min(width, room) + scale;
      graphics.fillRect(cursor, toY(area.y() + 3), 1.6 * scale, scale * (area.height() - 6));
    }
  }

  private void paintSlider(MenuSheet.Slider slider) {
    final ScreenArea area = slider.area();
    final double end = area.height();
    final double middle = area.y() + area.height() / 2.0;
    fillSunken(area.x() + end, middle - 3.5, area.width() - 2 * end, 7, 6);
    for (final boolean right : new boolean[] {false, true}) {
      final double x = right ? area.x() + area.width() - end : area.x();
      fillRaised(x + 2, area.y() + 2, end - 4, area.height() - 5, 4);
      final double tip = x + end / 2 + (right ? 3 : -3);
      final double back = x + end / 2 + (right ? -2 : 2);
      fillShape(GOLD, tip, middle - 0.5, back, middle - 4, back, middle + 3);
    }
    final double knob = area.x() + end * 1.5 + slider.share() * (area.width() - 3 * end);
    fillRaised(knob - 4.5, area.y() + 1, 9, area.height() - 3, 5);
    graphics.setFill(GOLD);
    graphics.fillRoundRect(
        toX(knob - 2.5), toY(area.y() + 3), scale * 5, scale * (area.height() - 7), scale * 3, scale * 3);
  }

  private void fillShape(Color colour, double... points) {
    final double[] x = new double[points.length / 2];
    final double[] y = new double[points.length / 2];
    for (int index = 0; index < x.length; index++) {
      x[index] = toX(points[2 * index]);
      y[index] = toY(points[2 * index + 1]);
    }
    graphics.setFill(colour);
    graphics.fillPolygon(x, y, x.length);
  }

  private void paintMarker(MenuSheet.Marker marker, boolean chosen) {
    final ScreenArea area = marker.area();
    final double x = area.x() + area.width() / 2.0;
    final double y = area.y() + area.height() / 2.0;
    if (chosen) {
      paintGlow(x - 5, y - 5, 10, 10, 8);
    }
    switch (marker.mark()) {
      case CHOICE -> paintKnob(x, y, chosen);
      case TICKED_CHOICE -> {
        paintKnob(x, y, chosen);
        paintTick(x, y);
      }
      case SWITCHED_OFF, SWITCHED_ON -> {
        fillSunken(x - 6, y - 6, 12, 12, 3);
        if (marker.mark() == MenuSheet.Mark.SWITCHED_ON) {
          paintTick(x, y);
        }
      }
      case RULE_HOLDS -> paintTick(x, y);
      case RULE_DOES_NOT_HOLD -> paintCross(x, y);
      case ARROW_UP, ARROW_DOWN -> {
        final double down = marker.mark() == MenuSheet.Mark.ARROW_DOWN ? 1 : -1;
        fillRaised(x - 6.5, y - 6.5, 13, 12.5, 4);
        fillShape(
            chosen ? StoneLook.getChosen() : GOLD,
            x,
            y - 0.5 + 3.5 * down,
            x - 4,
            y - 0.5 - 2.5 * down,
            x + 4,
            y - 0.5 - 2.5 * down);
      }
    }
  }

  /**
   * The golden knob before something that can be clicked.
   */
  private void paintKnob(double x, double y, boolean chosen) {
    fillCircle(DARK_EDGE, x, y + 0.4, 5.6);
    fillCircle(chosen ? StoneLook.getPlain() : DULL_GOLD, x, y, 4.6);
    fillCircle(Color.rgb(74, 58, 40), x, y, 3.3);
    fillCircle(chosen ? StoneLook.getChosen() : GOLD, x, y, 1.9);
  }

  private void fillCircle(Color colour, double x, double y, double radius) {
    graphics.setFill(colour);
    graphics.fillOval(toX(x - radius), toY(y - radius), 2 * radius * scale, 2 * radius * scale);
  }

  private void paintTick(double x, double y) {
    paintStrokes(StoneLook.getShadow(), 4.4, x, y, false);
    paintStrokes(Color.rgb(255, 214, 110), 2.4, x, y, false);
  }

  private void paintCross(double x, double y) {
    paintStrokes(StoneLook.getShadow(), 3.8, x, y, true);
    paintStrokes(RED, 1.9, x, y, true);
  }

  private void paintStrokes(Color colour, double width, double x, double y, boolean cross) {
    graphics.setStroke(colour);
    graphics.setLineWidth(scale * width);
    if (cross) {
      graphics.strokeLine(toX(x - 3.5), toY(y - 3.5), toX(x + 3.5), toY(y + 3.5));
      graphics.strokeLine(toX(x - 3.5), toY(y + 3.5), toX(x + 3.5), toY(y - 3.5));
    } else {
      graphics.strokePolyline(
          new double[] {toX(x - 4.5), toX(x - 1.2), toX(x + 5)},
          new double[] {toY(y + 0.2), toY(y + 4), toY(y - 5)},
          3);
    }
  }

  private void paintImage(MenuSheet.Image image) {
    final ScreenArea area = image.area();
    final int width = (int) Math.max(1, Math.round(scale * area.width()));
    final int height = (int) Math.max(1, Math.round(scale * area.height()));
    final WritableImage scaled = new WritableImage(width, height);
    int[] pixels = app.getScaledPixels(image.picture(), width, height);
    if (image.shaded()) {
      pixels = pixels.clone(); // (the hi-res pictures keep theirs)
      for (int index = 0; index < pixels.length; index++) {
        pixels[index] = shade(pixels[index]);
      }
    }
    scaled.getPixelWriter().setPixels(0, 0, width, height, PixelFormat.getIntArgbInstance(), pixels, 0, width);
    graphics.drawImage(scaled, Math.rint(toX(area.x())), Math.rint(toY(area.y())));
  }

  /**
   * Under the colour SHADED, but as transparent as before.
   */
  private static int shade(int pixel) {
    return Colour.withAlpha(
        Colour.of(
            shade(Colour.redOf(pixel), SHADED.getRed()),
            shade(Colour.greenOf(pixel), SHADED.getGreen()),
            shade(Colour.blueOf(pixel), SHADED.getBlue())),
        Colour.alphaOf(pixel));
  }

  private static int shade(int channel, double shadow) {
    final double share = SHADED.getOpacity();
    return (int) Math.round(channel * (1 - share) + 255 * shadow * share);
  }
}
