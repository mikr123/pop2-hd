package pop2.fx;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import javafx.application.Application;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import pop2.install.OriginalFiles;
import pop2.ui.App;

/**
 * The program as JavaFX starts and ends it: the window of the game (GameWindow) around pop2.ui.App, and before the
 * first game the window that installs the original's files.
 *
 * <p>Keys of the window: Alt + Enter full screen, Space pause, numeric pad + / - the PC speed, F11 deity screen, F12
 * GAME OPTIONS; Esc on the screens closes them (in the main menu it ends the program).
 *
 * <p>usage: Pop2App [--game-dir DIR] [SAVE.GAM | --level N] [--menu] [--colosseum] [--original] [--no-system-pointer]
 * [--no-smooth] [--no-3d] [--no-bloom] [--no-tooltips] [--fix N,N|all] [--nofix N,N] [--all-fixes] [--nosound]
 * [--sound-one-channel] [--highres-sound DIR] [--no-highres-sound] [--soundlog] [--highres DIR] [--no-highres]
 */
public final class Pop2App extends Application {

  /**
   * The sizes the window's picture was drawn in (points): the system takes the nearest for title bar and task bar.
   */
  private static final int[] ICON_SIZES = {16, 24, 32, 48, 64, 256};

  /**
   * The running program; null until the game starts.
   */
  private App app;

  public static void main(String[] args) {
    FramePacing.setPulseToScreenRate(); // (before JavaFX starts)
    if (!StartOptions.of(List.of(args)).isGiven("--no-3d")) {
      FramePacing.doNotWaitForScreen();
    }
    launch(Pop2App.class, args);
  }

  @Override
  public void start(Stage stage) throws IOException {
    final StartOptions options = StartOptions.of(getParameters().getRaw());
    final Path gameDir = options.findGameDir();
    if (OriginalFiles.isComplete(gameDir)) {
      startGame(stage, options);
      return;
    }
    options.applyLanguage(gameDir, false);
    stage.getIcons().addAll(createIcons());
    new InstallWindow(stage, gameDir, () -> startInstalledGame(options)).show();
  }

  /**
   * After the installation, in a new window: the size and frame of the first one are fixed.
   */
  private void startInstalledGame(StartOptions options) {
    try {
      startGame(new Stage(), options);
    } catch (IOException | RuntimeException failure) {
      ErrorReport.write(failure);
      System.exit(1);
    }
  }

  private void startGame(Stage stage, StartOptions options) throws IOException {
    stage.getIcons().addAll(createIcons());
    app = new AppBuilder(options, false).build();
    if (options.isNetworkGame()) {
      AppBuilder.startNetworkGame(app, options);
    }
    new GameWindow(stage, app, options).show();
  }

  /**
   * The picture of the window in its title bar and the task bar, in all sizes.
   */
  private static List<Image> createIcons() {
    return Arrays.stream(ICON_SIZES)
        .mapToObj(size -> new Image(Pop2App.class.getResourceAsStream("icon_" + size + ".png")))
        .toList();
  }

  /**
   * The program ends (window closed, QUIT TO DESKTOP): the other computer of a two-player game is told at once.
   */
  @Override
  public void stop() {
    if (app != null) {
      app.leaveNetworkGame();
      app.stopLandEngine();
    }
  }
}
