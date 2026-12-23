package pop2.ui;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import pop2.logic.Control;
import pop2.logic.Fixes;
import pop2.logic.Game;
import pop2.logic.GameKind;
import pop2.logic.GameObject;
import pop2.logic.GameSnapshot;
import pop2.logic.GameState;
import pop2.net.NetCommand;
import pop2.net.NetSession;
import pop2.net.SessionSetup;
import pop2.text.Text;

/**
 * A two-player game over the network as the program runs it: the session, the commands of the interface into it, the
 * ticks it allows (kept in step with the other computer), and the end: when the other computer leaves, stops answering
 * or the two games differ, this computer plays on alone against the computer (as the original after LANDSCAPES ARE
 * INCOMPATIBLE).
 */
final class NetworkGame {

  /**
   * More than this many ticks ahead of the other computer: wait.
   */
  private static final double MOST_TICKS_AHEAD = 1.0;

  /**
   * At most so many ticks per picture (as the game alone: a slow computer slows the game down).
   */
  private static final double MOST_TICKS_DUE = 4.0;

  /**
   * The close-up's corner lies so many cells before the leader (as LevelBuilder places the view).
   */
  private static final int VIEW_TO_LEADER = 4;

  /**
   * The console gets the check sum every this many ticks.
   */
  private static final int CHECKSUM_LOG_EVERY = 256;

  /**
   * (debugging aid) -Dpop2.debugNetDumpUpToTick=N: both computers write their state after every checked tick up to N.
   */
  private static final int DUMP_UP_TO_TICK_DEBUG = Integer.getInteger("pop2.debugNetDumpUpToTick", -1);

  private static final int CHECKSUM_EVERY = 16;

  private final NetworkGameHost app;
  private final NetSession session;
  private final boolean hosting;
  private final String address;
  private boolean started;
  private double ticksDue;
  private int rollbacksSeen;
  private int loggedChecksumTick;
  private int dumpedTickDebug;

  private NetworkGame(NetworkGameHost app, NetSession session, boolean hosting, String address) {
    this.app = app;
    this.session = session;
    this.hosting = hosting;
    this.address = address;
  }

  /**
   * The level just built becomes a two-player game: both deities human, game kind TWO PLAYER.
   */
  static void makeTwoPlayerLevel(GameState gameState) {
    gameState.getPlayer(1).setControl(Control.HUMAN);
    gameState.getPlayer(2).setControl(Control.HUMAN);
    gameState.getLevel().setKind(GameKind.TWO_PLAYER);
  }

  /**
   * This computer's deity profile (looks, experience, points: the deity screen keeps it in record 1) goes to the record
   * of the deity it will play in a two-player game.
   */
  static void moveOwnProfileTo(GameState gameState, int deity) {
    if (deity != 1) {
      final byte[] own = gameState.getPlayer(1).getProfile();
      gameState.getPlayer(1).setProfile(gameState.getPlayer(deity).getProfile());
      gameState.getPlayer(deity).setProfile(own);
    }
  }

  /**
   * Offers the game (built already, see makeTwoPlayerLevel) on the UDP port; this computer plays the deity. The other
   * player's deity gets the profile that comes with its request.
   */
  static NetworkGame host(NetworkGameHost app, int port, int deity) {
    final Game game = app.getGame();
    final NetSession session =
        NetSession.host(
            port,
            game,
            joinerProfile -> {
              game.getGameState().getPlayer(3 - deity).setProfile(joinerProfile);
              return new SessionSetup(
                  deity, NetSession.DEFAULT_INPUT_DELAY, Fixes.getActiveNumbers(), game.takeSnapshot());
            },
            null);
    return new NetworkGame(app, session, true, ":" + session.getLocalPort());
  }

  /**
   * Joins the game offered at the address with this computer's deity profile; the game of this computer is replaced by
   * the one received, the view goes to the own deity's leader.
   */
  static NetworkGame join(NetworkGameHost app, InetSocketAddress hostAddress) {
    final Game game = app.getGame();
    final NetSession session =
        NetSession.join(
            hostAddress,
            game.getGameState().getPlayer(1).getProfile(),
            setup -> {
              game.restoreSnapshot(setup.snapshot());
              final int deity = 3 - setup.hostDeity();
              final GameState gameState = game.getGameState();
              gameState.getScreen().setHumanDeity(deity);
              final GameObject leader = gameState.getPlayer(deity).getLeader();
              if (leader.isExisting()) {
                gameState.getScreen().setView(leader.getCellX() - VIEW_TO_LEADER, leader.getCellY() - VIEW_TO_LEADER);
              }
              return game;
            },
            null);
    return new NetworkGame(app, session, false, hostAddress.getHostString() + ":" + hostAddress.getPort());
  }

  /**
   * One picture: network, start, ticks, end.
   */
  void frame(double frameSeconds) {
    session.update();
    switch (session.getPhase()) {
      case WAITING_FOR_PLAYER, CONNECTING -> app.getScreen().setMessage(getStatusText());
      case ENDED -> end(Text.get("net.end." + session.getEndReason().name()), session.getEndReason().name());
      case PLAYING -> play(frameSeconds);
    }
  }

