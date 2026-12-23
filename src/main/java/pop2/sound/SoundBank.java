package pop2.sound;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import pop2.logic.Bits;

/**
 * The sounds of the sound driver SOUND/SB.BIN, decoded.
 *
 * <p>58 sound numbers (table at 0x584, 8 bytes each: VOC offset, VOC length, repeat count, rate in Hz). Several numbers
 * share one recording at different rates. Repeat count: 1 once, 2 twice, 0 loops until stopped. The card gets the time
 * constant 256 - 1,000,000 / rate, so the real rate is 1,000,000 / (1,000,000 / rate). Data: 4-bit ADPCM with a
 * reference byte (Creative format).
 */
public final class SoundBank {

  static final int SOUND_COUNT = 58;
  private static final int TABLE = 0x584;

  /**
   * The data block of a VOC file starts 0x20 bytes after the file.
   */
  private static final int VOC_DATA = 0x20;

  /**
   * The 8-bit sample of silence; the low four bits of a byte.
   */
  private static final int SAMPLE_MIDDLE = 0x80;

  private static final int LOW_NIBBLE = 0x0F;

  private final List<Entry> sounds = new ArrayList<>();

  public SoundBank(byte[] driver) {
    final Map<Integer, Decoded> decoded = new HashMap<>();
    for (int number = 0; number < SOUND_COUNT; number++) {
      final int entry = TABLE + 8 * number;
      final int vocOffset = Bits.wordLittleEndian(driver, entry);
      final int length = Bits.wordLittleEndian(driver, entry + 2);
      final int repeat = Bits.wordLittleEndian(driver, entry + 4);
      final int rate = Bits.wordLittleEndian(driver, entry + 6);
      Decoded recording = new Decoded(new int[0], new int[0]);
      if (vocOffset != 0 && rate != 0) {
        // the driver plays the data block: 0x20 bytes after the VOC start, length - 0x21 bytes (header and end mark
        // skipped)
        recording =
            decoded.computeIfAbsent(
                vocOffset,
                offset -> decodeAdpcm4(driver, offset + VOC_DATA, Math.min(driver.length, offset + length - 1)));
      }
      sounds.add(Entry.of(vocOffset, repeat, rate, recording));
    }
  }

  /**
   * Creative 4-bit ADPCM with reference byte -> samples (8-bit range scaled by 128, -16384..16256). The first byte is
   * the starting 8-bit sample; then two 4-bit codes per byte (high half first): bit 3 sign, bits 0-2 size, added as
   * size << step; the step (0..3) grows after a code of 5 or more and shrinks after a zero code.
   */
  private static Decoded decodeAdpcm4(byte[] data, int start, int end) {
    if (end <= start) {
      return new Decoded(new int[0], new int[0]);
    }
    final int[] samples = new int[1 + 2 * (end - start - 1)];
    final int[] stepSizes = new int[samples.length];
    final int reference = (Bits.unsignedByte(data[start]) - SAMPLE_MIDDLE) << 7;
    int prediction = reference;
    int step = 0;
    samples[0] = reference;
    int count = 1;
    for (int position = start + 1; position < end; position++) {
      final int value = Bits.unsignedByte(data[position]);
      for (final int code : new int[] {value >> 4, value & LOW_NIBBLE}) {
        final int size = code & 7;
        final int difference = size << (7 + step);
        stepSizes[count] = 1 << (7 + step);
        prediction = (code & 8) != 0 ? prediction - difference : prediction + difference;
        prediction = Math.max(-16384, Math.min(16256, prediction));
        if (size >= 5 && step < 3) {
          step++;
        } else if (size == 0 && step > 0) {
          step--;
        }
        samples[count++] = prediction;
      }
    }
    return new Decoded(samples, stepSizes);
  }

  /**
   * A decoded recording: its samples and, for each, the step size of its 4-bit code (0: the exact first sample).
   */
  private record Decoded(int[] samples, int[] stepSizes) {
  }

  /**
   * One sound number: its offset in the driver, repeat count (0: loop), samples, how coarsely each sample is rounded
   * (the step size of its 4-bit code) and real rate (Hz).
   */
  public record Entry(int vocOffset, int repeat, int[] samples, int[] stepSizes, double realRate) {

    /**
     * An entry of the driver's table; the rate as the driver programs the DSP: time constant 256 - 1,000,000 / rate, so
     * the real rate is 1,000,000 / (256 - time constant).
     */
    private static Entry of(int vocOffset, int repeat, int rate, Decoded recording) {
      final int timeConstant = rate != 0 ? Bits.unsignedByte(256 - 1000000 / rate) : 0;
      return new Entry(
          vocOffset,
          repeat,
          recording.samples(),
          recording.stepSizes(),
          rate != 0 ? 1000000.0 / (256 - timeConstant) : 0);
    }

    /**
     * Length of one pass in seconds.
     */
    public double getSeconds() {
      return realRate != 0 ? samples.length / realRate : 0.0;
    }
  }

  public List<Entry> getSounds() {
    return sounds;
  }
}
