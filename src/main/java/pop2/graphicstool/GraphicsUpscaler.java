package pop2.graphicstool;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import pop2.gfx.HighRes;
import pop2.gfx.Picture;
import pop2.install.ConsoleTool;
import pop2.install.Options;
import pop2.install.ToolFailure;

/**
 * GraphicsUpscaler.exe: makes the hi-res pictures of the game. It reads the pictures from the original's files,
 * enlarges them to four times their size with Upscayl (its command line program upscayl-bin, a neural network running
 * on the graphics card) and writes them to the folder highres, from where the game takes them.
 *
 * <p>The pictures go to Upscayl without transparency and with a border ({@link PicturePreparation}); each result is
 * compared with the original, a spoilt one is made again. A run can be stopped at any time: the next one goes on with
 * the pictures still missing.
 */
public final class GraphicsUpscaler {

  /**
   * The folder with the results, below the game's folder.
   */
  private static final String RESULT_FOLDER = "highres";

  private static final String WORK_FOLDER = "upscale_work";
  private static final String DEFAULT_MODEL = "digital-art-4x";
  private static final int DEFAULT_BATCH = 100;
  private static final int DEFAULT_RETRIES = 2;

  /**
   * At most this many names are listed when pictures are missing or spoilt.
   */
  private static final int LISTED_NAMES = 30;

  private static final Set<String> VALUE_OPTIONS =
      Set.of(
          "--game-dir",
          "--upscayl",
          "--models",
          "--model",
          "--exceptions",
          "--gpu",
          "--tile",
          "--only",
          "--batch",
          "--retries",
          "--export");

  private static final Set<String> SWITCHES = Set.of("--help", "--probe", "--check", "--force");

  private static final String HELP =
      """
      GraphicsUpscaler - makes the hi-res graphics of pop2-hd

      Reads all pictures from the original game files, enlarges them 4x with Upscayl
      (AI, runs on the graphics card) and writes them to the folder "highres".
      Started without options it does everything. It can be stopped at any time:
      the next start continues with the missing pictures.

      Options:
        --probe            only look for Upscayl and list its models
        --check            only check the finished pictures; spoilt ones are removed
        --force            make all pictures again, also the finished ones
        --only A,B         only these groups, e.g. --only sprites_0_fertile,font
        --model NAME       Upscayl model (default: digital-art-4x)
        --exceptions FILE  other models for single pictures (default: model-exceptions.txt)
        --upscayl PATH     upscayl-bin.exe or the folder of Upscayl, if it is not found
        --models FOLDER    folder with the models (*.param, *.bin)
        --gpu N            number of the graphics card
        --tile N           smaller tiles for little graphics gameState, e.g. 200
        --batch N          pictures per call of Upscayl (default: 100)
        --retries N        new attempts for spoilt pictures (default: 2)
        --export FOLDER    only write the original pictures (1:1, PNG) to this folder
        --game-dir FOLDER  folder with POP2.EXE and DATA (default: the program's folder)
        --no-pause         do not wait for Enter at the end
        --help             this text\
      """;

  private final Options options;
  private final Path resultFolder;
  private final Path workFolder;
  private final Map<String, Picture> originals;
  private final ModelRecord record;

  private GraphicsUpscaler(Options options, Path gameDir, Map<String, Picture> originals) throws IOException {
    this.options = options;
    this.originals = originals;
    resultFolder = gameDir.resolve(RESULT_FOLDER);
    workFolder = gameDir.resolve(WORK_FOLDER);
    record = new ModelRecord(resultFolder, DEFAULT_MODEL);
  }

  public static void main(String[] arguments) {
    ConsoleTool.run(arguments, GraphicsUpscaler::start);
  }

