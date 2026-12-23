package pop2.logic;

import java.nio.file.Path;

/**
 * Puts a game together: gives every part of the game logic its memory and tables and connects them. The only place that
 * knows how the parts belong together; the program, the tests and the two-player game all start here.
 */
public final class GameSetup {

  private GameSetup() {
  }

  /**
   * The game with the data segment of a save game; computerDeity: computer deities act.
   */
  public static Game build(Path gameDir, byte[] saveGame, boolean computerDeity) {
    final byte[] segment = new byte[GameState.SEGMENT_SIZE];
    System.arraycopy(saveGame, 0, segment, 0, Math.min(saveGame.length, segment.length));

    final GameState gameState = new GameState(segment);
    final GameTables gameTables = new GameTables(gameDir, 0);
    final WalkerTables walkerTables = new WalkerTables(gameTables, gameDir);
    final World world = new World(gameState, World.findShapeTable(gameTables.getExe()));
    final ObjectSimulation objectSimulation = new ObjectSimulation(gameTables, walkerTables, gameState);

    return new Game(
        world, objectSimulation, new EffectTables(gameTables), new ProcessTables(gameTables), computerDeity);
  }
}
