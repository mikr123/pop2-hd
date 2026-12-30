package pop2.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import pop2.logic.Game;
import pop2.logic.GameKind;
import pop2.logic.LevelBuilder;

/**
 * Builds the levels of the conquest and the custom games, and knows which one is played.
 */
final class Levels {

  private final Game game;
  private final Path conquestFile;
  private byte[] conquest;
  private int number;
  private boolean custom;

  /**
   * The game came from a save game given at program start.
   */
  private boolean fromSave;

  Levels(Game game, Path gameDir) {
    this.game = game;
    conquestFile = gameDir.resolve("DATA").resolve("CONQUEST.DAT");
    followGame();
  }

  /**
   * Another game was loaded: its level is played now.
   */
  void followGame() {
    number = game.getGameState().getLevel().getNumber();
    custom = game.getGameState().getLevel().isKind(GameKind.CUSTOM);
  }

  /**
   * The conquest from the level on that the game state names.
   */
  void startConquest() throws IOException {
    fromSave = false;
    custom = false;
    buildConquest(game.getGameState().getLevel().getNumber());
  }

  /**
   * A level of the conquest; the deities keep their experience.
   */
  void buildConquest(int level) throws IOException {
    number = level;
    game.setResult(null);
    game.clearQueues();
    new LevelBuilder(game).buildConquest(loadConquest(), level, 1);
  }

  void startCustom(int deity) throws IOException {
    markCustom();
    game.setResult(null);
    rebuildCustom(deity);
  }

  /**
   * The level comes from elsewhere, but it is no level of the conquest.
   */
  void markCustom() {
    custom = true;
  }

  void rebuildCustom(int deity) throws IOException {
    game.clearQueues();
    new LevelBuilder(game).buildCustom(loadConquest(), deity);
  }

  private byte[] loadConquest() throws IOException {
    if (conquest == null) {
      conquest = Files.readAllBytes(conquestFile);
    }
    return conquest;
  }

  boolean isCustom() {
    return custom;
  }

  int getNumber() {
    return number;
  }

  boolean isFromSave() {
    return fromSave;
  }

  void setFromSave(boolean fromSave) {
    this.fromSave = fromSave;
  }
}
