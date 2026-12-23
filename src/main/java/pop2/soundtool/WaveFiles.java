package pop2.soundtool;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import javax.sound.sampled.AudioFileFormat;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;

/**
 * Writes the finished sounds as WAV files (16 bit, one channel).
 */
final class WaveFiles {

  private static final int FULL_SCALE = 32767;
  private static final int BITS = 16;

  private WaveFiles() {
  }

  /**
   * Samples from -1 to 1 (louder ones are cut off).
   */
  static void write(Path file, float[] samples, int rate) throws IOException {
    final ByteBuffer bytes = ByteBuffer.allocate(2 * samples.length).order(ByteOrder.LITTLE_ENDIAN);
    for (final float sample : samples) {
      bytes.putShort((short) Math.max(-FULL_SCALE - 1, Math.min(FULL_SCALE, Math.rint(sample * FULL_SCALE))));
    }
    Files.createDirectories(file.toAbsolutePath().getParent());
    final Path unfinished = file.resolveSibling(file.getFileName() + ".part");
    try (AudioInputStream stream =
        new AudioInputStream(
            new ByteArrayInputStream(bytes.array()), new AudioFormat(rate, BITS, 1, true, false), samples.length)) {
      AudioSystem.write(stream, AudioFileFormat.Type.WAVE, unfinished.toFile());
    }
    Files.move(unfinished, file, StandardCopyOption.REPLACE_EXISTING);
  }
}
