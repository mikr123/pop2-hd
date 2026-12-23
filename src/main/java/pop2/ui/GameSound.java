package pop2.ui;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import pop2.gfx.Formats;
import pop2.logic.Bits;
import pop2.logic.GameState;
import pop2.logic.Sound;
import pop2.sound.JavaSoundOutput;
import pop2.sound.MixControl;
import pop2.sound.SoundBank;
import pop2.sound.SoundControl;
import pop2.text.Text;

/**
 * The program's sound: the sound control (the original's one channel or the mixer of the extensions), its clock and the
 * sound log. Without SOUND/SB.BIN it stays silent and every call does nothing.
 */
final class GameSound {

  private final Path gameDir;
  private final GameState gameState;
  private final boolean extensions;

  /**
   * The control; null: no sound.
   */
  private SoundControl control;

  /**
   * The clock without a window: ticks (7.5 per second).
   */
  private int ticks;

  /**
   * --soundlog: the file and how many events of the control are in it.
   */
  private BufferedWriter log;

  private int logPosition;

  GameSound(Path gameDir, GameState gameState, boolean extensions) {
    this.gameDir = gameDir;
    this.gameState = gameState;
    this.extensions = extensions;
  }

  /**
   * The sound: the game's request queue and direct plays; with the extensions mixed (MixControl, every sound number on
   * its own channel), with --original / --sound-one-channel the original's one channel with "hold". Without a window
   * (headless) a clock in ticks (7.5 per second) and no output. Without SOUND/SB.BIN no sound.
   *
   * @param remasterFolder the folder with remastered sounds (sound_NN.wav) or null
   * @param logFile --soundlog: every sound event into this file (null: none)
   */
  void init(boolean headless, boolean oneChannel, Path remasterFolder, Path logFile) {
    control = null;
    ticks = 0;
    final Path driver = gameDir.resolve("SOUND").resolve("SB.BIN");
    if (!Files.exists(driver)) {
      Sound.setListener(null);
      return;
    }
    final SoundBank bank = new SoundBank(Formats.readFile(driver));
    final byte[] exe = Formats.readFile(gameDir.resolve("POP2.EXE"));
    final boolean mixed = extensions && !oneChannel;
    java.util.function.DoubleSupplier clock = () -> ticks / 7.5;
    SoundControl.Output output = null;
    if (!headless) {
      final long startNanos = System.nanoTime();
      clock = () -> (System.nanoTime() - startNanos) / 1e9;
      try {
        final JavaSoundOutput javaOutput = new JavaSoundOutput(bank, remasterFolder, mixed ? 0.7 : 1.0);
        output = javaOutput;
        System.out.println(Text.format("console.sound", javaOutput.getRate(), Text.get("console.sound.high")));
        if (remasterFolder != null) {
          System.out.println(Text.format("console.remastered", remasterFolder));
        }
      } catch (javax.sound.sampled.LineUnavailableException | IllegalArgumentException | SecurityException failure) {
        System.out.println(Text.format("console.noSound", failure.getMessage())); // (no audio device: silent)
      }
    }
    control = mixed ? new MixControl(exe, bank, clock, output) : new SoundControl(exe, bank, clock, output);
    Sound.setListener(control::event);
    logPosition = 0;
    if (logFile != null && !headless) {
      try {
        log = Files.newBufferedWriter(logFile, StandardCharsets.UTF_8);
        log.write(
            "# time s, tick, event: play n / stop n / blocked n (by the held sound) / requests (numbers, last)\n");
        System.out.println(Text.format("console.soundLog", logFile));
      } catch (IOException failure) {
        System.out.println(Text.format("console.noSoundLog", failure.getMessage()));
      }
    }
  }

  /**
   * Whether there is sound.
   */
  boolean isOn() {
    return control != null;
  }

  /**
   * A sound number played at once (nothing without sound).
   */
  void play(int number) {
    if (control != null) {
      control.play(number);
    }
  }

  /**
   * One tick more on the clock without a window.
   */
  void tick() {
    ticks++;
  }

  /**
   * (1C4F:00DC) All sounds off: when the game requester, the load/save requester, the help requester or the result
   * opens, on F10 (pause) and when the layout changes (0FE1:0072).
   */
  void stopAll() {
    if (control != null) {
      control.stopAll();
    }
  }

  /**
   * After a tick, as the original after a frame: the sprites drawn before the tick request the sound of their animation
   * frame, then the lowest request plays.
   */
  void frame(List<Integer> drawn) {
    if (control == null) {
      return;
    }
    for (final int number : drawn) {
      control.request(number);
    }
    control.frame();
    writeLog();
  }

  /**
   * The events of the sound control so far (empty without sound).
   */
  List<SoundControl.Entry> getEvents() {
    return control == null ? List.of() : control.getLog();
  }

  /**
   * The new entries of the sound log, with the tick.
   */
  private void writeLog() {
    if (log == null || control == null) {
      return;
    }
    final long tick = Bits.unsigned32(gameState.getProgress().getTick());
    try {
      for (final SoundControl.Entry entry : control.getLog().subList(logPosition, control.getLog().size())) {
        log.write(String.format(java.util.Locale.ROOT, "%.3f %d %s%n", entry.time(), tick, entry.text()));
      }
      log.flush();
    } catch (IOException failure) {
      log = null;
    }
    logPosition = control.getLog().size();
  }
}
