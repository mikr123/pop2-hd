package pop2.tools;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.stream.IntStream;
import pop2.logic.Command;
import pop2.logic.Fixes;
import pop2.logic.Game;
import pop2.logic.GameSetup;
import pop2.logic.GameSnapshot;

/**
 * Debug check for the two-player game: is GameSnapshot complete, and is the logic the same on every run?
 *
 * <p>For each save game two games run side by side with the same test commands. Every few ticks the first one saves its
 * state, runs on, goes back to the saved state and runs the same ticks again; a third game is built from the saved
 * state alone and runs them too. All must give the same check sum after every tick. Also prints the time of a tick, of
 * saving, restoring and the check sum.
 *
 * <p>usage: DebugStateCheck GAME_DIR TICKS SAVE.GAM... [--fix=all] [--no-ai]
 */
public final class DebugStateCheck {

  /**
   * A test command every this many ticks.
   */
  private static final int COMMAND_EVERY = 7;

  /**
   * Go back every this many ticks, and so many ticks.
   */
  private static final int ROLLBACK_EVERY = 97;

  private static final int ROLLBACK_TICKS = 16;

  private static final long TEST_MANA = 5_000_000L;

  private static final int MAP_SIZE = 64;

  private static final int DIRECTIONS = 4;

  private static final long NANOS_PER_MICRO = 1_000L;

  private long tickNanos;
  private long saveNanos;
  private long restoreNanos;
  private long checksumNanos;
  private int timedTicks;
  private int timedStates;
  private int differences;

  private DebugStateCheck() {
  }

  public static void main(String[] args) throws IOException {
    final Path gameDir = Path.of(args[0]);
    final int ticks = Integer.parseInt(args[1]);
    final List<Path> saveGames = new ArrayList<>();
    boolean computerDeity = true;
    for (int argIndex = 2; argIndex < args.length; argIndex++) {
      if (args[argIndex].startsWith("--fix=")) {
        Fixes.setActive(Fixes.parse(args[argIndex].substring("--fix=".length())));
      } else if (args[argIndex].equals("--no-ai")) {
        computerDeity = false;
      } else {
        saveGames.add(Path.of(args[argIndex]));
      }
    }
    final DebugStateCheck check = new DebugStateCheck();
    for (final Path saveGame : saveGames) {
      check.checkSaveGame(
          gameDir, Files.readAllBytes(saveGame), saveGame.getFileName().toString(), ticks, computerDeity);
    }
    System.out.printf(
        "tick %d us, save %d us, restore %d us, checksum %d us; differences %d%n",
        check.tickNanos / Math.max(1, check.timedTicks) / NANOS_PER_MICRO,
        check.saveNanos / Math.max(1, check.timedStates) / NANOS_PER_MICRO,
        check.restoreNanos / Math.max(1, check.timedStates) / NANOS_PER_MICRO,
        check.checksumNanos / Math.max(1, check.timedTicks) / NANOS_PER_MICRO,
        check.differences);
    System.exit(check.differences == 0 ? 0 : 1);
  }

  private void checkSaveGame(Path gameDir, byte[] saveGame, String name, int ticks, boolean computerDeity) {
    final Game main = GameSetup.build(gameDir, saveGame, computerDeity);
    final Game twin = GameSetup.build(gameDir, saveGame, computerDeity);
    for (final Game game : List.of(main, twin)) {
      for (int deity = 1; deity <= 2; deity++) {
        game.getGameState().getPlayer(deity).setMana(TEST_MANA);
      }
    }
    final int[] commandCodes =
        IntStream.concat(
                IntStream.of(Command.RAISE.getCode(), Command.LOWER.getCode()),
                Command.getEffects().stream()
                    .filter(command -> command != Command.ARMAGEDDON)
                    .mapToInt(Command::getCode))
            .toArray();
    int tick = 1;
    while (tick <= ticks && main.getResult() == null) {
      if (tick % ROLLBACK_EVERY == 0) {
        checkRollback(gameDir, main, name, tick, commandCodes, computerDeity);
      }
      runTick(main, tick, commandCodes, true);
      runTick(twin, tick, commandCodes, false);
      final int mainChecksum = main.takeSnapshot().getSharedChecksum();
      final int twinChecksum = twin.takeSnapshot().getSharedChecksum();
      if (mainChecksum != twinChecksum) {
        report(name, tick, "twin", mainChecksum, twinChecksum);
      }
      tick++;
    }
    System.out.printf("%s: %d ticks%s%n", name, tick - 1, main.getResult() != null ? " (level over)" : "");
  }

  /**
   * Runs ROLLBACK_TICKS ticks, goes back, runs them again, and runs them in a game built from the saved state; then
   * goes back to the saved state.
   */
  private void checkRollback(
      Path gameDir, Game main, String name, int firstTick, int[] commandCodes, boolean computerDeity) {
    long start = System.nanoTime();
    final GameSnapshot saved = main.takeSnapshot();
    saveNanos += System.nanoTime() - start;
    timedStates++;
    final int[] firstRun = runTicks(main, firstTick, commandCodes);
    start = System.nanoTime();
    main.restoreSnapshot(saved);
    restoreNanos += System.nanoTime() - start;
    final int[] secondRun = runTicks(main, firstTick, commandCodes);
    final Game rebuilt = GameSetup.build(gameDir, saved.memory(), computerDeity);
    rebuilt.restoreSnapshot(saved);
    final int[] rebuiltRun = runTicks(rebuilt, firstTick, commandCodes);
    for (int index = 0; index < firstRun.length; index++) {
      if (secondRun[index] != firstRun[index]) {
        report(name, firstTick + index, "rollback", firstRun[index], secondRun[index]);
        break;
      }
      if (rebuiltRun[index] != firstRun[index]) {
        report(name, firstTick + index, "rebuilt", firstRun[index], rebuiltRun[index]);
        break;
      }
    }
    main.restoreSnapshot(saved); // (the main game goes on from here, in step with its twin)
  }

  private int[] runTicks(Game game, int firstTick, int[] commandCodes) {
    final int[] checksums = new int[ROLLBACK_TICKS];
    for (int index = 0; index < ROLLBACK_TICKS && game.getResult() == null; index++) {
      runTick(game, firstTick + index, commandCodes, false);
      checksums[index] = game.takeSnapshot().getSharedChecksum();
    }
    return checksums;
  }

  /**
   * One tick with the test command of this tick (the same for every game and every run of the tick).
   */
  private void runTick(Game game, int tick, int[] commandCodes, boolean timed) {
    if (tick % COMMAND_EVERY == 0) {
      final SplittableRandom random = new SplittableRandom(tick);
      final int owner = 1 + random.nextInt(2);
      final Command command = Command.of(commandCodes[random.nextInt(commandCodes.length)]);
      final int x = random.nextInt(MAP_SIZE);
      final int y = random.nextInt(MAP_SIZE);
      if (command == Command.RAISE || command == Command.LOWER) {
        game.queueCommand(owner, command, x, y);
      } else {
        game.requestCommand(owner, command, x, y, random.nextInt(DIRECTIONS));
      }
    }
    final long start = System.nanoTime();
    game.tick(true);
    if (timed) {
      tickNanos += System.nanoTime() - start;
      timedTicks++;
      final long checksumStart = System.nanoTime();
      game.takeSnapshot().getSharedChecksum();
      checksumNanos += System.nanoTime() - checksumStart;
    }
  }

  private void report(String name, int tick, String what, int expected, int found) {
    differences++;
    System.out.printf("%s tick %d: %s differs (%08x, %08x)%n", name, tick, what, expected, found);
  }
}
