package pop2.tools;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.nio.ByteBuffer;
import java.nio.channels.DatagramChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.IntStream;
import pop2.logic.Command;
import pop2.logic.Control;
import pop2.logic.Fixes;
import pop2.logic.Game;
import pop2.logic.GameSetup;
import pop2.logic.GameSnapshot;
import pop2.net.NetCommand;
import pop2.net.NetSession;
import pop2.net.SessionSetup;

/**
 * Debug check for the two-player game: two computers in one program, connected over UDP through a relay that delays,
 * shuffles and drops datagrams. Each gives random commands for its own deity at random times and keeps its ticks in
 * step with the other (as the window would). At the end both stop at the same tick, wait for all commands, and must
 * have the same check sum; the sessions' own check sums must never have differed.
 *
 * <p>usage: DebugNetCheck GAME_DIR SAVE.GAM TICKS LATENCY_MS JITTER_MS LOSS_PERCENT [TICKS_PER_SECOND [desync]]
 *
 * <p>With desync the joining computer starts with one mana point more for deity 1: the check sums must then differ.
 */
public final class DebugNetCheck {

  private static final int DEFAULT_TICKS_PER_SECOND = 50;
  private static final long TEST_MANA = 5_000_000L;
  private static final int MAP_SIZE = 64;
  private static final int DIRECTIONS = 4;

  /**
   * On average one command every this many pictures (a picture every millisecond here).
   */
  private static final int PICTURES_PER_COMMAND = 300;

  /**
   * On average every so many commands COMPUTER ASSIST is switched on or off instead.
   */
  private static final int COMMANDS_PER_CONTROL_SWITCH = 6;

  /**
   * More than this many ticks ahead of the other computer: wait a little.
   */
  private static final double MOST_TICKS_AHEAD = 1.0;

  private static final long NANOS_PER_MILLI = 1_000_000L;
  private static final long NANOS_PER_SECOND = 1_000_000_000L;
  private static final long FINISH_TIMEOUT_MILLIS = 20_000;

  /**
   * After the last tick: keep answering this long, so the other computer gets the last commands too.
   */
  private static final long LINGER_MILLIS = 500;

  private static final int PERCENT = 100;
  private static final int RELAY_BUFFER_SIZE = 2048;
  private static final int RELAY_PAUSE_NANOS = 200_000;

  private DebugNetCheck() {
  }

