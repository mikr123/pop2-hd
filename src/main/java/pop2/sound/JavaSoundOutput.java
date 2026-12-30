package pop2.sound;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.SourceDataLine;
import javax.sound.sampled.UnsupportedAudioFileException;
import pop2.logic.Bits;

/**
 * Plays the decoded sounds through javax.sound: a small mixer of its own, one channel per number (the original's
 * control uses channel 0 only), 48000 Hz stereo 16 bit (44100 Hz when the card does not take 48000).
 *
 * <p>The sound is as clean as the sounds allow: every sound is brought to the card's rate band-limited (Resampler), a
 * looping sound filtered across its seam; the channels are mixed in floating point and kept under full scale by a soft
 * limiter instead of hard clipping.
 *
 * <p>remasterFolder: a folder with remastered sounds (sound_NN.wav, made by {@code pop2.soundtool.SoundRemaster}); a
 * sound found there is played instead of the original, at the original's length (checked: otherwise the original).
 */
public final class JavaSoundOutput implements SoundControl.Output {

  /**
   * Rates tried, best first.
   */
  private static final int[] RATES = {48000, 44100};

  private static final int BLOCK = 512;

  /**
   * The soft limiter: up to this level (of full scale) the mix passes unchanged, above it bends smoothly toward full
   * scale.
   */
  private static final double LIMIT_KNEE = 0.85;

  /**
   * The line's buffer in frames (about 46 ms).
   */
  private static final int LINE_FRAMES = 2048;

  private final SoundBank bank;
  private final Path remasterFolder;
  private final double mixVolume;
  private final int rate;
  private final SourceDataLine line;
  private final Map<Integer, float[]> cache = new java.util.concurrent.ConcurrentHashMap<>();
  private final Map<Integer, Voice> voices = new java.util.TreeMap<>();

  /**
   * Remastered sounds used and the ones rejected (number and reason).
   */
  private final List<Integer> remastered = java.util.Collections.synchronizedList(new ArrayList<>());

  private final List<String> rejected = java.util.Collections.synchronizedList(new ArrayList<>());

  /**
   * volume: 1.0 for the original's one channel, 0.7 when several play at once (some headroom).
   */
  public JavaSoundOutput(SoundBank bank, Path remasterFolder, double volume) throws LineUnavailableException {
    this.bank = bank;
    this.remasterFolder = remasterFolder;
    this.mixVolume = volume;
    SourceDataLine opened = null;
    int openedRate = 0;
    LineUnavailableException last = null;
    for (final int candidate : RATES) {
      final AudioFormat format = new AudioFormat(candidate, 16, 2, true, false);
      try {
        final SourceDataLine candidateLine = AudioSystem.getSourceDataLine(format);
        candidateLine.open(format, 4 * LINE_FRAMES);
        opened = candidateLine;
        openedRate = candidate;
        break;
      } catch (LineUnavailableException | IllegalArgumentException failure) {
        last =
            failure instanceof LineUnavailableException unavailable
                ? unavailable
                : new LineUnavailableException(failure.getMessage());
      }
    }
    if (opened == null) {
      throw last;
    }
    line = opened;
    rate = openedRate;
    line.start();
    // every sound made ready in the background, so that its first play does not wait for the filter
    final Thread prepare =
        new Thread(
            () -> {
              for (int number = 0; number < SoundBank.SOUND_COUNT; number++) {
                final SoundBank.Entry sound = bank.getSounds().get(number);
                if (sound.vocOffset() != 0 && sound.samples().length > 0) {
                  getSamples(number);
                }
              }
            },
            "pop2-sound-prepare");
    prepare.setDaemon(true);
    prepare.setPriority(Thread.MIN_PRIORITY);
    prepare.start();
    final Thread mixer = new Thread(this::mixLoop, "pop2-sound");
    mixer.setDaemon(true);
    mixer.start();
  }

  private void mixLoop() {
    final byte[] buffer = new byte[4 * BLOCK];
    final double[] sum = new double[BLOCK];
    while (true) {
      java.util.Arrays.fill(sum, 0.0);
      synchronized (voices) {
        for (final var iterator = voices.values().iterator(); iterator.hasNext(); ) {
          final Voice voice = iterator.next();
          for (int index = 0; index < BLOCK; index++) {
            if (!voice.isContinuing()) {
              break;
            }
            sum[index] += voice.next() * mixVolume;
          }
          if (voice.isFinished()) {
            iterator.remove();
          }
        }
      }
      for (int index = 0; index < BLOCK; index++) {
        final int value = limit(sum[index]);
        for (int channel = 0; channel < 2; channel++) { // (stereo: both channels alike)
          buffer[4 * index + 2 * channel] = (byte) value;
          buffer[4 * index + 2 * channel + 1] = (byte) (value >> 8);
        }
      }
      line.write(buffer, 0, buffer.length); // (blocks while the line is full: the pace of the card)
    }
  }

  /**
   * The soft limiter: below the knee unchanged, above it toward full scale along a tanh curve (no hard clipping),
   * rounded to 16 bit.
   */
  static int limit(double value) {
    final double knee = LIMIT_KNEE * 32767.0;
    final double magnitude = Math.abs(value);
    double out = value;
    if (magnitude > knee) {
      final double room = 32767.0 - knee;
      out = Math.signum(value) * (knee + room * Math.tanh((magnitude - knee) / room));
    }
    return (int) Math.max(-32768, Math.min(32767, Math.rint(out)));
  }

  /**
   * The rate the line was opened with.
   */
  public int getRate() {
    return rate;
  }

