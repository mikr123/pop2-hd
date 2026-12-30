package pop2.fx;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.effect.BlendMode;
import javafx.scene.effect.BoxBlur;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.effect.DropShadow;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelFormat;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.RadialGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.transform.Scale;
import pop2.gfx.Colour;
import pop2.install.ProgramFolder;
import pop2.ui.App;
import pop2.ui.Judgement;
import pop2.ui.MenuSheet;
import pop2.ui.ScreenArea;

/**
 * The progress picture after a won conquest level in the painted look: the gods in the clouds behind a stone table with
 * the level's land. The god in front throws the lightnings to the medallion with the player's face; the next opponent
 * is seen in the other one. The painting (judgement.jpg) and the statues (awards) lie in the folder of the figures;
 * without the painting, or when the painted look is not wanted, the original's picture is shown.
 */
final class JudgementScreen {

  /**
   * All places are given for a painting of this size; a window of any proportions has to show what is needed of it.
   */
  private static final double WIDTH = 1344;

  private static final double HEIGHT = 1008;
  private static final Rectangle2D NEEDED = new Rectangle2D(0, 164, WIDTH, 722);

  private static final Point2D HAND = new Point2D(344, 418);
  private static final Point2D DEITY = new Point2D(172, 388);
  private static final Point2D JUDGE = new Point2D(1180, 388);
  private static final double FACE_SCALE = 3.75;

  /**
   * Points of a picture on a canvas per point of the painting.
   */
  private static final int FINER = 2;

  private static final int EDGE_BLUR = 4;
  private static final double SIDE = 90;

  /**
   * The middle of the land on the table, and its width.
   */
  private static final Point2D LAND = new Point2D(672, 661);

  private static final double LAND_WIDTH = 860;

  /**
   * The place of a statue, and that of the original's picture of it, which has a frame.
   */
  private static final Rectangle2D STATUE = new Rectangle2D(4, 550, 168, 336);

  private static final Rectangle2D AWARD = new Rectangle2D(42, 612, 62, 250);

  /**
   * The lightnings stand around the upper half of the medallion, from the side of the hand on.
   */
  private static final double FIRST_ANGLE = 58;

  private static final double ANGLE_STEP = -29;
  private static final Point2D AROUND = new Point2D(148, 170);
  private static final double[] LIGHTNING = {5, -30, -13, 4, -1, 4, -7, 30, 14, -7, 2, -7, 12, -30};

  /**
   * A flash lasts this long and changes its way this often (seconds).
   */
  private static final double FLASH_TIME = 0.55;

  private static final double FLASH_CHANGE = 0.06;
  private static final int FLASH_BENDS = 9;

  private static final Color LIGHT = Color.rgb(255, 244, 205);
  private static final Color GLOW = Color.rgb(255, 190, 70);

  private final App app;
  private final Path file = ProgramFolder.findFigures().resolve("judgement.jpg");
  private final boolean available = Files.isRegularFile(file);
  private final ImageView painting = new ImageView();
  private final ImageView land = new ImageView();
  private final Canvas deityFace = createFace(DEITY);
  private final Canvas judgeFace = createFace(JUDGE);
  private final ImageView statue = new ImageView();
  private final Ellipse statueShadow =
      new Ellipse(STATUE.getMinX() + STATUE.getWidth() / 2, STATUE.getMaxY() - 8, 66, 13);
  private final Canvas award = new Canvas(AWARD.getWidth(), AWARD.getHeight());
  private final Rectangle awardFrame =
      new Rectangle(AWARD.getMinX(), AWARD.getMinY(), AWARD.getWidth(), AWARD.getHeight());
  private final Ellipse blaze = new Ellipse(DEITY.getX(), DEITY.getY(), 128, 156);
  private final Circle charge = new Circle(HAND.getX(), HAND.getY(), 60);
  private final List<Polygon> lightnings = new ArrayList<>();
  private final Polyline flashGlow = new Polyline();
  private final Polyline flash = new Polyline();
  private final Group sides = new Group(createSide(0, SIDE), createSide(WIDTH, WIDTH - SIDE));
  private final Scale scale = new Scale();
  private final Group content =
      new Group(
          painting,
          sides,
          land,
          statueShadow,
          statue,
          award,
          awardFrame,
          deityFace,
          judgeFace,
          blaze,
          charge,
          flashGlow,
          flash);
  private final Pane pane = new Pane(content);
  private final Random random = new Random();
  private LandRelief relief;
  private Judgement shown;

