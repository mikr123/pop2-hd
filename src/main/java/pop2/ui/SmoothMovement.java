package pop2.ui;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import pop2.gfx.LogicPoint;
import pop2.gfx.PixelOffset;
import pop2.gfx.ViewRender;
import pop2.logic.Cell;
import pop2.logic.GameObject;
import pop2.logic.GameState;
import pop2.logic.ObjectKind;
import pop2.logic.Position;

/**
 * Makes figures glide instead of jumping from tick to tick: remembers where every object was before a tick and gives
 * for the pictures between two ticks how far the moved ones have to be drawn back. Only the drawing changes, not the
 * game (SMOOTH in the game requester).
 */
final class SmoothMovement {

  /**
   * Two cells in 1/256 of a cell: whoever got further in one tick jumped and is not drawn on the way.
   */
  private static final int LONGEST_WAY = 512;

  /**
   * Where an object stood before the last tick, to draw it between there and its new place.
   */
  private record RecordPlace(ObjectKind kind, int cellX, int fineX, int cellY, int fineY) {

    static RecordPlace of(GameObject object) {
      return new RecordPlace(
          object.getKind(), object.getCellX(), object.getFineX(), object.getCellY(), object.getFineY());
    }

    private int getExactX() {
      return Position.toExact(cellX, fineX);
    }

    private int getExactY() {
      return Position.toExact(cellY, fineY);
    }
  }

  /**
   * The positions before the last tick, by object.
   */
  private Map<GameObject, RecordPlace> previous = new LinkedHashMap<>();

  /**
   * The game screen: its pictures and tables follow the world type.
   */
  private final GameScreen screen;

  private final GameState gameState;

  SmoothMovement(GameScreen screen) {
    this.screen = screen;
    this.gameState = screen.getGameState();
  }

  /**
   * Before a tick (with SMOOTH): the position of every figure, effect and papal magnet (kind, cell x, fine x, cell y,
   * fine y).
   */
  void takeSnapshot() {
    final Map<GameObject, RecordPlace> places = new LinkedHashMap<>();
    gameState.getFigures().forEach(figure -> addPlace(places, figure));
    gameState.getEffects().forEach(effect -> addPlace(places, effect));
    gameState.getMagnets().forEach(magnet -> addPlace(places, magnet));
    previous = places;
  }

  private static void addPlace(Map<GameObject, RecordPlace> places, GameObject object) {
    if (!object.isKind(ObjectKind.NONE) && object.getOwner() != 0) {
      places.put(object, RecordPlace.of(object));
    }
  }

  /**
   * The screen offsets of the records that moved in the last tick: drawn at the part (1 - alpha) of the way back to
   * their position before it; not across more than 2 cells (a new record, a jump). alpha: the part of the way to the
   * next tick (below 1).
   */
  Map<GameObject, PixelOffset> getShifts(double alpha) {
    final double back = 1.0 - alpha;
    final Map<GameObject, PixelOffset> shift = new HashMap<>();
    for (final Map.Entry<GameObject, RecordPlace> entry : previous.entrySet()) {
      final GameObject record = entry.getKey();
      final RecordPlace before = entry.getValue();
      if (!record.isKind(before.kind()) || record.getOwner() == 0) {
        continue;
      }
      final RecordPlace now = RecordPlace.of(record);
      if (now.equals(before)
          || Math.abs(now.getExactX() - before.getExactX()) > LONGEST_WAY
          || Math.abs(now.getExactY() - before.getExactY()) > LONGEST_WAY) {
        continue;
      }
      final LogicPoint from = findAnchor(before);
      final LogicPoint to = findAnchor(now);
      if (from == null || to == null) {
        continue;
      }
      final int dx = (int) Math.rint(2 * (from.x() - to.x()) * back);
      final int dy = (int) Math.rint(2 * (from.y() - to.y()) * back);
      if (dx != 0 || dy != 0) {
        shift.put(record, new PixelOffset(dx, dy));
      }
    }
    return shift;
  }

  /**
   * The point of the whole map, in logic units, where the figures at this place stand; null off the map.
   */
  private LogicPoint findAnchor(RecordPlace place) {
    final int x = place.cellX();
    final int y = place.cellY();
    if (!(0 <= x && x < Position.MAP_CELLS && 0 <= y && y < Position.MAP_CELLS)) {
      return null;
    }
    final Cell cell = gameState.getLandMap().getCell(y * Position.MAP_CELLS + x);
    final int ground =
        ViewRender.getGroundOffset(screen.getPictures().getGameData(), cell, place.fineX(), place.fineY());
    return new LogicPoint(
        16 * (x - y) + Math.floorDiv(place.fineX() - place.fineY(), 16), 8 * (x + y) + ground - 8 * cell.getLevel());
  }
}