  private float[] getSamples(int number) {
    return cache.computeIfAbsent(
        number,
        key -> {
          final float[] clean = resampleRemastered(remasterFolder, bank, key, rate, rejected);
          if (clean != null) {
            remastered.add(key);
            return clean;
          }
          return resampleOriginal(bank.getSounds().get(key), rate);
        });
  }

  /**
   * A sound that repeats (loops or plays more than once) is filtered across its seam.
   */
  private static boolean isRepeating(SoundBank.Entry sound) {
    return sound.repeat() != 1;
  }

  /**
   * The decoded sound at `targetRate`, band-limited (16-bit scale: the decoded value times 2).
   */
  static float[] resampleOriginal(SoundBank.Entry sound, int targetRate) {
    final float[] source = new float[sound.samples().length];
    for (int index = 0; index < source.length; index++) {
      source[index] = 2f * sound.samples()[index];
    }
    if (sound.realRate() == 0 || source.length == 0) {
      return new float[0];
    }
    final int count = (int) Math.round(source.length * targetRate / sound.realRate());
    return Resampler.resample(source, sound.realRate(), targetRate, count, isRepeating(sound));
  }

  /**
   * The remastered sound at `targetRate`, or null: its channels averaged, taken as it is when it already has that rate,
   * else band-limited; cut or filled with silence to the original's length.
   */
  static float[] resampleRemastered(
      Path remasterFolder, SoundBank bank, int number, int targetRate, List<String> rejected) {
    final Wave wave = readRemastered(remasterFolder, bank, number, rejected);
    if (wave == null) {
      return null;
    }
    final SoundBank.Entry sound = bank.getSounds().get(number);
    final int count = (int) Math.rint(sound.getSeconds() * targetRate);
    if ((int) wave.rate() == targetRate) {
      return java.util.Arrays.copyOf(wave.samples(), count);
    }
    return Resampler.resample(wave.samples(), wave.rate(), targetRate, count, isRepeating(sound));
  }

  /**
   * A remastered sound as read from its file: its channels averaged into one, and its rate.
   */
  private record Wave(float[] samples, double rate) {
  }

  private static Wave readRemastered(Path remasterFolder, SoundBank bank, int number, List<String> rejected) {
    if (remasterFolder == null) {
      return null;
    }
    final Path path = remasterFolder.resolve(String.format("sound_%02d.wav", number));
    if (!Files.isRegularFile(path)) {
      return null;
    }
    final SoundBank.Entry sound = bank.getSounds().get(number);
    try (AudioInputStream stream = AudioSystem.getAudioInputStream(new File(path.toString()))) {
      final AudioFormat format = stream.getFormat();
      final int channels = format.getChannels();
      final double rate = format.getSampleRate();
      if (format.getSampleSizeInBits() != 16 || rate <= 0) {
        throw new IOException("not 16-bit");
      }
      final byte[] raw = stream.readAllBytes();
      final boolean bigEndian = format.isBigEndian();
      final int frames = raw.length / (2 * channels);
      final float[] samples = new float[frames];
      for (int frame = 0; frame < frames; frame++) {
        int total = 0;
        for (int channel = 0; channel < channels; channel++) {
          final int offset = 2 * (frame * channels + channel);
          total +=
              bigEndian
                  ? (short) (Bits.unsignedByte(raw[offset]) << 8 | Bits.unsignedByte(raw[offset + 1]))
                  : (short) (Bits.unsignedByte(raw[offset + 1]) << 8 | Bits.unsignedByte(raw[offset]));
        }
        samples[frame] = total / (float) channels;
      }
      final double seconds = frames / rate;
      if (Math.abs(seconds - sound.getSeconds()) > 0.05 * sound.getSeconds() + 0.01) {
        throw new IOException(String.format("length %.3f s instead of %.3f s", seconds, sound.getSeconds()));
      }
      return new Wave(samples, rate);
    } catch (IOException | UnsupportedAudioFileException failure) {
      rejected.add(number + ": " + failure.getMessage());
      return null;
    }
  }

  /**
   * How many of the sounds the folder has as accepted remastered sounds.
   */
  public static int countRemastered(SoundBank bank, Path remasterFolder) {
    int count = 0;
    for (int number = 0; number < SoundBank.SOUND_COUNT; number++) {
      if (readRemastered(remasterFolder, bank, number, new ArrayList<>()) != null) {
        count++;
      }
    }
    return count;
  }

  @Override
  public void start(int channel, int sound) {
    final float[] data = getSamples(sound);
    final int repeat = bank.getSounds().get(sound).repeat();
    synchronized (voices) {
      voices.put(channel, new Voice(data, repeat == 0 ? -1 : repeat - 1));
    }
  }

  @Override
  public void stop(int channel) {
    synchronized (voices) {
      voices.remove(channel);
    }
  }

  @Override
  public void stopAll() {
    synchronized (voices) {
      voices.clear();
    }
  }

  /**
   * A sound that is being played on a channel: its samples, how far it has come, and how often it is still to be
   * repeated (-1: until stopped).
   */
  private static final class Voice {

    private final float[] samples;
    private int position;
    private int loopsLeft;

    Voice(float[] samples, int loopsLeft) {
      this.samples = samples;
      this.loopsLeft = loopsLeft;
    }

    /**
     * Is there a next sample? At the end the sound starts again while passes are left (one pass used).
     */
    private boolean isContinuing() {
      if (position >= samples.length) {
        if (loopsLeft == 0 || samples.length == 0) {
          return false;
        }
        if (loopsLeft > 0) {
          loopsLeft--;
        }
        position = 0;
      }
      return true;
    }

    /**
     * The next sample (after isContinuing()).
     */
    float next() {
      return samples[position++];
    }

    /**
     * Played to its end with no pass left.
     */
    private boolean isFinished() {
      return position >= samples.length && loopsLeft == 0;
    }
  }
}
