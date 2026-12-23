package pop2.net;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import pop2.logic.Game;
import pop2.logic.GameSnapshot;
import pop2.logic.Sound;

/**
 * The game of one computer in a two-player game, computed ahead with rollback: the own commands are known (they act
 * inputDelay ticks after they were given), for the other deity "no command" is assumed until its commands arrive. If
 * one arrives for a tick already computed, the game goes back to the state before that tick and computes the ticks
 * again. At most maxRollback ticks are computed ahead of the last tick with all commands; then the game waits.
 *
 * <p>Every tick whose commands are all known gets a check sum (GameSnapshot.getSharedChecksum); the other computer must
 * have the same.
 *
 * <p>Ticks are counted from 0 (the state of the SessionSetup) in this class; the game's own tick counter goes on as
 * stored.
 */
final class RollbackSession {

  /**
   * A check sum every this many ticks.
   */
  private static final int CHECKSUM_EVERY = 16;

  /**
   * Check sums older than this many ticks without a partner are dropped (the other computer sends only its latest).
   */
  private static final int CHECKSUMS_KEPT = 1024;

  /**
   * (debugging aid) States kept for writing them when the check sums differ.
   */
  private static final int CHECKED_STATES_KEPT = 4;

  private final Game game;
  private final int localDeity;
  private final int inputDelay;
  private final int maxRollback;

  /**
   * Commands per tick (only ticks with commands are kept).
   */
  private final Map<Integer, List<NetCommand>> localCommands = new HashMap<>();

  private final Map<Integer, List<NetCommand>> remoteCommands = new HashMap<>();

  /**
   * The state before each tick that may still be computed again (key: tick).
   */
  private final Map<Integer, GameSnapshot> snapshotsBefore = new HashMap<>();

  /**
   * Own check sums of final ticks (key: tick); removed once compared.
   */
  private final Map<Integer, Integer> localChecksums = new HashMap<>();

  private final Map<Integer, Integer> remoteChecksums = new HashMap<>();

  /**
   * (debugging aid) The states after the last checked ticks, to write the one whose check sums differ.
   */
  private final Map<Integer, GameSnapshot> checkedSnapshotsDebug = new HashMap<>();

  /**
   * Told when a tick is computed: the tick (for every new tick only, not when computed again).
   */
  private final IntConsumer newTickListener;

  /**
   * The next tick to compute.
   */
  private int currentTick;

  /**
   * Up to this tick all commands of the other deity are known (-1: none).
   */
  private int remoteKnownUpTo = -1;

  /**
   * The first computed tick whose assumed commands of the other deity were wrong (-1: none).
   */
  private int firstWrongTick = -1;

  /**
   * Up to this tick the other computer has all own commands (-1: none).
   */
  private int localAcknowledgedUpTo = -1;

  private int lastChecksumTick = -1;
  private int lastChecksum;
  private int mismatchTick = -1;

  /**
   * (debugging aid) The own state after the tick whose check sums differ (null: none).
   */
  private GameSnapshot mismatchSnapshotDebug;

  private int rollbacks;
  private int recomputedTicks;
  private int deepestRollback;

  RollbackSession(Game game, int localDeity, int inputDelay, int maxRollback, IntConsumer newTickListener) {
    this.game = game;
    this.localDeity = localDeity;
    this.inputDelay = inputDelay;
    this.maxRollback = maxRollback;
    this.newTickListener = newTickListener;
  }

  /**
   * A command of this computer's deity: it acts inputDelay ticks from now.
   */
  void addLocalCommand(NetCommand command) {
    final List<NetCommand> commands =
        localCommands.computeIfAbsent(currentTick + inputDelay, tick -> new ArrayList<>());
    if (commands.size() < NetMessage.MAX_COMMANDS_PER_TICK) {
      commands.add(command);
    }
  }

  /**
   * The last tick whose own commands are final (no command can be added any more).
   */
  int getLocalFinalTick() {
    return currentTick + inputDelay - 1;
  }

  List<NetCommand> getLocalCommands(int tick) {
    return localCommands.getOrDefault(tick, List.of());
  }

  /**
   * Commands of the other deity for one tick have arrived (repeats are ignored).
   */
  void receiveRemoteCommands(int tick, List<NetCommand> commands) {
    if (tick <= remoteKnownUpTo || tick != remoteKnownUpTo + 1) {
      return; // (known already, or a gap before it: it comes again in the next message)
    }
    if (!commands.isEmpty()) {
      remoteCommands.put(tick, List.copyOf(commands));
      if (tick < currentTick && (firstWrongTick < 0 || tick < firstWrongTick)) {
        firstWrongTick = tick; // computed with "no command": go back
      }
    }
    remoteKnownUpTo = tick;
    final boolean computedRight = tick < currentTick && (firstWrongTick < 0 || firstWrongTick > tick);
    if (computedRight && tick % CHECKSUM_EVERY == 0) { // (computed with the right guess: final now)
      final GameSnapshot after = tick + 1 < currentTick ? snapshotsBefore.get(tick + 1) : game.takeSnapshot();
      recordChecksum(tick, after);
    }
  }

