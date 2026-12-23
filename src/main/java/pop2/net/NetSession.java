package pop2.net;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.StandardProtocolFamily;
import java.nio.ByteBuffer;
import java.nio.channels.DatagramChannel;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import java.util.function.IntConsumer;
import pop2.logic.Fixes;
import pop2.logic.Game;

/**
 * A two-player game over UDP, seen from one computer: connecting (the hosting computer waits, the joining one asks and
 * receives the SessionSetup in parts), then exchanging the commands of both deities while RollbackSession computes the
 * game. Nothing runs in the background: the caller calls update() and advance() from its own loop (e.g. once per
 * picture); update() never blocks.
 *
 * <p>Every Inputs message repeats all own commands the other computer has not confirmed yet, so a lost datagram costs
 * nothing but a little delay.
 */
public final class NetSession implements AutoCloseable {

  /**
   * How far the two-player game has come, from waiting for the other computer to the end.
   */
  public enum Phase {

    /**
     * Hosting: waiting for the other computer.
     */
    WAITING_FOR_PLAYER,
    /**
     * Joining: asking, then receiving the setup.
     */
    CONNECTING,
    /**
     * The game runs.
     */
    PLAYING,
    /**
     * Over: see getEndReason().
     */
    ENDED
  }

  /**
   * Why the two-player game ended; the interface shows the message for it.
   */
  public enum EndReason {

    NONE,
    /**
     * The other computer said goodbye.
     */
    OTHER_LEFT,
    /**
     * Nothing came from the other computer for TIMEOUT_MILLIS.
     */
    TIMED_OUT,
    /**
     * The other computer runs another version of the program.
     */
    OTHER_VERSION,
    /**
     * This computer left (close()).
     */
    CLOSED
  }

  /**
   * The UDP port proposed (both computers must use the same).
   */
  public static final int DEFAULT_PORT = 23_232;

  /**
   * Default number of ticks between entering a command and its tick.
   */
  public static final int DEFAULT_INPUT_DELAY = 2;

  /**
   * Default most ticks computed ahead of the last tick with all commands.
   */
  private static final int DEFAULT_MAX_ROLLBACK = 10;

  private static final long TIMEOUT_MILLIS = 5_000;
  private static final long HELLO_EVERY_MILLIS = 250;
  private static final long SETUP_EVERY_MILLIS = 40;
  private static final long INPUTS_EVERY_MILLIS = 8;

  /**
   * Setup parts sent at once (before waiting for SetupReceived).
   */
  private static final int SETUP_WINDOW = 16;

  /**
   * Room in a datagram for the commands (the rest of an Inputs message is smaller than the difference).
   */
  private static final int COMMAND_ROOM = NetMessage.MAX_SIZE - 100;

  private static final int BYTES_PER_COMMAND = 3;
  private static final long NANOS_PER_MILLI = 1_000_000L;
  private static final double MILLIS_PER_SECOND = 1000.0;

  private final DatagramChannel channel;
  private final boolean hosting;
  private final ByteBuffer receiveBuffer = ByteBuffer.allocate(NetMessage.MAX_SIZE);
  private final long startNanos = System.nanoTime();

  /**
   * Joining: builds this computer's game from the received setup (sets the corrections first).
   */
  private final Function<SessionSetup, Game> gameFactory;

  private final IntConsumer newTickListener;

  /**
   * Hosting: makes the setup from the joining player's deity profile.
   */
  private Function<byte[], SessionSetup> setupForJoiner;

  /**
   * Joining: this computer's deity profile (sent with Hello).
   */
  private byte[] ownProfile = new byte[0];

  private SocketAddress otherAddress;
  private Phase phase;
  private EndReason endReason = EndReason.NONE;
  private RollbackSession rollback;
  private Game game;

  /**
   * Hosting: the encoded setup, in parts; joining: the parts received so far.
   */
  private byte[][] setupParts;

  private int setupPartsConfirmed;
  private long lastSendMillis = -1;
  private long lastReceiveMillis;
  private int lastReceivedSentMillis;
  private long lastReceivedAtMillis;
  private int remoteCurrentTick = -1;
  private long remoteCurrentTickAtMillis;
  private long roundTripMillis = -1;

  private NetSession(
      DatagramChannel channel, boolean hosting, Function<SessionSetup, Game> gameFactory, IntConsumer newTickListener) {
    this.channel = channel;
    this.hosting = hosting;
    this.gameFactory = gameFactory;
    this.newTickListener = newTickListener;
    lastReceiveMillis = getMillis();
  }