  /**
   * Seconds: when the last lightning landed and when its way changed.
   */
  private double landed = Double.NEGATIVE_INFINITY;

  private double changed;

  JudgementScreen(App app) {
    this.app = app;
    pane.setMouseTransparent(true);
    pane.setVisible(false);
    pane.setStyle("-fx-background-color: black;");
    content.getTransforms().add(scale);
    painting.setFitWidth(WIDTH);
    painting.setFitHeight(HEIGHT);
    final double landScale = LAND_WIDTH / LandRelief.WIDTH;
    land.setFitWidth(LAND_WIDTH);
    land.setFitHeight(landScale * LandRelief.HEIGHT);
    land.relocate(LAND.getX() - LAND_WIDTH / 2, LAND.getY() - LAND_WIDTH / 6 - landScale * LandRelief.ROOM_ABOVE);
    // (their yellow would stand out from the stone of the gods)
    deityFace.setEffect(new ColorAdjust(0, -0.45, 0.04, 0));
    judgeFace.setEffect(new ColorAdjust(0, -0.45, 0.04, 0));
    statue.relocate(STATUE.getMinX(), STATUE.getMinY());
    statue.setFitWidth(STATUE.getWidth());
    statue.setFitHeight(STATUE.getHeight());
    statueShadow.setFill(Color.rgb(20, 14, 10, 0.6));
    statueShadow.setEffect(new BoxBlur(22, 12, 3));
    award.relocate(AWARD.getMinX(), AWARD.getMinY());
    awardFrame.setFill(null);
    awardFrame.setStroke(createGold());
    awardFrame.setStrokeWidth(4);
    awardFrame.setEffect(new DropShadow(14, StoneLook.getShadow()));
    blaze.setFill(createGlow());
    charge.setFill(createGlow());
    flashGlow.setStroke(GLOW);
    flashGlow.setStrokeWidth(9);
    flashGlow.setEffect(new BoxBlur(9, 9, 2));
    flash.setStroke(LIGHT);
    flash.setStrokeWidth(3);
    for (final Polyline line : List.of(flashGlow, flash)) {
      line.setStrokeLineJoin(StrokeLineJoin.ROUND);
    }
    for (final Node node : List.of(blaze, charge, flashGlow, flash)) {
      node.setBlendMode(BlendMode.ADD);
    }
    for (int number = 0; number < Judgement.MOST_LIGHTNINGS; number++) {
      lightnings.add(createLightning(number));
    }
    content.getChildren().addAll(content.getChildren().indexOf(blaze), lightnings);
  }

  Node getNode() {
    return pane;
  }

  boolean isAvailable() {
    return available;
  }

  boolean isShown() {
    return pane.isVisible();
  }

  /**
   * Shows it in a window of this size when the program is there.
   *
   * @param seconds the time, from any beginning
   */
  void update(double width, double height, double seconds) {
    final Judgement judgement = app.getJudgement();
    pane.setVisible(judgement != null);
    if (judgement == null) {
      shown = null;
      return;
    }
    if (relief == null) {
      relief = new LandRelief();
      painting.setImage(new Image(file.toUri().toString()));
    }
    fitInto(width, height);
    if (shown == null) {
      landed = Double.NEGATIVE_INFINITY;
    }
    if (shown == null || shown.landVersion() != judgement.landVersion()) {
      land.setImage(relief.draw(judgement.land()));
    }
    if (shown == null || !shown.deityFace().equals(judgement.deityFace())) {
      paintFace(deityFace, judgement.deityFace());
    }
    if (shown == null || !shown.judgeFace().equals(judgement.judgeFace())) {
      paintFace(judgeFace, judgement.judgeFace());
    }
    if (shown == null) {
      paintAward(judgement);
    } else if (judgement.lightnings() > shown.lightnings()) {
      landed = seconds;
      changed = Double.NEGATIVE_INFINITY;
    }
    shown = judgement;
    moveLightnings(judgement, seconds);
  }

