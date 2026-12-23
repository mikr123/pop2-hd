package pop2.graphicstool;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import pop2.install.ConsoleTool;
import pop2.install.ProgramFolder;
import pop2.install.ToolFailure;

/**
 * Upscayl's command line program (upscayl-bin, an NCNN / Vulkan build of Real-ESRGAN) with its models: found beside
 * this program or in an installed Upscayl, and run for a folder of pictures.
 */
final class Upscayl {

  /**
   * A copy of Upscayl beside this program: the folders bin and models.
   */
  private static final String OWN_FOLDER = "upscayl";

  private static final Pattern PROGRAM_NAME =
      Pattern.compile(
          "(upscayl[-_]?bin|upscayl[-_]?ncnn|realesrgan[-_]ncnn[-_]vulkan)(\\.exe)?", Pattern.CASE_INSENSITIVE);

  private static final String MODEL_PARAMETERS = ".param";
  private static final String MODEL_WEIGHTS = ".bin";
  private static final int SEARCH_DEPTH = 7;

  /**
   * Programs of the Microsoft Store may be read but not started from outside.
   */
  private static final String STORE_FOLDER = "windowsapps";

  /**
   * Upscayl is stopped when no new picture came for so long, and when all pictures are there but it does not end.
   */
  private static final long IDLE_LIMIT_MILLIS = 300_000;

  private static final long END_LIMIT_MILLIS = 20_000;
  private static final long POLL_MILLIS = 500;

  /**
   * What Upscayl is to do in one call: the folder with the pictures, the one for the results, the model and how many
   * pictures to expect; gpu and tile may be null.
   */
  record Job(Path input, Path output, String model, int pictures, String gpu, String tile) {
  }

  private final Path program;
  private final Path modelFolder;

  private Upscayl(Path program, Path modelFolder) {
    this.program = program;
    this.modelFolder = modelFolder;
  }

  // -- finding ---------------------------------------------------------------------------------------------------

  /**
   * Finds the program and its models; both paths may be given (null: searched).
   */
  static Upscayl find(String givenProgram, String givenModels) throws IOException, InterruptedException {
    final Path program = findProgram(givenProgram);
    if (program == null) {
      throw new ToolFailure(
          """
          Upscayl was not found. It enlarges the pictures and is needed by this tool.
            - Install Upscayl (free, https://upscayl.org) and start this tool again, or
            - give the path to its program:  --upscayl "C:\\...\\resources\\bin\\upscayl-bin.exe\"\
          """);
    }
    final Path models = givenModels != null ? Path.of(givenModels) : findModels(program);
    if (models == null || getModelNames(models).isEmpty()) {
      throw new ToolFailure("No models (*.param, *.bin) found for " + program + "\nGive their folder with --models.");
    }
    final Upscayl found = new Upscayl(program, models);
    return program.toString().toLowerCase(Locale.ROOT).contains(STORE_FOLDER) ? found.copyBesideProgram() : found;
  }

  private static Path findProgram(String given) throws IOException, InterruptedException {
    if (given != null) {
      final Path path = Path.of(given);
      return Files.isDirectory(path) ? searchProgram(path) : Files.isRegularFile(path) ? path : null;
    }
    final List<Path> folders = new ArrayList<>();
    folders.add(ProgramFolder.find().resolve(OWN_FOLDER));
    for (final String variable : new String[] {"LOCALAPPDATA", "ProgramFiles", "ProgramFiles(x86)", "APPDATA"}) {
      final String value = System.getenv(variable);
      if (value != null) {
        addUpscaylFolders(folders, Path.of(value));
        addUpscaylFolders(folders, Path.of(value, "Programs"));
      }
    }
    folders.addAll(findStoreFolders());
    folders.add(Path.of("/opt/Upscayl"));
    for (final Path folder : folders) {
      final Path program = searchProgram(folder);
      if (program != null) {
        return program;
      }
    }
    return null;
  }

