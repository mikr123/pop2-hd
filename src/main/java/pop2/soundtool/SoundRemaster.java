package pop2.soundtool;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import pop2.install.ConsoleTool;
import pop2.install.Options;
import pop2.install.ToolFailure;
import pop2.sound.Resampler;
import pop2.sound.SoundBank;

/**
 * SoundRemaster.exe: makes the remastered sounds of the game. It reads the recordings from the original's sound driver
 * (4-bit ADPCM, 4000 to 13500 Hz), lowers their noise, adds the missing high frequencies ({@link Enhancement}) and
 * writes the sounds with 48000 Hz to the folder highres_sound, from where the game takes them.
 *
 * <p>The game's 57 sound numbers play only 27 recordings, at different rates. Each recording is improved once; its
 * other numbers are made from the result, played faster or slower as in the game.
 */
public final class SoundRemaster {

  private static final String RESULT_FOLDER = "highres_sound";

  private static final Set<String> VALUE_OPTIONS = Set.of("--game-dir", "--style", "--only", "--out", "--export");
  private static final Set<String> SWITCHES = Set.of("--help");

  private static final String HELP =
      """
      SoundRemaster - makes the remastered sounds of pop2-hd

      Reads the sounds from the original game files, lowers the noise of their 4-bit
      recordings, adds the missing high frequencies, makes attacks clearer and writes
      them with 48 kHz to the folder "highres_sound". This takes some seconds and needs
      no other software. Started without options it does everything.

      Sounds that are already in "highres_sound" are replaced.

      Options:
        --style NAME         bright (default) or soft (closer to the original)
        --only 8,25          only the recordings of these sound numbers
        --out FOLDER         write to this folder instead of highres_sound
        --export FOLDER      only write the original sounds (WAV) to this folder
        --game-dir FOLDER    folder with SOUND\\SB.BIN (default: the program's folder)
        --no-pause           do not wait for Enter at the end
        --help               this text\
      """;

  private SoundRemaster() {
  }

  public static void main(String[] arguments) {
    ConsoleTool.run(arguments, SoundRemaster::start);
  }

  private static void start(String[] arguments) throws IOException {
    final Options options = new Options(arguments, VALUE_OPTIONS, SWITCHES);
    if (options.isGiven("--help")) {
      ConsoleTool.print(HELP);
      return;
    }
    ConsoleTool.print("pop2-hd - sound remaster (--help lists the options)");
    final Enhancement.Style style =
        Enhancement.Style.of(options.getValue("--style", Enhancement.Style.BRIGHT.getName()));
    if (style == null) {
      throw new ToolFailure("--style: bright or soft, not \"" + options.getValue("--style") + "\"");
    }
    final Path gameDir = ConsoleTool.findGameDir(options.getValue("--game-dir"));
    final SoundBank bank = new SoundBank(Files.readAllBytes(gameDir.resolve("SOUND").resolve("SB.BIN")));
    final List<Recording> recordings = selectRecordings(Recording.findAll(bank), options.getList("--only"));
    if (options.isGiven("--export")) {
      export(recordings, Path.of(options.getValue("--export")));
      return;
    }
    final Path folder =
        options.isGiven("--out") ? Path.of(options.getValue("--out")).toAbsolutePath() : gameDir.resolve(RESULT_FOLDER);
    remaster(recordings, style, folder);
    ConsoleTool.print("");
    ConsoleTool.print("Done: " + folder);
    if (!options.isGiven("--out")) {
      ConsoleTool.print("The game uses these sounds at its next start.");
    }
  }

  private static List<Recording> selectRecordings(List<Recording> recordings, List<String> numbers) {
    if (numbers.isEmpty()) {
      return recordings;
    }
    final List<Integer> wanted = new ArrayList<>();
    for (final String number : numbers) {
      if (!number.matches("\\d{1,3}")) {
        throw new ToolFailure("--only needs sound numbers, not \"" + number + "\"");
      }
      wanted.add(Integer.valueOf(number));
    }
    final List<Recording> selected =
        recordings.stream().filter(recording -> !Collections.disjoint(recording.numbers(), wanted)).toList();
    if (selected.isEmpty()) {
      throw new ToolFailure("The game has no sounds with the numbers " + wanted);
    }
    return selected;
  }

  /**
   * The original sounds: every number at the rate the game plays it with.
   */
  private static void export(List<Recording> recordings, Path folder) throws IOException {
    int count = 0;
    for (final Recording recording : recordings) {
      for (int index = 0; index < recording.numbers().size(); index++) {
        WaveFiles.write(getFile(folder, recording, index), recording.getSamples(), recording.getRate(index));
        count++;
      }
    }
    ConsoleTool.print(
        String.format("%d sounds (%d recordings) written to %s", count, recordings.size(), folder.toAbsolutePath()));
  }

  /**
   * The file of the sound number at the given place in the recording's list.
   */
  private static Path getFile(Path folder, Recording recording, int index) {
    return folder.resolve(String.format("sound_%02d.wav", recording.numbers().get(index)));
  }

  private static void remaster(List<Recording> recordings, Enhancement.Style style, Path folder) throws IOException {
    ConsoleTool.print(String.format("%d recordings, style %s", recordings.size(), style.getName()));
    for (int index = 0; index < recordings.size(); index++) {
      final Recording recording = recordings.get(index);
      ConsoleTool.print(
          String.format(
              Locale.ROOT,
              "[%d/%d] %s: %.2f s at %d Hz, sounds %s",
              index + 1,
              recordings.size(),
              recording.getName(),
              recording.getSeconds(),
              recording.getRate(),
              recording.numbers()));
      writeSounds(recording, improve(recording, style), folder);
    }
  }

  /**
   * The improved recording at 48000 Hz.
   */
  private static float[] improve(Recording recording, Enhancement.Style style) {
    final int rate = recording.getRate();
    final float[] original = SoundProcessing.removeDrift(recording.getSamples(), rate);
    final int length = (int) Math.rint(original.length / (double) rate * SoundProcessing.RESULT_RATE);
    final float[] quiet = Enhancement.reduceNoise(original, recording.getNoisePower(), rate, style);
    final float[] fine = Resampler.resample(quiet, rate, SoundProcessing.RESULT_RATE, length, false);
    final float[] bright = Enhancement.addTreble(fine, rate, style, recording.numbers().getFirst());
    return SoundProcessing.fitToOriginal(Enhancement.sharpenAttacks(bright, style), original, rate);
  }

  /**
   * The result for every sound number of the recording.
   */
  private static void writeSounds(Recording recording, float[] result, Path folder) throws IOException {
    for (int index = 0; index < recording.numbers().size(); index++) {
      WaveFiles.write(
          getFile(folder, recording, index),
          SoundProcessing.changeSpeed(
              result, recording.getRate(), recording.getRate(index), recording.sounds().get(index).repeat() != 1),
          SoundProcessing.RESULT_RATE);
    }
  }
}