  private void fitInto(double width, double height) {
    final PaintingPlace place = PaintingPlace.find(width, height, WIDTH, HEIGHT, NEEDED);
    scale.setX(place.scale());
    scale.setY(place.scale());
    content.setTranslateX(place.left());
    content.setTranslateY(place.top());
    // (a window wider than the painting is black beside it)
    sides.setVisible(place.left() > 0);
  }

  private void moveLightnings(Judgement judgement, double seconds) {
    final double since = seconds - landed;
    final double strength = Math.max(0, 1 - since / FLASH_TIME);
    for (int number = 0; number < lightnings.size(); number++) {
      final Polygon lightning = lightnings.get(number);
      lightning.setVisible(number < judgement.lightnings());
      final double growth = number == judgement.lightnings() - 1 ? 1 + 0.9 * strength * strength : 1;
      lightning.setScaleX(growth);
      lightning.setScaleY(growth);
    }
    final double flicker = 0.85 + 0.15 * Math.sin(seconds * 23) * Math.sin(seconds * 37);
    blaze.setOpacity(0.8 * strength * strength);
    charge.setOpacity(Math.max(strength, 0.25 + 0.75 * judgement.windUp()) * flicker);
    final double size = 0.6 + 0.7 * judgement.windUp();
    charge.setScaleX(size);
    charge.setScaleY(size);
    flash.setVisible(strength > 0);
    flashGlow.setVisible(strength > 0);
    flash.setOpacity(Math.min(1, 2 * strength));
    flashGlow.setOpacity(flash.getOpacity());
    if (strength > 0 && seconds - changed > FLASH_CHANGE) {
      changed = seconds;
      flash.getPoints().setAll(createWay(getPlace(judgement.lightnings() - 1)));
      flashGlow.getPoints().setAll(flash.getPoints());
    }
  }

  private List<Double> createWay(Point2D goal) {
    final Point2D way = goal.subtract(HAND);
    final Point2D aside = new Point2D(-way.getY(), way.getX()).normalize();
    final List<Double> points = new ArrayList<>();
    for (int bend = 0; bend <= FLASH_BENDS; bend++) {
      final double share = (double) bend / FLASH_BENDS;
      final double offset = bend % FLASH_BENDS == 0 ? 0 : (random.nextDouble() - 0.5) * 0.3 * way.magnitude();
      final Point2D point = HAND.add(way.multiply(share)).add(aside.multiply(offset));
      points.add(point.getX());
      points.add(point.getY());
    }
    return points;
  }

  /**
   * Where a lightning ends up at the medallion.
   */
  private static Point2D getPlace(int number) {
    final double angle = Math.toRadians(FIRST_ANGLE + number * ANGLE_STEP);
    return DEITY.add(AROUND.getX() * Math.sin(angle), -AROUND.getY() * Math.cos(angle));
  }

  private static Polygon createLightning(int number) {
    final Polygon lightning = new Polygon(LIGHTNING);
    final Point2D place = getPlace(number);
    lightning.setTranslateX(place.getX());
    lightning.setTranslateY(place.getY());
    lightning.setRotate(FIRST_ANGLE + number * ANGLE_STEP);
    lightning.setFill(createGold());
    lightning.setStroke(StoneLook.getShadow());
    lightning.setStrokeWidth(1.2);
    final DropShadow glow = new DropShadow(16, GLOW);
    glow.setSpread(0.35);
    lightning.setEffect(glow);
    return lightning;
  }

  /**
   * Darkness at one side of the painting that ends within it.
   */
  private static Rectangle createSide(double from, double to) {
    final Rectangle side = new Rectangle(Math.min(from, to), 0, Math.abs(to - from), HEIGHT);
    side.setFill(
        new LinearGradient(
            from, 0, to, 0, false, CycleMethod.NO_CYCLE, new Stop(0, Color.BLACK), new Stop(1, Color.TRANSPARENT)));
    return side;
  }

  private static LinearGradient createGold() {
    return new LinearGradient(
        0,
        0,
        0.4,
        1,
        true,
        CycleMethod.NO_CYCLE,
        new Stop(0, Color.rgb(255, 240, 180)),
        new Stop(0.5, Color.rgb(240, 184, 74)),
        new Stop(1, Color.rgb(176, 108, 28)));
  }