  /**
   * The other computer has all own commands up to this tick: older ones need not be sent again.
   */
  void setLocalAcknowledgedUpTo(int tick) {
    localAcknowledgedUpTo = Math.max(localAcknowledgedUpTo, tick);
  }

  int getLocalAcknowledgedUpTo() {
    return localAcknowledgedUpTo;
  }

  int getRemoteKnownUpTo() {
    return remoteKnownUpTo;
  }

  /**
   * A check sum of the other computer.
   */
  void receiveRemoteChecksum(int tick, int checksum) {
    if (tick >= 0 && tick % CHECKSUM_EVERY == 0) {
      remoteChecksums.put(tick, checksum);
      compareChecksums(tick);
    }
  }

  /**
   * Computes the next tick if the game may run that far ahead; first goes back if commands of the other deity came for
   * ticks already computed. Returns whether a tick was computed.
   */
  boolean advance() {
    rollBackIfNeeded();
    if (!isTickAllowed()) {
      return false;
    }
    computeTick(currentTick);
    newTickListener.accept(currentTick);
    currentTick++;
    forgetFinalTicks();
    return true;
  }

  /**
   * May the next tick be computed (not too far ahead of the other computer, level not over)?
   */
  boolean isTickAllowed() {
    return currentTick - remoteKnownUpTo <= maxRollback && game.getResult() == null;
  }

  /**
   * Goes back now if needed (also while the game waits), so that the shown state uses all commands that arrived.
   */
  void rollBackIfNeeded() {
    if (firstWrongTick < 0) {
      return;
    }
    final int firstTick = firstWrongTick;
    firstWrongTick = -1;
    game.restoreSharedSnapshot(snapshotsBefore.get(firstTick));
    rollbacks++;
    deepestRollback = Math.max(deepestRollback, currentTick - firstTick);
    Sound.runSilently( // (the sounds of these ticks were heard already)
        () -> {
          for (int tick = firstTick; tick < currentTick; tick++) {
            computeTick(tick);
            recomputedTicks++;
          }
        });
    forgetFinalTicks();
  }

  private void computeTick(int tick) {
    snapshotsBefore.put(tick, game.takeSnapshot());
    for (int deity = 1; deity <= 2; deity++) { // (always deity 1 first: the same order on both computers)
      final Map<Integer, List<NetCommand>> commands = deity == localDeity ? localCommands : remoteCommands;
      for (final NetCommand command : commands.getOrDefault(tick, List.of())) {
        command.queueIn(game, deity);
      }
    }
    game.tick(false);
    if (tick <= remoteKnownUpTo && tick % CHECKSUM_EVERY == 0) {
      recordChecksum(tick, game.takeSnapshot());
    }
  }

  private void recordChecksum(int tick, GameSnapshot after) {
    if (tick <= lastChecksumTick) {
      return;
    }
    final int checksum = after.getSharedChecksum();
    lastChecksumTick = tick;
    lastChecksum = checksum;
    localChecksums.put(tick, checksum);
    checkedSnapshotsDebug.put(tick, after);
    compareChecksums(tick);
    localChecksums.keySet().removeIf(oldTick -> oldTick < tick - CHECKSUMS_KEPT);
    remoteChecksums.keySet().removeIf(oldTick -> oldTick < tick - CHECKSUMS_KEPT);
    checkedSnapshotsDebug.keySet().removeIf(oldTick -> oldTick < tick - CHECKED_STATES_KEPT * CHECKSUM_EVERY);
  }

  private void compareChecksums(int tick) {
    final Integer local = localChecksums.get(tick);
    final Integer remote = remoteChecksums.get(tick);
    if (local == null || remote == null) {
      return;
    }
    if (!local.equals(remote) && mismatchTick < 0) {
      mismatchTick = tick;
      mismatchSnapshotDebug = checkedSnapshotsDebug.get(tick);
    }
    localChecksums.remove(tick);
    remoteChecksums.remove(tick);
  }

  /**
   * States before ticks that are final (all commands known) are no longer needed, nor their commands.
   */
  private void forgetFinalTicks() {
    final int oldestNeeded = Math.min(remoteKnownUpTo + 1, currentTick);
    snapshotsBefore.keySet().removeIf(tick -> tick < oldestNeeded);
    remoteCommands.keySet().removeIf(tick -> tick < oldestNeeded);
    localCommands.keySet().removeIf(tick -> tick < oldestNeeded && tick <= localAcknowledgedUpTo);
  }

  int getLocalDeity() {
    return localDeity;
  }

  int getCurrentTick() {
    return currentTick;
  }

  int getLastChecksumTick() {
    return lastChecksumTick;
  }

  int getLastChecksum() {
    return lastChecksum;
  }

  /**
   * The first tick whose check sums differ (-1: none so far): the two games are no longer the same.
   */
  int getMismatchTick() {
    return mismatchTick;
  }

  GameSnapshot getCheckedSnapshotDebug(int tick) {
    return checkedSnapshotsDebug.get(tick);
  }

  GameSnapshot getMismatchSnapshotDebug() {
    return mismatchSnapshotDebug;
  }

  int getRollbacks() {
    return rollbacks;
  }

  int getRecomputedTicks() {
    return recomputedTicks;
  }

  int getDeepestRollback() {
    return deepestRollback;
  }
}
