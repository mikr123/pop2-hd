package pop2.fx;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;
import pop2.install.OriginalFiles;
import pop2.install.OriginalFinder;
import pop2.text.Text;

/**
 * The window at the first start: the files of the original Populous II are copied into the program's own folder. The
 * original is looked for on this computer; its folder can also be chosen. When everything is there the game starts.
 */
final class InstallWindow {

  private static final double WIDTH = 640;
  private static final double SPACING = 12;

  /**
   * At most this many missing files are named.
   */
  private static final int NAMED_FILES = 4;

  private final Stage stage;
  private final Path target;
  private final Runnable whenInstalled;
  private final TextField folderField = new TextField();
  private final Button browseButton = new Button(Text.get("install.browse"));
  private final Button installButton = new Button(Text.get("install.start"));
  private final Label state = createLabel("");
  private final ProgressBar progress = new ProgressBar(0);

  /**
   * The window for installing into the folder target; whenInstalled runs afterwards (the window is closed then).
   */
  InstallWindow(Stage stage, Path target, Runnable whenInstalled) {
    this.stage = stage;
    this.target = target;
    this.whenInstalled = whenInstalled;
  }

  void show() {
    final Label title = createLabel(Text.get("install.title"));
    title.setStyle("-fx-font-size: 20px; -fx-font-weight: bold;");
    HBox.setHgrow(folderField, Priority.ALWAYS);
    browseButton.setOnAction(event -> chooseFolder());
    installButton.setOnAction(event -> install());
    installButton.setDefaultButton(true);
    final Button cancelButton = new Button(Text.get("install.cancel"));
    cancelButton.setCancelButton(true);
    cancelButton.setOnAction(event -> stage.close());
    progress.setMaxWidth(Double.MAX_VALUE);
    progress.setVisible(false);
    final HBox folderRow = new HBox(SPACING, folderField, browseButton);
    final HBox buttonRow = new HBox(SPACING, installButton, cancelButton);
    buttonRow.setAlignment(Pos.CENTER_RIGHT);
    final VBox content =
        new VBox(
            SPACING,
            title,
            createLabel(Text.format("install.explanation", target)),
            createLabel(Text.get("install.folder")),
            folderRow,
            state,
            progress,
            buttonRow);
    content.setPadding(new Insets(2 * SPACING));
    content.setPrefWidth(WIDTH);
    folderField.textProperty().addListener((field, before, now) -> showState());
    final Path found = OriginalFinder.find(target);
    folderField.setText(found == null ? "" : found.toString());
    showState();
    stage.setTitle(Text.get("window.title"));
    stage.setScene(new Scene(content));
    stage.setResizable(false);
    stage.show();
    installButton.requestFocus();
  }

  private static Label createLabel(String text) {
    final Label label = new Label(text);
    label.setWrapText(true);
    label.setMinHeight(javafx.scene.layout.Region.USE_PREF_SIZE);
    return label;
  }

  private void chooseFolder() {
    final DirectoryChooser chooser = new DirectoryChooser();
    chooser.setTitle(Text.get("install.folder"));
    final Path given = getGivenFolder();
    if (given != null) {
      chooser.setInitialDirectory(given.toFile());
    }
    final File chosen = chooser.showDialog(stage);
    if (chosen != null) {
      folderField.setText(findInside(chosen.toPath()).toString());
    }
  }

  /**
   * The chosen folder, or the one folder in it that holds the original.
   */
  private static Path findInside(Path chosen) {
    if (!OriginalFiles.isComplete(chosen)) {
      try (Stream<Path> children = Files.list(chosen)) {
        return children.filter(Files::isDirectory).filter(OriginalFiles::isComplete).findFirst().orElse(chosen);
      } catch (IOException | RuntimeException failure) {
        return chosen; // (a folder that may not be read)
      }
    }
    return chosen;
  }

  /**
   * The folder in the field; null when there is no such folder.
   */
  private Path getGivenFolder() {
    try {
      final Path folder = Path.of(folderField.getText().strip()).toAbsolutePath();
      return !folderField.getText().isBlank() && Files.isDirectory(folder) ? folder : null;
    } catch (InvalidPathException failure) {
      return null;
    }
  }

  /**
   * Says whether the folder holds the original; only then it can be installed.
   */
  private void showState() {
    final Path folder = getGivenFolder();
    boolean complete = false;
    if (folder == null) {
      state.setText(Text.get(folderField.getText().isBlank() ? "install.notFound" : "install.noFolder"));
    } else {
      final List<Path> missing = OriginalFiles.getMissing(folder);
      complete = missing.isEmpty();
      if (complete) {
        state.setText(Text.get(isKnownVersion(folder) ? "install.ready" : "install.otherVersion"));
      } else {
        final List<String> names =
            missing.subList(0, Math.min(NAMED_FILES, missing.size())).stream().map(Path::toString).toList();
        state.setText(
            Text.format("install.missing", String.join(", ", names) + (missing.size() > NAMED_FILES ? ", ..." : "")));
      }
    }
    installButton.setDisable(!complete);
    stage.sizeToScene();
  }

  private static boolean isKnownVersion(Path folder) {
    try {
      return OriginalFiles.isKnownVersion(folder);
    } catch (IOException failure) {
      return false;
    }
  }

  private void install() {
    final Path original = getGivenFolder();
    installButton.setDisable(true);
    browseButton.setDisable(true);
    folderField.setDisable(true);
    progress.setProgress(ProgressBar.INDETERMINATE_PROGRESS);
    progress.setVisible(true);
    final Thread copying =
        new Thread(
            () -> {
              try {
                OriginalFiles.install(original, target, file -> Platform.runLater(() -> state.setText(file)));
                Platform.runLater(this::finish);
              } catch (IOException | RuntimeException failure) {
                Platform.runLater(() -> showFailure(failure));
              }
            },
            "Installation");
    copying.setDaemon(true);
    copying.start();
  }

  private void finish() {
    if (stage.isShowing()) { // (not closed in the meantime)
      whenInstalled.run(); // (opens the game's window first: the program ends with its last window)
      stage.hide();
    }
  }

  private void showFailure(Exception failure) {
    progress.setVisible(false);
    browseButton.setDisable(false);
    folderField.setDisable(false);
    showState();
    state.setText(Text.format("install.failed", target, failure));
    stage.sizeToScene();
  }
}
