package pop2.ui;

import pop2.gfx.CellObjects;
import pop2.gfx.CloseUp;
import pop2.gfx.ViewRender;
import pop2.logic.CellPoint;
import pop2.logic.Figure;
import pop2.logic.GameObject;
import pop2.logic.GameState;
import pop2.logic.ObjectFlag;
import pop2.logic.ObjectList;
import pop2.logic.Position;
import pop2.text.Text;

/**
 * Which figure the close-up and the colosseum show: the query "?" in the close-up, the next hero (the diamond's right
 * button, 01BA:6530), the close-up moved to a figure.
 */
final class FigureFocus {

  /**
   * (01BA:6530) The close-up shows a figure 4 cells from its corner.
   */
  private static final int VIEW_MIDDLE = 4;

  /**
   * How long the colosseum shows a figure brought there before the queried one comes back (ticks).
   */
  private static final int SHOW_TICKS = 100;

  /**
   * How far from an anchor a click still hits a walker / another figure (lo-res).
   */
  private static final int WALKER_REACH = 8;

  private static final int OTHER_REACH = 16;

  private final GameScreen screen;
  private final MapView mapView;
  private final GameState gameState;

  FigureFocus(GameScreen screen) {
    this.screen = screen;
    mapView = screen.getMapView();
    this.gameState = screen.getGameState();
  }

  /**
   * The close-up moved so that the figure lies in its middle.
   */
  void viewTo(GameObject object) {
    mapView.placeAt(object.getCellX() - VIEW_MIDDLE, object.getCellY() - VIEW_MIDDLE);
  }

  /**
   * The figure into the colosseum (0xB3A0); the queried one comes back after 100 ticks.
   */
  void showInColosseum(GameObject object) {
    gameState.getScreen().showFigureFor(object, SHOW_TICKS);
  }

  /**
   * (01BA:6530) The diamond's right button: the next hero of the human after the last one (0xB37E) into the colosseum
   * and the close-up; follow (button held): the last one again while it is a hero.
   */
  void showNextHero(int human, boolean follow) {
    final Figure last = gameState.getScreen().getLastHero();
    if (follow && isHeroOf(last, human)) {
      showInColosseum(last);
      viewTo(last);
      return;
    }
    final Figure found = findNextHero(last, human);
    if (found == null) {
      gameState.getScreen().setLastHero(GameObject.none(gameState));
      return;
    }
    gameState.getScreen().setLastHero(found);
    showInColosseum(found);
    viewTo(found);
  }

  /**
   * The next hero behind the last one in the list of figures; it goes round and ends with the last one. Null: the deity
   * has no hero.
   */
  private Figure findNextHero(Figure last, int human) {
    final ObjectList<Figure> figures = gameState.getFigures();
    final int start = figures.getNumber(last);
    for (int step = 1; step <= figures.getCount(); step++) {
      final Figure figure = figures.get((start + step) % figures.getCount());
      if (isHeroOf(figure, human)) {
        return figure;
      }
    }
    return null;
  }

  private static boolean isHeroOf(Figure figure, int human) {
    return figure.getOwner() == human && figure.isFlag(ObjectFlag.HERO);
  }

  /**
   * The query "?" in the close-up: the figure whose anchor lies under the click becomes the queried one (0xB3A0).
   * Returns whether one was found.
   */
  boolean queryFigureAt(int lowResX, int lowResY) {
    final ViewRender.Anchors anchors = new ViewRender.Anchors();
    final boolean full = mapView.isFullScreen();
    final BigTable table = full ? null : mapView.getBigTable();
    final TableOrigin origin = table != null ? mapView.getTableOrigin(table) : null;
    final int anchorX = full ? mapView.getFullAnchorX() : table != null ? origin.anchorX() : MapView.ANCHOR_X;
    final int anchorY = full ? mapView.getFullAnchorY() - 2 : table != null ? origin.anchorY() : MapView.ANCHOR_Y;
    final CloseUp view = new CloseUp(mapView.getOriginX(), mapView.getOriginY(), anchorX, anchorY);
    for (final CellPoint cell : mapView.getViewCells()) {
      final int x = cell.x();
      final int y = cell.y();
      if (0 <= x && x < Position.MAP_CELLS && 0 <= y && y < Position.MAP_CELLS) {
        new CellObjects(screen.getPictures().getGameData(), gameState, view.getPlace(x, y), anchors, null).findDraws();
      }
    }
    for (final ViewRender.Anchor anchor : anchors.getFound()) {
      final boolean walker = anchor.kind() == 'w';
      final int above = anchor.y() + screen.getPicker().getLoweredRows(anchor.object()) - lowResY;
      if (Math.abs(lowResX - anchor.x()) <= (walker ? WALKER_REACH : OTHER_REACH)
          && 0 <= above
          && above <= (walker ? anchor.height() : anchor.height() - 2)) {
        final Figure figure = anchor.object();
        gameState.getScreen().setShownFigure(figure);
        screen.setMessage(Text.format("msg.query", figure.getCellX(), figure.getCellY()));
        return true;
      }
    }
    screen.setMessage(Text.get("msg.noFigure"));
    return false;
  }
}