  public static void main(String[] args) throws Exception {
    final Path gameDir = Path.of(args[0]);
    final byte[] saveGame = Files.readAllBytes(Path.of(args[1]));
    final int ticks = Integer.parseInt(args[2]);
    final int latencyMillis = Integer.parseInt(args[3]);
    final int jitterMillis = Integer.parseInt(args[4]);
    final int lossPercent = Integer.parseInt(args[5]);
    final int ticksPerSecond = args.length > 6 ? Integer.parseInt(args[6]) : DEFAULT_TICKS_PER_SECOND;
    final boolean desync = args.length > 7 && args[7].equals("desync");
    Fixes.setActive(Fixes.getDefaultOn());

    final Game hostGame = GameSetup.build(gameDir, saveGame, true);
    for (int deity = 1; deity <= 2; deity++) {
      hostGame.getGameState().getPlayer(deity).setMana(TEST_MANA);
      hostGame.getGameState().getPlayer(deity).setControl(Control.HUMAN); // (COMPUTER ASSIST comes as a command)
    }
    hostGame.getGameState().getScreen().setHumanDeity(1);
    final SessionSetup setup =
        new SessionSetup(1, NetSession.DEFAULT_INPUT_DELAY, Fixes.getActiveNumbers(), hostGame.takeSnapshot());
    final NetSession host = NetSession.host(0, hostGame, joinerProfile -> setup, null);
    final Relay relay = new Relay(host.getLocalPort(), latencyMillis, jitterMillis, lossPercent);
    final NetSession joiner =
        NetSession.join(
            new InetSocketAddress("127.0.0.1", relay.getPort()),
            hostGame.getGameState().getPlayer(2).getProfile(),
            joinSetup -> {
              final GameSnapshot snapshot = joinSetup.snapshot();
              final Game game = GameSetup.build(gameDir, snapshot.memory(), true);
              game.restoreSnapshot(snapshot);
              game.getGameState().getScreen().setHumanDeity(joinSetup.hostDeity() == 1 ? 2 : 1);
              if (desync) {
                game.getGameState().getPlayer(1).setMana(TEST_MANA + 1);
              }
              return game;
            },
            null);
    final Thread relayThread = new Thread(relay::run, "relay");
    relayThread.setDaemon(true);
    relayThread.start();
    final long startNanos = System.nanoTime();
    final TestComputer hostPlayer = new TestComputer(host, ticks, ticksPerSecond, 1);
    final TestComputer joinPlayer = new TestComputer(joiner, ticks, ticksPerSecond, 2);
    final Thread hostThread = new Thread(hostPlayer::run, "host");
    final Thread joinThread = new Thread(joinPlayer::run, "join");
    hostThread.start();
    joinThread.start();
    hostThread.join();
    joinThread.join();
    relay.stop();
    final long millis = (System.nanoTime() - startNanos) / NANOS_PER_MILLI;
    final boolean same =
        host.getGame() != null && joiner.getGame() != null && host.getChecksum() == joiner.getChecksum();
    System.out.printf(
        "ticks %d/%d in %d ms (%.1f ticks/s); commands %d/%d; rollbacks %s / %s (count, recomputed, deepest);"
            + " waits %d/%d; round trip %d/%d ms; relay sent %d dropped %d; check sums %s, mismatch %d/%d; end %s/%s%n",
        host.getCurrentTick(),
        joiner.getCurrentTick(),
        millis,
        host.getCurrentTick() * 1000.0 / millis,
        hostPlayer.getCommands(),
        joinPlayer.getCommands(),
        java.util.Arrays.toString(host.getRollbackDebugCounts()),
        java.util.Arrays.toString(joiner.getRollbackDebugCounts()),
        hostPlayer.getWaits(),
        joinPlayer.getWaits(),
        host.getRoundTripMillis(),
        joiner.getRoundTripMillis(),
        relay.getForwarded(),
        relay.getDropped(),
        same ? "SAME" : "DIFFERENT",
        host.getMismatchTick(),
        joiner.getMismatchTick(),
        host.getPhase() + " " + host.getEndReason(),
        joiner.getPhase() + " " + joiner.getEndReason());
    final boolean levelOver = host.getGame().getResult() != null || joiner.getGame().getResult() != null;
    if (levelOver) {
      System.out.println("The level ended before the last tick: the check sums at the end need not be the same.");
    }
    host.close();
    joiner.close();
    final boolean expected = (same || levelOver) && host.getMismatchTick() < 0 && joiner.getMismatchTick() < 0;
    System.exit(expected != desync ? 0 : 1);
  }

  /**
   * One computer: the loop of the window, one picture per millisecond.
   */
  private static final class TestComputer {

    private final NetSession session;
    private final int lastTick;
    private final int ticksPerSecond;
    private final SplittableRandom random;
    private final int[] commandCodes =
        IntStream.concat(
                IntStream.of(Command.RAISE.getCode(), Command.LOWER.getCode()),
                Command.getEffects().stream()
                    .filter(command -> command != Command.ARMAGEDDON)
                    .mapToInt(Command::getCode))
            .toArray();

    private boolean assisted;
    private int commands;
    private int waits;

    TestComputer(NetSession session, int lastTick, int ticksPerSecond, int seed) {
      this.session = session;
      this.lastTick = lastTick;
      this.ticksPerSecond = ticksPerSecond;
      random = new SplittableRandom(seed);
    }

    void run() {
      final long periodNanos = NANOS_PER_SECOND / ticksPerSecond;
      long nextTickNanos = System.nanoTime();
      long finishStartNanos = 0;
      while (session.getPhase() != NetSession.Phase.ENDED) {
        session.update();
        if (session.getPhase() == NetSession.Phase.PLAYING) {
          if (session.getCurrentTick() < lastTick && !isLevelOver()) {
            if (random.nextInt(PICTURES_PER_COMMAND) == 0) {
              session.addLocalCommand(createCommand());
              commands++;
            }
            if (System.nanoTime() >= nextTickNanos) {
              if (session.getTicksAhead(ticksPerSecond) > MOST_TICKS_AHEAD) {
                waits++;
                nextTickNanos += periodNanos / 2;
              } else if (session.advance()) {
                nextTickNanos += periodNanos;
              }
            }
          } else {
            session.applyArrivedCommands();
            if (finishStartNanos == 0) {
              finishStartNanos = System.nanoTime();
            }
            final boolean allKnown = session.getFinalTick() >= session.getCurrentTick() - 1;
            final boolean waitedTooLong =
                System.nanoTime() - finishStartNanos > FINISH_TIMEOUT_MILLIS * NANOS_PER_MILLI;
            if (allKnown || waitedTooLong) {
              final long lingerEnd = System.nanoTime() + LINGER_MILLIS * NANOS_PER_MILLI;
              while (System.nanoTime() < lingerEnd) {
                session.update();
                session.applyArrivedCommands();
                sleepAMillisecond();
              }
              return;
            }
          }
        }
        sleepAMillisecond();
      }
    }