  private static void start(String[] arguments) throws IOException, InterruptedException {
    final Options options = new Options(arguments, VALUE_OPTIONS, SWITCHES);
    if (options.isGiven("--help")) {
      ConsoleTool.print(HELP);
      return;
    }
    ConsoleTool.print("pop2-hd - graphics upscaler (--help lists the options)");
    if (options.isGiven("--probe")) {
      final Upscayl upscayl = Upscayl.find(options.getValue("--upscayl"), options.getValue("--models"));
      upscayl.printModels();
      return;
    }
    final Path gameDir = ConsoleTool.findGameDir(options.getValue("--game-dir"));
    ConsoleTool.print("Reading the original pictures from " + gameDir + " ...");
    final Map<String, Picture> originals = selectGroups(OriginalPictures.read(gameDir), options.getList("--only"));
    ConsoleTool.print("  " + originals.size() + " pictures");
    if (options.isGiven("--export")) {
      final Path folder = Path.of(options.getValue("--export"));
      for (final Map.Entry<String, Picture> original : originals.entrySet()) {
        PictureFiles.write(original.getValue(), folder.resolve(original.getKey()));
      }
      ConsoleTool.print("Written to " + folder.toAbsolutePath());
      return;
    }
    new GraphicsUpscaler(options, gameDir, originals).run(gameDir);
  }

  private static Map<String, Picture> selectGroups(Map<String, Picture> pictures, List<String> groups) {
    if (groups.isEmpty()) {
      return pictures;
    }
    final Map<String, Picture> selected = new LinkedHashMap<>();
    for (final Map.Entry<String, Picture> picture : pictures.entrySet()) {
      if (groups.contains(picture.getKey().substring(0, picture.getKey().indexOf('/')))) {
        selected.put(picture.getKey(), picture.getValue());
      }
    }
    if (selected.isEmpty()) {
      throw new ToolFailure(
          "No pictures in " + groups + ". The groups: " + String.join(", ", OriginalPictures.getGroups(pictures)));
    }
    return selected;
  }

  private void run(Path gameDir) throws IOException, InterruptedException {
    if (!options.isGiven("--force")) {
      removeSpoiltPictures();
    }
    if (options.isGiven("--check")) {
      return;
    }
    final Upscayl upscayl = Upscayl.find(options.getValue("--upscayl"), options.getValue("--models"));
    final ModelChoice models =
        new ModelChoice(
            upscayl.pickModel(options.getValue("--model", DEFAULT_MODEL)),
            ModelChoice.findExceptions(options.getValue("--exceptions"), gameDir),
            upscayl);
    ConsoleTool.print("Model: " + models.getDefaultModel() + models.describeExceptions());
    final List<String> missing = findMissing(models);
    ConsoleTool.print(String.format("%d of %d pictures are to be made", missing.size(), originals.size()));
    if (!missing.isEmpty()) {
      final List<String> failed = makePictures(upscayl, models, missing);
      PictureFiles.deleteFolder(workFolder);
      printFailed(failed);
    }
    ConsoleTool.print("");
    ConsoleTool.print("Done. The game uses the pictures in " + resultFolder + " at its next start.");
  }

  /**
   * Upscayl sometimes delivers black or green noise from some picture on: such pictures of an earlier run are removed
   * and so made again. (The game would show the original in their place.)
   */
  private void removeSpoiltPictures() throws IOException {
    int finished = 0;
    int spoilt = 0;
    for (final Map.Entry<String, Picture> original : originals.entrySet()) {
      final Path file = resultFolder.resolve(original.getKey());
      if (Files.isRegularFile(file)) {
        finished++;
        if (!isGood(file, original.getValue())) {
          Files.delete(file);
          spoilt++;
          ConsoleTool.print("  spoilt, removed: " + original.getKey());
        }
      }
    }
    if (finished > 0) {
      ConsoleTool.print(String.format("%d finished pictures checked, %d of them spoilt", finished, spoilt));
    }
  }

  private static boolean isGood(Path file, Picture original) {
    try {
      return HighRes.isLikeOriginal(PictureFiles.read(file), original);
    } catch (IOException | RuntimeException unreadable) {
      return false;
    }
  }

  /**
   * The pictures not there yet, or made with another model than now wanted.
   */
  private List<String> findMissing(ModelChoice models) {
    final List<String> missing = new ArrayList<>();
    for (final String name : originals.keySet()) {
      if (options.isGiven("--force")
          || !Files.isRegularFile(resultFolder.resolve(name))
          || !record.getModel(name).equals(models.getModel(name))) {
        missing.add(name);
      }
    }
    return missing;
  }

