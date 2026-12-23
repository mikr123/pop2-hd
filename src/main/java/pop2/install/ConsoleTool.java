package pop2.install;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * What the two tools with a console window have in common: started by a double click, the window stays open at the end
 * until Enter is pressed; an expected failure shows its message only; the folder with the original's files is found or,
 * if the game was not started yet, filled from the original.
 */
public final class ConsoleTool {

  /**
   * The option that ends the tool without waiting for Enter (for scripts).
   */
  private static final String NO_PAUSE = "--no-pause";

  /**
   * The actual work of a tool; ConsoleTool runs it and takes care of everything around it.
   */
  @FunctionalInterface
  public interface Task {

    void run(String[] arguments) throws IOException, InterruptedException;
  }

  private ConsoleTool() {
  }

  /**
   * Runs the tool and ends the program: exit code 0, or 1 after a failure.
   */
  public static void run(String[] arguments, Task task) {
    int exitCode = 0;
    final List<String> remaining = new ArrayList<>(List.of(arguments));
    final boolean pause = !remaining.remove(NO_PAUSE) && System.console() != null && ProgramFolder.isPacked();
    try {
      task.run(remaining.toArray(new String[0]));
    } catch (ToolFailure failure) {
      print("");
      print(failure.getMessage());
      exitCode = 1;
    } catch (InterruptedException interrupted) {
      print("Stopped.");
      exitCode = 1;
    } catch (IOException | RuntimeException failure) {
      print("");
      failure.printStackTrace(System.out);
      exitCode = 1;
    }
    if (pause) {
      System.console().readLine("%nPress Enter to close this window ...");
    }
    System.exit(exitCode);
  }

  public static void print(String line) {
    System.out.println(line);
    System.out.flush();
  }

  /**
   * The folder with the original's files: the one given with --game-dir or the program's own folder. If they are not
   * there yet, they are copied from the original found on this computer (as pop2-hd.exe does at its first start).
   */
  public static Path findGameDir(String given) throws IOException {
    final Path folder = (given != null ? Path.of(given) : ProgramFolder.find()).toAbsolutePath().normalize();
    if (OriginalFiles.isComplete(folder)) {
      return folder;
    }
    final Consumer<String> log = ConsoleTool::print;
    final Path original = OriginalFinder.find(folder);
    if (original == null) {
      throw new ToolFailure(
          "The files of the original Populous II were not found in "
              + folder
              + ".\nStart pop2-hd.exe first: it installs them from your original game.");
    }
    log.accept("Installing the needed files of the original from " + original + " ...");
    OriginalFiles.install(original, folder, log);
    return folder;
  }
}