  private static RadialGradient createGlow() {
    return new RadialGradient(
        0,
        0,
        0.5,
        0.5,
        0.5,
        true,
        CycleMethod.NO_CYCLE,
        new Stop(0, Color.rgb(255, 246, 214, 0.95)),
        new Stop(0.25, Color.rgb(255, 210, 110, 0.55)),
        new Stop(1, Color.TRANSPARENT));
  }

  private static Canvas createFace(Point2D middle) {
    final Canvas face = new Canvas(Judgement.FACE_WIDTH * FACE_SCALE, Judgement.FACE_HEIGHT * FACE_SCALE);
    face.relocate(middle.getX() - face.getWidth() / 2, middle.getY() - face.getHeight() / 2);
    return face;
  }

  private void paintFace(Canvas canvas, List<MenuSheet.Image> parts) {
    final int columns = (int) canvas.getWidth() * FINER;
    final int rows = (int) canvas.getHeight() * FINER;
    final double size = FACE_SCALE * FINER;
    final int[] face = new int[columns * rows];
    for (final MenuSheet.Image part : parts) {
      final ScreenArea area = part.area();
      final int width = (int) Math.round(size * area.width());
      final int height = (int) Math.round(size * area.height());
      final int left = (int) Math.round(size * area.x());
      final int top = (int) Math.round(size * area.y());
      final int[] pixels = app.getScaledPixels(part.picture(), width, height);
      for (int row = Math.max(0, -top); row < Math.min(height, rows - top); row++) {
        for (int column = Math.max(0, -left); column < Math.min(width, columns - left); column++) {
          final int pixel = pixels[row * width + column];
          if (Colour.alphaOf(pixel) > 127) {
            face[(top + row) * columns + left + column] = Colour.opaque(pixel);
          }
        }
      }
    }
    paint(canvas, smoothEdge(face, columns, rows), columns, rows);
  }

  /**
   * The parts of the faces are cut out along the original's large points: rounds these steps off.
   */
  private static int[] smoothEdge(int[] pixels, int columns, int rows) {
    final int[] smooth = new int[pixels.length];
    final int most = (2 * EDGE_BLUR + 1) * (2 * EDGE_BLUR + 1);
    for (int row = 0; row < rows; row++) {
      for (int column = 0; column < columns; column++) {
        final int pixel = pixels[row * columns + column];
        if (pixel == 0) {
          continue;
        }
        int around = 0;
        for (int y = Math.max(0, row - EDGE_BLUR); y <= Math.min(rows - 1, row + EDGE_BLUR); y++) {
          for (int x = Math.max(0, column - EDGE_BLUR); x <= Math.min(columns - 1, column + EDGE_BLUR); x++) {
            around += pixels[y * columns + x] != 0 ? 1 : 0;
          }
        }
        final double cover = Math.clamp(((double) around / most - 0.42) * 4, 0, 1);
        smooth[row * columns + column] = Colour.withAlpha(pixel, (int) Math.round(255 * cover));
      }
    }
    return smooth;
  }

  private void paintAward(Judgement judgement) {
    final Path file = ProgramFolder.findFigures().resolve("awards/award_" + judgement.awardNumber() + ".png");
    final boolean won = judgement.award() != null;
    final boolean modelled = won && Files.isRegularFile(file);
    statue.setImage(modelled ? new Image(file.toUri().toString(), 0, 0, true, true) : null);
    statueShadow.setVisible(modelled);
    award.setVisible(won && !modelled);
    awardFrame.setVisible(won && !modelled);
    if (award.isVisible()) {
      final int columns = (int) award.getWidth() * FINER;
      final int rows = (int) award.getHeight() * FINER;
      paint(award, app.getScaledPixels(judgement.award().picture(), columns, rows), columns, rows);
    }
  }

  /**
   * Fills the canvas with a picture.
   */
  private static void paint(Canvas canvas, int[] pixels, int columns, int rows) {
    final WritableImage picture = new WritableImage(columns, rows);
    picture.getPixelWriter().setPixels(0, 0, columns, rows, PixelFormat.getIntArgbInstance(), pixels, 0, columns);
    canvas.getGraphicsContext2D().clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
    canvas.getGraphicsContext2D().drawImage(picture, 0, 0, canvas.getWidth(), canvas.getHeight());
  }
}