  /**
   * Makes the pictures, the spoilt ones again; returns those that never came out well.
   */
  private List<String> makePictures(Upscayl upscayl, ModelChoice models, List<String> names)
      throws IOException, InterruptedException {
    final int batchSize = Math.max(1, options.getNumber("--batch", DEFAULT_BATCH));
    final int rounds = 1 + Math.max(0, options.getNumber("--retries", DEFAULT_RETRIES));
    final long startMillis = System.currentTimeMillis();
    List<String> remaining = names;
    int finished = 0;
    for (int round = 0; round < rounds && !remaining.isEmpty(); round++) {
      if (round > 0) {
        ConsoleTool.print("New attempt for " + remaining.size() + " spoilt or missing pictures ...");
      }
      final List<String> failed = new ArrayList<>();
      for (final Batch batch : Batch.split(remaining, models, batchSize)) {
        ConsoleTool.print(
            String.format(
                "[%d/%d] %s: %d pictures (%s) ...",
                finished, names.size(), batch.folder(), batch.names().size(), batch.model()));
        failed.addAll(makeBatch(upscayl, batch));
        if (round == 0) {
          finished += batch.names().size();
          printProgress(System.currentTimeMillis() - startMillis, finished, names.size());
        }
      }
      remaining = failed;
    }
    return remaining;
  }

  private static void printProgress(long elapsedMillis, int finished, int total) {
    final double minutes = elapsedMillis / 60000.0;
    ConsoleTool.print(
        String.format(
            java.util.Locale.ROOT,
            "   %.1f min so far, about %.0f min left",
            minutes,
            minutes / finished * (total - finished)));
  }

  /**
   * One call of Upscayl; each good result is finished at once (so that a stopped run can go on later).
   */
  private List<String> makeBatch(Upscayl upscayl, Batch batch) throws IOException, InterruptedException {
    final Path input = workFolder.resolve("in");
    final Path output = workFolder.resolve("out");
    PictureFiles.deleteFolder(input);
    PictureFiles.deleteFolder(output);
    Files.createDirectories(output);
    for (final String name : batch.names()) {
      PictureFiles.write(PicturePreparation.prepare(originals.get(name)), input.resolve(getFileName(name)));
    }
    upscayl.run(
        new Upscayl.Job(
            input, output, batch.model(), batch.names().size(), options.getValue("--gpu"), options.getValue("--tile")),
        workFolder.resolve("upscayl.log"));
    final List<String> failed = new ArrayList<>();
    for (final String name : batch.names()) {
      final Path enlarged = output.resolve(getFileName(name));
      final Path target = resultFolder.resolve(name);
      if (Files.isRegularFile(enlarged) && finishPicture(enlarged, name, target)) {
        record.setModel(name, batch.model());
      } else {
        failed.add(name);
      }
    }
    record.save();
    if (!failed.isEmpty()) {
      ConsoleTool.print("   " + failed.size() + " of them missing or spoilt");
    }
    return failed;
  }

  private boolean finishPicture(Path enlarged, String name, Path target) throws IOException {
    final Picture original = originals.get(name);
    final Picture finished;
    try {
      finished = PicturePreparation.finish(original, PictureFiles.read(enlarged), OriginalPictures.isLandBlock(name));
    } catch (IOException | RuntimeException unreadable) {
      return false; // (a picture written only in part)
    }
    if (!HighRes.isLikeOriginal(finished, original)) {
      return false;
    }
    PictureFiles.write(finished, target);
    return true;
  }

  private static String getFileName(String name) {
    return name.substring(name.lastIndexOf('/') + 1);
  }

  private static void printFailed(List<String> failed) {
    if (failed.isEmpty()) {
      return;
    }
    ConsoleTool.print(failed.size() + " pictures did not come out well; the game shows the originals for them:");
    for (final String name : failed.subList(0, Math.min(LISTED_NAMES, failed.size()))) {
      ConsoleTool.print("   " + name);
    }
  }
}
