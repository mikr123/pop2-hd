package pop2.tools;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * --selftest: can the program use what it needs? JavaFX, the original's files in its folder, the folder highres (one
 * picture loaded and smoothly shrunk), highres_sound (remastered sounds accepted), the sound output. Writes
 * SELFTEST.TXT into the program's folder; exit code 0 = all there.
 */
public final class SelfTest {

  private SelfTest() {
  }

  public static int run(Path folder) {
    final List<String> lines = new ArrayList<>();
    boolean ok = true;
    for (final String name : new String[] {"javafx.application.Application", "javafx.scene.image.WritableImage"}) {
      try {
        Class.forName(name);
        lines.add(name + " ok " + System.getProperty("javafx.runtime.version", ""));
      } catch (ClassNotFoundException | LinkageError failure) {
        ok = false;
        lines.add(name + " FAILED " + failure);
      }
    }
    final boolean originals = Files.exists(folder.resolve("POP2.EXE")) && Files.isDirectory(folder.resolve("DATA"));
    lines.add("folder " + folder + ", originals " + (originals ? "yes" : "no"));
    ok &= originals;
    try {
      final Path highRes = pop2.gfx.HighRes.findFolder(null, folder);
      if (highRes != null) {
        final Path picture = highRes.resolve("screens").resolve("panel_backdrop_96x128.png");
        final java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(picture.toFile());
        final boolean read = image != null;
        if (read) {
          final int[] pixels = image.getRGB(0, 0, image.getWidth(), image.getHeight(), null, 0, image.getWidth());
          pop2.gfx.Scaling.scaleSmoothly(pixels, image.getWidth(), image.getHeight(), 96, 128);
        }
        lines.add("highres " + highRes + ", picture read " + (read ? "yes" : "no"));
        ok &= read;
      } else {
        lines.add("highres: no folder");
      }
      final Path sounds = folder.resolve("highres_sound");
      final Path driver = folder.resolve("SOUND").resolve("SB.BIN");
      if (Files.isDirectory(sounds) && Files.isRegularFile(driver)) {
        final int accepted =
            pop2.sound.JavaSoundOutput.countRemastered(new pop2.sound.SoundBank(Files.readAllBytes(driver)), sounds);
        lines.add("highres_sound " + sounds + ": " + accepted + " remastered");
        ok &= accepted > 0;
      } else {
        lines.add("highres_sound: no folder or no SOUND\\SB.BIN");
      }
    } catch (IOException | RuntimeException failure) {
      ok = false;
      lines.add("folders FAILED " + failure);
    }
    try {
      // (as JavaSoundOutput: 48000 Hz stereo, else 44100 Hz)
      String opened = null;
      for (final int rate : new int[] {48000, 44100}) {
        final javax.sound.sampled.AudioFormat format = new javax.sound.sampled.AudioFormat(rate, 16, 2, true, false);
        final javax.sound.sampled.SourceDataLine line = javax.sound.sampled.AudioSystem.getSourceDataLine(format);
        try {
          line.open(format);
          line.close();
          opened = rate + " Hz stereo";
          break;
        } catch (javax.sound.sampled.LineUnavailableException | IllegalArgumentException failure) {
          opened = null;
        }
      }
      if (opened == null) {
        throw new javax.sound.sampled.LineUnavailableException("neither 48000 nor 44100 Hz stereo");
      }
      lines.add("sound output ok (" + opened + ")");
    } catch (javax.sound.sampled.LineUnavailableException | IllegalArgumentException failure) {
      lines.add("sound output: none (" + failure.getMessage() + ")");
    }
    lines.add(ok ? "ALL OK" : "MISSING");
    final String text = String.join("\n", lines) + "\n";
    try {
      Files.writeString(folder.resolve("SELFTEST.TXT"), text, StandardCharsets.UTF_8);
    } catch (IOException failure) {
      // (the text is printed anyway)
    }
    System.out.print(text);
    return ok ? 0 : 1;
  }
}