  /**
   * What the connection is doing, for the window TWO PLAYER GAME (in the game's letters).
   */
  String getStatusText() {
    return switch (session.getPhase()) {
      case WAITING_FOR_PLAYER -> Text.format("net.page.waiting", address);
      case CONNECTING -> Text.format("net.page.connecting", address);
      case PLAYING -> Text.get("net.page.playing");
      case ENDED -> "";
    };
  }

  private void play(double frameSeconds) {
    if (!started) {
      start();
    }
    if (session.getMismatchTick() >= 0) {
      writeMismatchDebug();
      end(Text.format("net.mismatch", session.getMismatchTick()), "MISMATCH");
      return;
    }
    session.applyArrivedCommands();
    redrawAfterRollback();
    final GameScreen screen = app.getScreen();
    final double ticksPerSecond = screen.getTickRate(app.getTicksPerSecond());
    ticksDue = Math.min(ticksDue + ticksPerSecond * frameSeconds, MOST_TICKS_DUE);
    while (ticksDue >= 1.0 && session.getTicksAhead(ticksPerSecond) <= MOST_TICKS_AHEAD && session.isTickAllowed()) {
      app.takeSmoothSnapshot();
      app.step();
      ticksDue -= 1.0;
      redrawAfterRollback();
      if (app.getGame().getResult() != null) {
        leave(); // (the level is over on both computers in the same tick)
        return;
      }
    }
    app.setSmoothAlpha(Math.min(1.0, ticksDue));
    logChecksum();
    while (dumpedTickDebug + CHECKSUM_EVERY <= DUMP_UP_TO_TICK_DEBUG
        && session.getCheckedSnapshotDebug(dumpedTickDebug + CHECKSUM_EVERY) != null) {
      dumpedTickDebug += CHECKSUM_EVERY;
      writeSnapshotDebug(session.getCheckedSnapshotDebug(dumpedTickDebug), dumpedTickDebug);
    }
  }

  /**
   * Writes every few hundred ticks the check sum to the console (for comparing the two computers' logs).
   */
  private void logChecksum() {
    final int tick = session.getLastChecksumTick();
    if (tick / CHECKSUM_LOG_EVERY != loggedChecksumTick / CHECKSUM_LOG_EVERY) {
      loggedChecksumTick = tick;
      System.out.println(
          Text.format(
              "net.log.checksum",
              tick,
              session.getLastChecksum(),
              session.getRollbacks(),
              session.getRoundTripMillis()));
    }
  }

  private void start() {
    started = true;
    final Game game = app.getGame();
    final int localDeity = session.getLocalDeity();
    game.setCommandSink(
        (owner, command, x, y) -> {
          if (owner == localDeity) {
            session.addLocalCommand(new NetCommand(command.getCode(), x, y));
          }
        });
    app.getScreen().setTickRunner(session::advance);
    game.setMouse(() -> 0); // (the computer's help reads the mouse: the same value on both computers)
    if (!hosting) {
      app.prepareReceivedLevel();
    }
    app.beginPlay();
    app.getScreen().setMessage(Text.format("net.started", localDeity));
    System.out.println(Text.format("net.started", localDeity));
  }

  /**
   * (debugging aid) Writes this computer's state after the tick whose check sums differ to POPSAVE, to compare it with
   * the other computer's file.
   */
  private void writeMismatchDebug() {
    final GameSnapshot snapshot = session.getMismatchSnapshotDebug();
    if (snapshot != null) {
      writeSnapshotDebug(snapshot, session.getMismatchTick());
    }
  }

  private void writeSnapshotDebug(GameSnapshot snapshot, int tick) {
    final Path file =
        app.getScreen()
            .getGameDir()
            .resolve("POPSAVE")
            .resolve("NETDIFF_" + session.getLocalDeity() + "_" + tick + ".BIN");
    try {
      Files.write(file, snapshot.memory());
      System.out.println(file);
    } catch (IOException failure) {
      System.out.println(failure);
    }
  }

  /**
   * Who plays this computer's deity (COMPUTER ASSIST on or off): a command for both computers.
   */
  void requestControl(Control control) {
    session.addLocalCommand(NetCommand.ofControl(control));
  }

  /**
   * After going back the land may look different anywhere: drawn anew.
   */
  private void redrawAfterRollback() {
    if (session.getRollbacks() != rollbacksSeen) {
      rollbacksSeen = session.getRollbacks();
      app.getScreen().redrawMap();
    }
  }

  /**
   * Leaves the game (quit, level over): the other computer is told; this computer's game stays as it is.
   */
  void leave() {
    session.close();
    final Game game = app.getGame();
    game.setCommandSink(null);
    app.getScreen().setTickRunner(null);
    app.endNetworkGame();
  }

  /**
   * The other computer is gone or the games differ: this computer plays on alone, the other deity becomes the computer.
   * Before the game had begun the window TWO PLAYER GAME shows why it did not.
   */
  private void end(String message, String reason) {
    final int localDeity = session.getLocalDeity();
    leave();
    System.out.println(message);
    if (!started) {
      app.showNetworkFailure(Text.get("net.page.end." + reason));
      return;
    }
    final GameState gameState = app.getGame().getGameState();
    gameState.getPlayer(3 - localDeity).setControl(Control.COMPUTER);
    gameState.getLevel().setKind(GameKind.CUSTOM);
    app.getScreen().setMessage(message);
    app.showNetworkMessage(Text.get("net.message." + reason)); // (like LANDSCAPES ARE INCOMPATIBLE, with OK)
  }
}
