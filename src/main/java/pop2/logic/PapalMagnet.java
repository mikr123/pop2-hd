package pop2.logic;

import static pop2.logic.Bits.signed8;
import static pop2.logic.StateResult.AGAIN;
import static pop2.logic.StateResult.NEXT;
import static pop2.logic.StateResult.NO;
import static pop2.logic.StateResult.YES;

/**
 * The papal magnet of each deity: the walkers with behaviour GO_TO_MAGNET walk to it and wait there; the leader stands
 * at it, and when the leader is lost the magnet jumps to where he stood.
 */
final class PapalMagnet implements MagnetActions {

  private final WalkerTables walkerTables;
  private final GameState gameState;
  private final ObjectTable objects;

  /**
   * The walkers: deciding, upkeep, the step around obstacles, joining.
   */
  private WalkerActions walkers;

  PapalMagnet(WalkerTables walkerTables, GameState gameState, ObjectTable objects) {
    this.walkerTables = walkerTables;
    this.gameState = gameState;
    this.objects = objects;
  }

  /**
   * The roles of the other parts this part uses (they need each other, so they are given after all are built).
   */
  void useActions(WalkerActions walkersPart) {
    walkers = walkersPart;
  }

  @Override
  public StateResult goToMagnet(Figure object, boolean paid) {
    final Player player = object.getOwnerPlayer();
    if (!player.isBehaviour(Behaviour.GO_TO_MAGNET)) {
      return walkers.decide(object);
    }
    if (!paid && !walkers.payUpkeep(object)) {
      return AGAIN; // (7290: back to the tile check)
    }
    GameObject magnet = player.getMagnet(); // the papal magnet
    if (!object.isFlag(ObjectFlag.LEADER) && player.getLeader().isExisting()) {
      magnet = player.getLeader(); // followers go to the leader
    }
    final int steps = walkers.aimAroundObstacles(object, magnet.getCellX(), magnet.getCellY());
    object.setStepsLeft(steps);
    if (steps != 0) {
      object.getWalker().setNextState(ObjectState.GO_TO_MAGNET);
      object.setState(ObjectState.WALK);
      return YES;
    }
    object.setFineX(magnet.getFineX());
    object.setFineY(magnet.getFineY());
    if (!player.getLeader().isExisting()) {
      player.setLeader(object);
      object.addFlag(ObjectFlag.LEADER);
    }
    if (!object.isFlag(ObjectFlag.LEADER)) {
      walkers.join(object, player.getLeader());
      return NO;
    }
    object.setAnimation(Sequence.AT_MAGNET);
    object.setState(ObjectState.AT_MAGNET);
    object.setStepsLeft(walkerTables.getMagnetWait());
    return YES;
  }

  StateResult stayAtMagnet(Figure object) {
    walkerTables.stepAnimation(object, true);
    final Player player = object.getOwnerPlayer();
    if (!player.isBehaviour(Behaviour.GO_TO_MAGNET)) {
      object.setAnimation(0);
      return walkers.decide(object);
    }
    final int steps = object.getStepsLeft() - 1;
    object.setStepsLeft(steps);
    if (steps <= 0) {
      object.setStepsLeft(walkerTables.getMagnetWait());
      if (!walkers.payUpkeep(object)) {
        return AGAIN; // (72FA: back to the tile check)
      }
    }
    final GameObject magnet = player.getMagnet();
    if (object.getCellX() == magnet.getCellX() && object.getCellY() == magnet.getCellY()) {
      return YES;
    }
    object.setState(ObjectState.GO_TO_MAGNET);
    object.setAnimation(0);
    return NEXT;
  }

  /**
   * BE8D: the leader loses its office; the papal magnet jumps to where it stood.
   */
  @Override
  public void loseLeader(Figure object) {
    if (object.isFlag(ObjectFlag.LEADER)) {
      object.removeFlags(ObjectFlag.LEADER);
      object.getOwnerPlayer().removeLeader();
      moveTo(object.getOwner(), object.getCellX(), object.getCellY());
    }
  }

  /**
   * BDC8: put the deity's papal magnet on cell (x, y), clamped to the map (signed byte compares).
   */
  @Override
  public void moveTo(int owner, int x, int y) {
    final Player player = gameState.getPlayerOfOwner(owner);
    final GameObject magnet = player.getMagnet();
    objects.unlink(magnet);
    x = signed8(x);
    y = signed8(y);
    x = x < 0 ? 0 : Math.min(x, 63);
    y = y < 0 ? 0 : Math.min(y, 63);
    magnet.setCellX(x);
    magnet.setFineY(Position.CELL_MIDDLE);
    magnet.setCellY(y);
    magnet.setFineX(Position.CELL_MIDDLE);
    objects.link(magnet);
  }
}