  private static void addUpscaylFolders(List<Path> folders, Path parent) {
    if (!Files.isDirectory(parent)) {
      return;
    }
    try (Stream<Path> children = Files.list(parent)) {
      children
          .filter(child -> child.getFileName().toString().toLowerCase(Locale.ROOT).contains("upscayl"))
          .forEach(folders::add);
    } catch (IOException | RuntimeException failure) {
      // (a folder that may not be read)
    }
  }

  /**
   * Upscayl from the Microsoft Store: Windows knows its folder.
   */
  private static List<Path> findStoreFolders() throws InterruptedException {
    final List<Path> folders = new ArrayList<>();
    if (!ProgramFolder.isWindows()) {
      return folders;
    }
    try {
      final Process process =
          new ProcessBuilder(
                  "powershell",
                  "-NoProfile",
                  "-Command",
                  "Get-AppxPackage *upscayl* | ForEach-Object { $_.InstallLocation }")
              .redirectErrorStream(true)
              .start();
      process.getOutputStream().close();
      final String output = new String(process.getInputStream().readAllBytes(), Charset.defaultCharset());
      process.waitFor();
      for (final String line : output.split("\\R")) {
        if (line.toLowerCase(Locale.ROOT).contains(STORE_FOLDER)) {
          folders.add(Path.of(line.strip()));
        }
      }
    } catch (IOException | RuntimeException failure) {
      // (no PowerShell: the other places remain)
    }
    return folders;
  }

  private static Path searchProgram(Path folder) {
    if (!Files.isDirectory(folder)) {
      return null;
    }
    try (Stream<Path> files = Files.walk(folder, SEARCH_DEPTH)) {
      return files
          .filter(file -> PROGRAM_NAME.matcher(file.getFileName().toString()).matches() && Files.isRegularFile(file))
          .min(Comparator.comparingInt(file -> file.toString().length()))
          .orElse(null);
    } catch (IOException | RuntimeException failure) {
      return null; // (a folder that may not be read)
    }
  }

  private static Path findModels(Path program) {
    final Path folder = program.toAbsolutePath().getParent();
    for (final String place : new String[] {"models", "../models", "../../models", "../resources/models"}) {
      final Path models = folder.resolve(place).normalize();
      if (Files.isDirectory(models)) {
        return models;
      }
    }
    return null;
  }

  private static List<String> getModelNames(Path folder) throws IOException {
    if (!Files.isDirectory(folder)) {
      return List.of();
    }
    try (Stream<Path> files = Files.list(folder)) {
      return files
          .map(file -> file.getFileName().toString())
          .filter(name -> name.endsWith(MODEL_PARAMETERS))
          .map(name -> name.substring(0, name.length() - MODEL_PARAMETERS.length()))
          .filter(name -> Files.isRegularFile(folder.resolve(name + MODEL_WEIGHTS)))
          .sorted()
          .toList();
    }
  }

  /**
   * Copies the program and the models into the folder upscayl beside this program, from where they can be started.
   */
  private Upscayl copyBesideProgram() throws IOException {
    final Path own = ProgramFolder.find().resolve(OWN_FOLDER);
    ConsoleTool.print("Copying Upscayl to " + own + " (Windows does not let the Store's copy be started) ...");
    copyFiles(program.getParent(), own.resolve("bin"));
    copyFiles(modelFolder, own.resolve("models"));
    return new Upscayl(own.resolve("bin").resolve(program.getFileName().toString()), own.resolve("models"));
  }

  private static void copyFiles(Path from, Path to) throws IOException {
    Files.createDirectories(to);
    try (Stream<Path> files = Files.list(from)) {
      for (final Path file : files.filter(Files::isRegularFile).toList()) {
        Files.copy(file, to.resolve(file.getFileName().toString()), StandardCopyOption.REPLACE_EXISTING);
      }
    }
  }

  // -- models ----------------------------------------------------------------------------------------------------

