package pop2.ui;

import java.io.IOException;
import java.nio.file.Path;

/**
 * What the requester pages (FilesPage, FixesPage, CheatsPage, OptionsPage, DeityPage, BattlePage) ask of the program
 * around them (the role App plays for them).
 */
interface PageHost {

  /**
   * The note under the screen (empty: none).
   */
  void setNote(String text);

  /**
   * (125C:2BE3) DISK ERROR for a failed file access: shown until OK or Esc.
   */
  void showDiskError(IOException failure, Path path);

  /**
   * Another screen.
   */
  void showScreen(ScreenMode mode);

  /**
   * The window TWO PLAYER GAME.
   */
  void openNetworkPage();

  /**
   * Two-player game: who plays this computer's deity (COMPUTER ASSIST on or off), sent to both computers.
   */
  void requestNetworkControl(pop2.logic.Control control);

  /**
   * The game requester (or a requester opened from it) closes: back to the game, or to the menu.
   */
  void closeGameRequester();

  /**
   * A game loaded from the menu: the game screen starts.
   */
  void beginPlay();

  /**
   * A save game into the running program.
   */
  void loadGameData(byte[] data);

  /**
   * All sounds off.
   */
  void stopSounds();

  /**
   * POPSAVE/PROTO.CFG written anew.
   */
  void saveSettings();

  /**
   * The switch HIGH RES changed: the surfaces are drawn with or without the hi-res pictures from now on.
   */
  void applyHighResSetting();

  /**
   * (CHEATS) GAME OPTIONS for this deity with the rules open, also in a conquest; OK leads back to CHEATS.
   */
  void openRules(int deity);

  /**
   * (01BA:52C7) The next world type: pictures and land rules follow.
   */
  void nextWorldType();

  /**
   * The program's ticks per second (PC SPEED).
   */
  int getTicksPerSecond();

  /**
   * PC SPEED changed: the ticks per second, kept in PROTO.CFG.
   */
  void setTicksPerSecond(int value);

  /**
   * Back to the game screen; it runs again when it ran before (and the level is not over).
   */
  void returnToGame(boolean wasRunning);

  /**
   * The conquest level shown or being played.
   */
  int getLevel();

  /**
   * A world name typed on the battle screen: that world's level begins (an empty name: level 0); false when there is no
   * such world.
   */
  boolean enterWorld(String name) throws IOException;

  /**
   * RESTART MAP: the level again from its seed.
   */
  void restartMap() throws IOException;

  /**
   * QUIT MAP: back to the main menu.
   */
  void quitMap();

  /**
   * GAME OPTIONS opened from the given screen (OK returns there).
   */
  void openOptions(ScreenMode from);

  /**
   * FULL SCREEN on or off (0xB33C 0x18 / 8).
   */
  void setFullScreen(boolean on);

  /**
   * The deity screen; back: the screen CONTINUE returns to.
   */
  void openDeity(ScreenMode back);

  /**
   * CONQUEST GAME: the battle screen of the next conquest level.
   */
  void startConquest() throws IOException;

  /**
   * CUSTOM GAME: a new custom game.
   */
  void startCustom() throws IOException;
}
