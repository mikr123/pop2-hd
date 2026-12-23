package pop2.logic;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.IntStream;

/**
 * Runs the game logic from a save game for a number of ticks and writes the SHA-1 of the data segment after every tick
 * (one line each): two runs with the same hashes went the same way, for example before and after a change of the code.
 * The segment after one tick can be written too, to see what differs.
 *
 * <p>usage: DebugHashRun GAME_DIR SAVE.GAM|level:N|custom:N TICKS HASHES.TXT [DUMP_TICK DUMP.BIN] [--fix=N,N] [--no-ai]
 * [--cmds=SEED [--no-armageddon]]
 *
 * <p>The first line is the segment after loading / building (tick 0), then one line per tick.
 */
public final class DebugHashRun {

  private DebugHashRun() {
  }

  /**
   * The random numbers of --cmds (a linear congruential generator with 31 bits): multiplier and increment.
   */
  private static final long TEST_RANDOM_MULTIPLIER = 1103515245L;

  private static final long TEST_RANDOM_INCREMENT = 12345L;

  private static int nextTestRandom(long[] state) {
    state[0] = (state[0] * TEST_RANDOM_MULTIPLIER + TEST_RANDOM_INCREMENT) & Integer.MAX_VALUE;
    return (int) (state[0] / 65536);
  }

  public static void main(String[] args) throws IOException, NoSuchAlgorithmException {
    final Path gameDir = Path.of(args[0]);
    // a save game, or level:N (conquest level N) / custom:N (custom game at conquest level N)
    final String kind = args[1].startsWith("level:") ? "level" : args[1].startsWith("custom:") ? "custom" : null;
    final byte[] saveGame = kind != null ? new byte[45998] : Files.readAllBytes(Path.of(args[1]));
    final int ticks = Integer.parseInt(args[2]);
    final Path hashFile = Path.of(args[3]);
    int dumpTick = -1;
    Path dump = null;
    boolean computerDeity = true;
    boolean noArmageddon = false;
    long[] testRandom = null;
    final List<Integer> fixes = new ArrayList<>();
    final List<String> positional = new ArrayList<>();
    for (int argIndex = 4; argIndex < args.length; argIndex++) {
      final String argument = args[argIndex];
      if (argument.isBlank()) {
        continue; // (empty arguments from scripts)
      }
      if (argument.startsWith("--fix=")) {
        fixes.addAll(Fixes.parse(argument.substring(6))); // (also "all")
      } else if (argument.startsWith("--cmds=")) {
        testRandom = new long[] {Long.parseLong(argument.substring(7))};
      } else if (argument.equals("--no-armageddon")) {
        noArmageddon = true;
      } else if (argument.equals("--no-ai")) {
        computerDeity = false;
      } else if (argument.startsWith("--")) {
        throw new IllegalArgumentException("unknown option " + argument);
      } else {
        positional.add(argument);
      }
    }
    // DUMP_TICK DUMP.BIN: both or neither
    if (positional.size() == 2) {
      dumpTick = Integer.parseInt(positional.get(0));
      dump = Path.of(positional.get(1));
    } else if (!positional.isEmpty()) {
      throw new IllegalArgumentException("DUMP_TICK and DUMP.BIN belong together: " + positional);
    }
    Fixes.setActive(fixes);
    final Game game = GameSetup.build(gameDir, saveGame, computerDeity);
    if (kind != null) {
      final byte[] conquest = Files.readAllBytes(gameDir.resolve("DATA").resolve("CONQUEST.DAT"));
      final int number = Integer.parseInt(args[1].substring(kind.length() + 1));
      if (kind.equals("custom")) {
        game.getGameState().getLevel().setNumber(number);
        new LevelBuilder(game).buildCustom(conquest, 1);
      } else {
        new LevelBuilder(game).buildConquest(conquest, number, 1);
      }
    }
    final MessageDigest sha1 = MessageDigest.getInstance("SHA-1");
    final HexFormat hexFormat = HexFormat.of();
    final long startNanos = System.nanoTime();
    int ticksDone = 0;
    try (PrintWriter hashes = new PrintWriter(Files.newBufferedWriter(hashFile))) {
      hashes.println(
          hexFormat.formatHex(sha1.digest(game.getGameState().toImage()))); // (tick 0: after loading / building)
      if (dumpTick == 0) {
        Files.write(dump, game.getGameState().toImage());
      }
      int[] commands = null;
      if (testRandom != null) {
        for (int deity = 1; deity <= 2; deity++) {
          game.getGameState().getPlayer(deity).setMana(5_000_000L);
        }
        final boolean skipArmageddon = noArmageddon;
        commands =
            IntStream.concat(
                    IntStream.of(Command.RAISE.getCode(), Command.LOWER.getCode()),
                    Command.getEffects().stream()
                        .filter(command -> command != Command.ARMAGEDDON || !skipArmageddon)
                        .mapToInt(command -> command.getCode()))
                .toArray();
      }
      for (int tick = 1; tick <= ticks; tick++) {
        if (testRandom != null && tick % 7 == 0) {
          final int owner = 1 + nextTestRandom(testRandom) % 2;
          final int command = commands[nextTestRandom(testRandom) % commands.length];
          final int x = nextTestRandom(testRandom) % 64;
          final int y = nextTestRandom(testRandom) % 64;
          final int direction = nextTestRandom(testRandom) % 4;
          if (command == Command.RAISE.getCode() || command == Command.LOWER.getCode()) {
            game.queueCommand(owner, Command.of(command), x, y);
          } else {
            game.requestCommand(owner, Command.of(command), x, y, direction);
          }
        }
        game.tick(true);
        ticksDone = tick;
        hashes.println(hexFormat.formatHex(sha1.digest(game.getGameState().toImage())));
        if (tick == dumpTick) { // (dumpTick >= 0 only together with dump)
          Files.write(dump, game.getGameState().toImage());
        }
        if (game.getResult() != null) {
          final Game.Result result = game.getResult();
          hashes.println(
              "over loser "
                  + result.loser()
                  + " winner "
                  + result.winner()
                  + " humanWon "
                  + result.humanWon()
                  + " days "
                  + result.days()
                  + " score "
                  + result.score()
                  + " next "
                  + (result.nextLevel() == null ? "none" : result.nextLevel()));
          break;
        }
      }
    }
    final long millis = (System.nanoTime() - startNanos) / 1_000_000;
    System.out.println(
        "ticks "
            + ticksDone
            + " in "
            + millis
            + " ms; unhandled "
            + game.getObjectSimulation().getUnhandledDebugCounts()
            + " "
            + game.getProcesses().getUnhandledDebugCounts()
            + " commands "
            + game.getUnhandledCommandDebugCount());
  }
}