  /**
   * Hosts a game on the UDP port (0: any free port, see getLocalPort()) with this computer's game. When the other
   * computer asks, setupForJoiner makes the setup from its deity's profile (looks, experience, points).
   */
  public static NetSession host(
      int port, Game game, Function<byte[], SessionSetup> setupForJoiner, IntConsumer newTickListener) {
    final NetSession session = new NetSession(open(new InetSocketAddress(port)), true, null, newTickListener);
    session.game = game;
    session.setupForJoiner = setupForJoiner;
    session.phase = Phase.WAITING_FOR_PLAYER;
    return session;
  }

  /**
   * Hosting: the setup for the joining computer, in parts, and this computer's rollback session.
   */
  private void prepareSetup(SessionSetup setup) {
    final byte[] encoded = setup.encode();
    final int partCount = (encoded.length + NetMessage.SETUP_PART_SIZE - 1) / NetMessage.SETUP_PART_SIZE;
    setupParts = new byte[partCount][];
    for (int part = 0; part < partCount; part++) {
      final int from = part * NetMessage.SETUP_PART_SIZE;
      setupParts[part] = Arrays.copyOfRange(encoded, from, Math.min(encoded.length, from + NetMessage.SETUP_PART_SIZE));
    }
    rollback = new RollbackSession(game, setup.hostDeity(), setup.inputDelay(), DEFAULT_MAX_ROLLBACK, this::onNewTick);
  }

  /**
   * Joins the game hosted at the address with this computer's deity profile; gameFactory builds this computer's game
   * once the setup has arrived.
   */
  public static NetSession join(
      InetSocketAddress hostAddress,
      byte[] profile,
      Function<SessionSetup, Game> gameFactory,
      IntConsumer newTickListener) {
    final NetSession session = new NetSession(open(new InetSocketAddress(0)), false, gameFactory, newTickListener);
    session.otherAddress = hostAddress;
    session.ownProfile = profile.clone();
    session.phase = Phase.CONNECTING;
    return session;
  }