  void printModels() throws IOException {
    ConsoleTool.print("Upscayl: " + program);
    ConsoleTool.print("Models in " + modelFolder + ":");
    for (final String name : getModelNames(modelFolder)) {
      ConsoleTool.print("  " + name);
    }
  }

  /**
   * The model with the wanted name, or whose name contains it (capitals, blanks, - and _ do not matter).
   */
  String pickModel(String wanted) {
    final List<String> names;
    try {
      names = getModelNames(modelFolder);
    } catch (IOException failure) {
      throw new ToolFailure("The models in " + modelFolder + " cannot be read: " + failure.getMessage());
    }
    for (final String name : names) {
      if (name.equalsIgnoreCase(wanted)) {
        return name;
      }
    }
    for (final String name : names) {
      if (simplify(name).contains(simplify(wanted))) {
        return name;
      }
    }
    throw new ToolFailure("Upscayl has no model \"" + wanted + "\". Its models: " + String.join(", ", names));
  }

  private static String simplify(String name) {
    return name.toLowerCase(Locale.ROOT).replaceAll("[-_ ]", "");
  }

  // -- running ---------------------------------------------------------------------------------------------------

  /**
   * Runs Upscayl for a folder. It sometimes hangs at its end or in the middle: it is then stopped, and the pictures
   * made so far count. Fails only when nothing at all came.
   */
  void run(Job job, Path log) throws IOException, InterruptedException {
    final List<String> command =
        new ArrayList<>(
            List.of(
                program.toString(),
                "-i",
                job.input().toString(),
                "-o",
                job.output().toString(),
                "-s",
                String.valueOf(PicturePreparation.SCALE),
                "-m",
                modelFolder.toString(),
                "-n",
                job.model(),
                "-f",
                "png"));
    if (job.gpu() != null) {
      command.addAll(List.of("-g", job.gpu()));
    }
    if (job.tile() != null) {
      command.addAll(List.of("-t", job.tile()));
    }
    final Process process;
    try {
      process = new ProcessBuilder(command).redirectErrorStream(true).redirectOutput(log.toFile()).start();
    } catch (IOException failure) {
      throw new ToolFailure("Upscayl cannot be started: " + failure.getMessage());
    }
    final Thread stopWithThisProgram = new Thread(process::destroyForcibly);
    Runtime.getRuntime().addShutdownHook(stopWithThisProgram);
    process.getOutputStream().close();
    waitForEnd(process, job);
    Runtime.getRuntime().removeShutdownHook(stopWithThisProgram);
    if (process.exitValue() != 0 && countPictures(job.output()) == 0) {
      final String text = Files.readString(log, Charset.forName("ISO-8859-1")).strip();
      throw new ToolFailure(
          "Upscayl failed (code "
              + process.exitValue()
              + "). It needs a graphics card with Vulkan. Its last output:\n"
              + text.substring(Math.max(0, text.length() - 1500)));
    }
  }

  private static void waitForEnd(Process process, Job job) throws IOException, InterruptedException {
    long lastChange = System.currentTimeMillis();
    int pictures = 0;
    while (!process.waitFor(POLL_MILLIS, java.util.concurrent.TimeUnit.MILLISECONDS)) {
      final int now = countPictures(job.output());
      if (now != pictures) {
        pictures = now;
        lastChange = System.currentTimeMillis();
      }
      final long limit = pictures >= job.pictures() ? END_LIMIT_MILLIS : IDLE_LIMIT_MILLIS;
      if (System.currentTimeMillis() - lastChange > limit) {
        ConsoleTool.print("   Upscayl does not answer any more (" + pictures + " pictures made): stopped");
        process.destroyForcibly().waitFor();
      }
    }
  }

  private static int countPictures(Path folder) throws IOException {
    try (Stream<Path> files = Files.list(folder)) {
      return (int) files.filter(file -> file.toString().endsWith(".png")).count();
    }
  }
}
