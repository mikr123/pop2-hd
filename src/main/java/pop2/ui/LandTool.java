package pop2.ui;

import java.util.ArrayDeque;
import java.util.Deque;
import pop2.logic.CellPoint;
import pop2.logic.Command;
import pop2.logic.CommandResult;
import pop2.logic.Game;
import pop2.logic.GameState;
import pop2.logic.World;
import pop2.text.Text;

/**
 * Raises and lowers the land with the mouse: a click changes one corner point by a level. In the drag mode a held
 * button brings every corner point the mouse passes to the level of the one it was pressed on. That is done with the
 * same clicks, so the land around follows and costs mana as if the player had clicked.
 */
final class LandTool {

  /**
   * Lo-res pixels the mouse may slip during a click.
   */
  private static final int CLICK_SLIP = 4;

  /**
   * Lo-res pixels between two looks at the mouse's way, less than from one corner point to the next.
   */
  private static final int WAY_STEP = 2;

  /**
   * Two-player game: ticks until a change that has not shown counts as refused.
   */
  private static final int LONGEST_ANSWER_TICKS = 15;

  private final GameScreen screen;
  private final Game game;
  private final GameState gameState;
  private final World world;

  /**
   * What is still to be done, in the order the mouse passed the corner points.
   */
  private final Deque<Target> targets = new ArrayDeque<>();

  private boolean dragMode;

  /**
   * What the held button has grabbed, or null.
   */
  private Grip grip;

  /**
   * The corner point the mouse passed last, and where the mouse was then (lo-res).
   */
  private CellPoint last;

  private int lastMouseX;
  private int lastMouseY;

  private boolean dragged;

  /**
   * The level of the grabbed corner point.
   */
  private int level;

  /**
   * Two-player game: the ticks left to wait for the change asked for, 0 when none is under way, and the height it
   * brings.
   */
  private int answerTicks;

  private int awaitedHeight;

  LandTool(GameScreen screen) {
    this.screen = screen;
    game = screen.getGame();
    gameState = screen.getGameState();
    world = game.getWorld();
  }

  void setDragMode(boolean dragMode) {
    this.dragMode = dragMode;
    if (!dragMode) {
      drop();
    }
  }

  /**
   * A button went down over a corner point: up for the left one. In the drag mode it may still become a click.
   */
  void press(PickedPoint point, int mouseX, int mouseY, boolean up) {
    if (!dragMode) {
      changeLand(point.x(), point.y(), up);
      return;
    }
    final int height = world.getPointHeight(point.x(), point.y());
    final PickedPoint onLevel = screen.getPicker().pickOnLevel(mouseX, mouseY, height);
    level = height;
    dragged = false;
    last = new CellPoint(point.x(), point.y());
    lastMouseX = mouseX;
    lastMouseY = mouseY;
    grip =
        new Grip(
            last,
            mouseX,
            mouseY,
            onLevel == null ? 0 : point.x() - onLevel.x(),
            onLevel == null ? 0 : point.y() - onLevel.y(),
            up);
  }

  void mouseMoved(int mouseX, int mouseY) {
    if (grip == null || !dragged && grip.isNear(mouseX, mouseY)) {
      return;
    }
    dragged = true;
    addWay(mouseX, mouseY);
    lastMouseX = mouseX;
    lastMouseY = mouseY;
    workOff();
  }

  void release(boolean up) {
    if (grip == null || grip.up() != up) {
      return;
    }
    if (!dragged) {
      changeLand(grip.corner().x(), grip.corner().y(), up);
    }
    grip = null;
  }

  /**
   * Lets go of the land without a click.
   */
  void drop() {
    grip = null;
    targets.clear();
    answerTicks = 0;
  }

  void beforeTick() {
    if (answerTicks > 0) {
      final CellPoint corner = targets.element().corner();
      if (world.getPointHeight(corner.x(), corner.y()) == awaitedHeight) {
        answerTicks = 0;
      } else if (--answerTicks == 0) {
        targets.remove();
      }
    }
    workOff();
  }