    /**
     * The random commands can end the level before the last tick: no more ticks are computed then.
     */
    private boolean isLevelOver() {
      return session.getGame().getResult() != null;
    }

    private NetCommand createCommand() {
      if (random.nextInt(COMMANDS_PER_CONTROL_SWITCH) == 0) {
        assisted = !assisted;
        return NetCommand.ofControl(assisted ? Control.COMPUTER_ASSIST : Control.HUMAN);
      }
      final int code = commandCodes[random.nextInt(commandCodes.length)];
      int x = random.nextInt(MAP_SIZE);
      final Command command = Command.of(code);
      if (Set.of(Command.EARTHQUAKE, Command.BASALT, Command.WIND).contains(command)) {
        x += MAP_SIZE * random.nextInt(DIRECTIONS); // (as CommandTarget)
      }
      return new NetCommand(code, x, random.nextInt(MAP_SIZE));
    }

    private static void sleepAMillisecond() {
      try {
        Thread.sleep(1);
      } catch (InterruptedException interrupted) {
        Thread.currentThread().interrupt();
      }
    }

    private int getCommands() {
      return commands;
    }

    private int getWaits() {
      return waits;
    }
  }

  /**
   * Passes datagrams between the joining computer and the host, late (latency plus random jitter, so they may also come
   * in another order) or not at all.
   */
  private static final class Relay {

    private final DatagramChannel channel;
    private final InetSocketAddress hostAddress;
    private final int latencyMillis;
    private final int jitterMillis;
    private final int lossPercent;
    private final SplittableRandom random = new SplittableRandom(1);
    private final PriorityQueue<Delayed> waiting = new PriorityQueue<>();
    private final AtomicBoolean running = new AtomicBoolean(true);
    private SocketAddress joinerAddress;
    private int forwarded;
    private int dropped;
    private long sequence;

    /**
     * A datagram on its way: kept until it is due. The sequence number keeps datagrams with the same time in order.
     */
    private record Delayed(long dueNanos, long sequence, byte[] bytes, SocketAddress target)
        implements Comparable<Delayed> {
      @Override
      public int compareTo(Delayed other) {
        return dueNanos != other.dueNanos
            ? Long.compare(dueNanos, other.dueNanos)
            : Long.compare(sequence, other.sequence);
      }
    }

    Relay(int hostPort, int latencyMillis, int jitterMillis, int lossPercent) throws IOException {
      channel = DatagramChannel.open();
      channel.configureBlocking(false);
      channel.bind(new InetSocketAddress("127.0.0.1", 0));
      hostAddress = new InetSocketAddress("127.0.0.1", hostPort);
      this.latencyMillis = latencyMillis;
      this.jitterMillis = jitterMillis;
      this.lossPercent = lossPercent;
    }

    private int getPort() {
      try {
        return ((InetSocketAddress) channel.getLocalAddress()).getPort();
      } catch (IOException failure) {
        throw new java.io.UncheckedIOException(failure);
      }
    }

    void stop() {
      running.set(false);
    }

    void run() {
      final ByteBuffer buffer = ByteBuffer.allocate(RELAY_BUFFER_SIZE);
      try {
        while (running.get()) {
          buffer.clear();
          final SocketAddress sender = channel.receive(buffer);
          if (sender != null) {
            buffer.flip();
            final byte[] bytes = new byte[buffer.remaining()];
            buffer.get(bytes);
            final boolean fromHost = sender.equals(hostAddress);
            if (!fromHost) {
              joinerAddress = sender;
            }
            final SocketAddress target = fromHost ? joinerAddress : hostAddress;
            if (target != null && random.nextInt(PERCENT) >= lossPercent) {
              final long delayMillis = latencyMillis + (jitterMillis > 0 ? random.nextInt(jitterMillis + 1) : 0);
              waiting.add(new Delayed(System.nanoTime() + delayMillis * NANOS_PER_MILLI, sequence++, bytes, target));
            } else {
              dropped++;
            }
            continue;
          }
          while (!waiting.isEmpty() && waiting.peek().dueNanos() <= System.nanoTime()) {
            final Delayed due = waiting.poll();
            channel.send(ByteBuffer.wrap(due.bytes()), due.target());
            forwarded++;
          }
          Thread.sleep(0, RELAY_PAUSE_NANOS);
        }
      } catch (IOException | InterruptedException failure) {
        running.set(false);
      }
    }

    private int getForwarded() {
      return forwarded;
    }

    private int getDropped() {
      return dropped;
    }
  }
}