  private static DatagramChannel open(InetSocketAddress localAddress) {
    try {
      final DatagramChannel channel = DatagramChannel.open(StandardProtocolFamily.INET);
      channel.configureBlocking(false);
      channel.bind(localAddress);
      return channel;
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
  }

  /**
   * Receives everything that has arrived and sends what is due. Call often (at least once per picture).
   */
  public void update() {
    if (phase == Phase.ENDED) {
      return;
    }
    receiveAll();
    if (phase != Phase.ENDED && getMillis() - lastReceiveMillis > TIMEOUT_MILLIS && phase != Phase.WAITING_FOR_PLAYER) {
      end(EndReason.TIMED_OUT);
      return;
    }
    sendDue();
  }

  /**
   * Computes the next tick if the game may (see RollbackSession.advance); false while not playing.
   */
  public boolean advance() {
    if (phase != Phase.PLAYING) {
      return false;
    }
    final boolean computed = rollback.advance();
    sendDue();
    return computed;
  }

  /**
   * Goes back and computes again if commands arrived for ticks already computed (advance() does this too; useful while
   * the game waits or has stopped).
   */
  public void applyArrivedCommands() {
    if (phase == Phase.PLAYING) {
      rollback.rollBackIfNeeded();
    }
  }

  /**
   * May the next tick be computed now (playing, not too far ahead of the other computer, level not over)?
   */
  public boolean isTickAllowed() {
    return phase == Phase.PLAYING && rollback.isTickAllowed();
  }

  /**
   * A command of this computer's deity.
   */
  public void addLocalCommand(NetCommand command) {
    if (phase == Phase.PLAYING) {
      rollback.addLocalCommand(command);
    }
  }

  /**
   * How many ticks this computer is ahead of the other (negative: behind), estimated from the last message and half the
   * round trip. A computer more than one tick ahead should wait a little.
   */
  public double getTicksAhead(double ticksPerSecond) {
    if (rollback == null || remoteCurrentTick < 0) {
      return 0;
    }
    final double sinceMillis = getMillis() - remoteCurrentTickAtMillis + Math.max(0, roundTripMillis) / 2.0;
    final double remoteNow = remoteCurrentTick + sinceMillis * ticksPerSecond / MILLIS_PER_SECOND;
    return rollback.getCurrentTick() - remoteNow;
  }

  private void onNewTick(int tick) {
    if (newTickListener != null) {
      newTickListener.accept(tick);
    }
  }

  private void receiveAll() {
    while (true) {
      receiveBuffer.clear();
      final SocketAddress sender;
      try {
        sender = channel.receive(receiveBuffer);
      } catch (IOException failure) {
        return; // (e.g. "port unreachable" from the last datagram: the other computer is not there yet)
      }
      if (sender == null) {
        return;
      }
      receiveBuffer.flip();
      final NetMessage message = NetMessage.decode(receiveBuffer);
      if (message == null) {
        continue;
      }
      if (otherAddress == null && hosting && message instanceof NetMessage.Hello) {
        otherAddress = sender;
      }
      if (sender.equals(otherAddress)) {
        lastReceiveMillis = getMillis();
        handle(message);
      }
    }
  }

  private void handle(NetMessage message) {
    switch (message) {
      case NetMessage.Hello hello -> {
        if (hello.version() != SessionSetup.FORMAT_VERSION) {
          end(EndReason.OTHER_VERSION);
        } else if (hosting && setupParts == null) {
          prepareSetup(setupForJoiner.apply(hello.profile()));
        }
      }
      case NetMessage.SetupPart part -> receiveSetupPart(part);
      case NetMessage.SetupReceived received -> {
        setupPartsConfirmed = Math.max(setupPartsConfirmed, received.partsInOrder());
        if (hosting
            && setupParts != null
            && setupPartsConfirmed >= setupParts.length
            && phase == Phase.WAITING_FOR_PLAYER) {
          phase = Phase.PLAYING;
        }
      }
      case NetMessage.Inputs inputs -> receiveInputs(inputs);
      case NetMessage.Goodbye goodbye -> end(EndReason.OTHER_LEFT);
    }
  }

  private void receiveSetupPart(NetMessage.SetupPart part) {
    if (hosting || phase != Phase.CONNECTING || part.partCount() == 0) {
      return;
    }
    if (setupParts == null) {
      setupParts = new byte[part.partCount()][];
    }
    if (part.partIndex() < setupParts.length) {
      setupParts[part.partIndex()] = part.bytes();
    }
    while (setupPartsConfirmed < setupParts.length && setupParts[setupPartsConfirmed] != null) {
      setupPartsConfirmed++;
    }
    send(new NetMessage.SetupReceived(setupPartsConfirmed));
    if (setupPartsConfirmed == setupParts.length) {
      final SessionSetup setup = SessionSetup.decode(joinParts());
      Fixes.setActive(setup.fixes());
      game = gameFactory.apply(setup);
      rollback =
          new RollbackSession(game, setup.getJoinerDeity(), setup.inputDelay(), DEFAULT_MAX_ROLLBACK, this::onNewTick);
      phase = Phase.PLAYING;
    }
  }

  private byte[] joinParts() {
    final int length = Arrays.stream(setupParts).mapToInt(part -> part.length).sum();
    final byte[] joined = new byte[length];
    int at = 0;
    for (final byte[] part : setupParts) {
      System.arraycopy(part, 0, joined, at, part.length);
      at += part.length;
    }
    return joined;
  }

  private void receiveInputs(NetMessage.Inputs inputs) {
    if (hosting && phase == Phase.WAITING_FOR_PLAYER && rollback != null) {
      phase = Phase.PLAYING; // (its SetupReceived was lost, but it plays: it has the setup)
    }
    if (phase != Phase.PLAYING) {
      return;
    }
    for (int index = 0; index < inputs.commandsPerTick().size(); index++) {
      rollback.receiveRemoteCommands(inputs.firstTick() + index, inputs.commandsPerTick().get(index));
    }
    rollback.setLocalAcknowledgedUpTo(inputs.receivedUpTo());
    rollback.receiveRemoteChecksum(inputs.checksumTick(), inputs.checksum());
    if (inputs.currentTick() > remoteCurrentTick) {
      remoteCurrentTick = inputs.currentTick();
      remoteCurrentTickAtMillis = getMillis();
    }
    lastReceivedSentMillis = inputs.sentMillis();
    lastReceivedAtMillis = getMillis();
    if (inputs.echoedMillis() != 0) {
      final long roundTrip = (int) getMillis() - inputs.echoedMillis() - inputs.echoDelayMillis();
      if (roundTrip >= 0) {
        roundTripMillis = roundTripMillis < 0 ? roundTrip : (roundTripMillis * 7 + roundTrip) / 8;
      }
    }
  }

  private void sendDue() {
    final long now = getMillis();
    switch (phase) {
      case CONNECTING -> {
        if (setupParts == null && (lastSendMillis < 0 || now - lastSendMillis >= HELLO_EVERY_MILLIS)) {
          send(new NetMessage.Hello(SessionSetup.FORMAT_VERSION, ownProfile));
          lastSendMillis = now;
        }
      }
      case WAITING_FOR_PLAYER -> {
        if (setupParts != null && now - lastSendMillis >= SETUP_EVERY_MILLIS) {
          final int end = Math.min(setupParts.length, setupPartsConfirmed + SETUP_WINDOW);
          for (int part = setupPartsConfirmed; part < end; part++) {
            send(new NetMessage.SetupPart(part, setupParts.length, setupParts[part]));
          }
          lastSendMillis = now;
        }
      }
      case PLAYING -> {
        if (now - lastSendMillis >= INPUTS_EVERY_MILLIS) {
          send(createInputs(now));
          lastSendMillis = now;
        }
      }
      case ENDED -> {
        // nothing
      }
    }
  }

  private NetMessage.Inputs createInputs(long now) {
    final int firstTick = rollback.getLocalAcknowledgedUpTo() + 1;
    final List<List<NetCommand>> commandsPerTick = new ArrayList<>();
    int room = COMMAND_ROOM;
    for (int tick = firstTick;
        tick <= rollback.getLocalFinalTick() && commandsPerTick.size() < NetMessage.MAX_TICKS_PER_MESSAGE;
        tick++) {
      final List<NetCommand> commands = rollback.getLocalCommands(tick);
      room -= 1 + BYTES_PER_COMMAND * commands.size();
      if (room < 0) {
        break;
      }
      commandsPerTick.add(commands);
    }
    return new NetMessage.Inputs(
        rollback.getCurrentTick(),
        rollback.getRemoteKnownUpTo(),
        firstTick,
        commandsPerTick,
        rollback.getLastChecksumTick(),
        rollback.getLastChecksum(),
        (int) now,
        lastReceivedSentMillis,
        lastReceivedSentMillis == 0 ? 0 : (int) (now - lastReceivedAtMillis));
  }

  private void send(NetMessage message) {
    if (otherAddress == null) {
      return;
    }
    try {
      channel.send(NetMessage.encode(message), otherAddress);
    } catch (IOException failure) {
      // (a full send buffer or an unreachable address: the next message repeats everything)
    }
  }

  private void end(EndReason reason) {
    phase = Phase.ENDED;
    endReason = reason;
  }

  /**
   * Milliseconds since the session started (never 0 after the first millisecond, 0 means "none" in echoes).
   */
  private long getMillis() {
    return (System.nanoTime() - startNanos) / NANOS_PER_MILLI + 1;
  }

  /**
   * Says goodbye and closes the socket.
   */
  @Override
  public void close() {
    if (phase != Phase.ENDED) {
      send(new NetMessage.Goodbye());
      end(EndReason.CLOSED);
    }
    try {
      channel.close();
    } catch (IOException failure) {
      // (closing anyway)
    }
  }

  public Phase getPhase() {
    return phase;
  }

  public EndReason getEndReason() {
    return endReason;
  }

  /**
   * This computer's game (null while joining, until the setup has arrived).
   */
  public Game getGame() {
    return game;
  }

  public int getLocalPort() {
    try {
      return ((InetSocketAddress) channel.getLocalAddress()).getPort();
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
  }

  public int getCurrentTick() {
    return rollback == null ? 0 : rollback.getCurrentTick();
  }

  /**
   * Up to this tick both deities' commands are known.
   */
  public int getFinalTick() {
    return rollback == null ? -1 : Math.min(rollback.getRemoteKnownUpTo(), rollback.getCurrentTick() - 1);
  }

  /**
   * This computer's deity (0 while joining, until the setup has arrived).
   */
  public int getLocalDeity() {
    return rollback == null ? 0 : rollback.getLocalDeity();
  }

  /**
   * (debugging aid) This computer's state after the tick whose check sums differ (null: none).
   */
  public pop2.logic.GameSnapshot getMismatchSnapshotDebug() {
    return rollback == null ? null : rollback.getMismatchSnapshotDebug();
  }

  /**
   * (debugging aid) This computer's state after a recently checked tick (null: not kept).
   */
  public pop2.logic.GameSnapshot getCheckedSnapshotDebug(int tick) {
    return rollback == null ? null : rollback.getCheckedSnapshotDebug(tick);
  }

  /**
   * How often the game went back so far.
   */
  public int getRollbacks() {
    return rollback == null ? 0 : rollback.getRollbacks();
  }

  /**
   * The last tick with all commands whose check sum is known (-1: none), and that check sum.
   */
  public int getLastChecksumTick() {
    return rollback == null ? -1 : rollback.getLastChecksumTick();
  }

  public int getLastChecksum() {
    return rollback == null ? 0 : rollback.getLastChecksum();
  }

  public long getRoundTripMillis() {
    return roundTripMillis;
  }

  /**
   * The first tick whose check sums differ between the computers (-1: none).
   */
  public int getMismatchTick() {
    return rollback == null ? -1 : rollback.getMismatchTick();
  }

  /**
   * Debugging aid: rollbacks, recomputed ticks, deepest rollback.
   */
  public int[] getRollbackDebugCounts() {
    return rollback == null
        ? new int[3]
        : new int[] {rollback.getRollbacks(), rollback.getRecomputedTicks(), rollback.getDeepestRollback()};
  }

  /**
   * The shared check sum of the game now.
   */
  public int getChecksum() {
    return game.takeSnapshot().getSharedChecksum();
  }
}