  /**
   * Adds the corner points on the mouse's way in small steps: how often the window reports the mouse must not matter.
   */
  private void addWay(int mouseX, int mouseY) {
    final int wayX = mouseX - lastMouseX;
    final int wayY = mouseY - lastMouseY;
    final int steps = Math.max(1, Math.max(Math.abs(wayX), Math.abs(wayY)) / WAY_STEP);
    for (int step = 1; step <= steps; step++) {
      // (not the land under the mouse: it moves away from there as soon as it is raised or lowered)
      final PickedPoint onLevel =
          screen.getPicker().pickOnLevel(lastMouseX + wayX * step / steps, lastMouseY + wayY * step / steps, level);
      if (onLevel != null) {
        final CellPoint corner = new CellPoint(onLevel.x() + grip.offsetX(), onLevel.y() + grip.offsetY());
        if (!corner.equals(last)) {
          targets.add(new Target(corner, level));
          last = corner;
        }
      }
    }
  }

  private void workOff() {
    while (!targets.isEmpty() && answerTicks == 0) {
      final CellPoint corner = targets.element().corner();
      final int wanted = targets.element().level();
      final int height = world.getPointHeight(corner.x(), corner.y());
      final boolean up = height < wanted;
      if (height < 0
          || height == wanted
          || !game.isLandChangeable(screen.getHumanDeity(), toCommand(up), corner.x(), corner.y())
          || !changeLand(corner.x(), corner.y(), up)) {
        targets.remove();
      } else if (game.isCommandSinkSet()) {
        answerTicks = LONGEST_ANSWER_TICKS;
        awaitedHeight = up ? height + 1 : height - 1;
      } else if (world.getPointHeight(corner.x(), corner.y()) == height) {
        targets.remove();
      }
    }
  }

  private static Command toCommand(boolean up) {
    return up ? Command.RAISE : Command.LOWER;
  }

  /**
   * Raises or lowers a corner point with the original's rules and billing; refused by the interface when the close-up
   * does not allow it or the deity cannot pay one corner. Returns whether it was done, in a two-player game whether it
   * was asked for.
   */
  private boolean changeLand(int pointX, int pointY, boolean up) {
    final int human = screen.getHumanDeity();
    if (!screen.isLandAllowed(pointX, pointY)) {
      screen.setMessage(Text.get("msg.landNotAllowed"));
      return false;
    }
    if (!game.getEffects().isAffordable(gameState, human, 0)) {
      screen.setMessage(Text.get("msg.mana"));
      return false;
    }
    if (game.isCommandSinkSet()) { // (two-player game: as a command in its tick, on both computers)
      game.queueCommand(human, toCommand(up), pointX, pointY);
      return true;
    }
    final CommandResult result = game.changeLand(human, toCommand(up), pointX, pointY);
    screen.setMessage(
        Text.format(
            "msg.land",
            Text.get(up ? "msg.raised" : "msg.lowered"),
            pointX,
            pointY,
            Text.get(result.isDone() ? "msg.yes" : "msg.refused"),
            gameState.getProgress().getChangedCorners(),
            result.paid()));
    return result.isDone();
  }

  /**
   * A corner point and the level it is to be brought to.
   */
  private record Target(CellPoint corner, int level) {
  }

  /**
   * Where a button was pressed.
   *
   * @param corner the corner point there
   * @param mouseX where the mouse was (lo-res)
   * @param offsetX from the point that level land would have under the mouse to the corner point: on a slope the mouse
   *     may lie in front of it
   * @param up the left button
   */
  private record Grip(CellPoint corner, int mouseX, int mouseY, int offsetX, int offsetY, boolean up) {

    private boolean isNear(int x, int y) {
      return Math.abs(x - mouseX) <= CLICK_SLIP && Math.abs(y - mouseY) <= CLICK_SLIP;
    }
  }
}
