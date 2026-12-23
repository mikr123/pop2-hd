package pop2.sound;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.DoubleSupplier;
import java.util.stream.Collectors;
import pop2.logic.Bits;
import pop2.logic.ExeSegment;

/**
 * The game's sound control as in the original (runtime segment 1DF1, offsets 0x81 / 0x113 / 0xDC), over a one-channel
 * driver model.
 *
 * <p>Per sound number a byte "requested", a byte "hold" and a variant group (read from POP2.EXE, segment 0x1C4F +
 * 0x208, 4 bytes each; the groups at + 0x2F0):
 *
 * <ul>
 *   <li>direct play (34 places in the game): not while a sound with "hold" plays;
 *   <li>requests: during a frame the game requests sounds; after the frame the lowest requested number plays, unless it
 *       is the one already playing. With no request the playing sound is stopped, unless the <i>next</i> number's hold
 *       byte is set (the original looks one entry too far);
 *   <li>sound 28 has 6 variants that play in turn (28, 29, 30, 31, 32, 32).
 * </ul>
 *
 * <p>The clock gives the time in seconds; the output plays (null: a silent log).
 */
public class SoundControl {

  private final SoundBank bank;
  private final DoubleSupplier clock;
  private final Output output;
  private final byte[] table;
  private final int[][] groups = new int[4][6];

  /**
   * The events (time, text): "play n", "stop n", "blocked n held", "requests a, b last c".
   */
  private final List<Entry> log = new ArrayList<>();

  /**
   * In the sound segment: the table of the sounds (4 bytes each, read on beyond the last), the groups (4 x 6 words).
   */
  private static final int SOUND_TABLE = 0x208;

  private static final int TABLE_TAIL = 0x60;
  private static final int GROUP_TABLE = 0x2F0;

  /**
   * No sound played last.
   */
  private static final int NO_SOUND = 0xFF;

  private int playing;
  private double until;
  private int last = NO_SOUND;

  public SoundControl(byte[] exe, SoundBank bank, DoubleSupplier clock, Output output) {
    this.bank = bank;
    this.clock = clock;
    this.output = output;
    final int base = ExeSegment.SOUND.getFileOffset(exe);
    table = new byte[4 * SoundBank.SOUND_COUNT + TABLE_TAIL];
    System.arraycopy(exe, base + SOUND_TABLE, table, 0, table.length);
    for (int group = 0; group < 4; group++) {
      for (int index = 0; index < 6; index++) {
        final int offset = base + GROUP_TABLE + 12 * group + 2 * index;
        groups[group][index] = Bits.wordLittleEndian(exe, offset);
      }
    }
  }

  /**
   * The clock in seconds.
   */
  final double getTime() {
    return clock.getAsDouble();
  }

  final void log(String text) {
    log.add(new Entry(getTime(), text));
  }

  // -- the driver model ---------------------------------------------------------------------------------------------

  /**
   * The sound playing (0: none).
   */
  int getPlaying() {
    if (playing != 0 && until != 0 && getTime() >= until) {
      playing = 0;
    }
    return playing;
  }

  private void start(int number) {
    final SoundBank.Entry sound = number > 0 && number < SoundBank.SOUND_COUNT ? bank.getSounds().get(number) : null;
    if (sound == null || sound.vocOffset() == 0) {
      return;
    }
    playing = number;
    until = sound.repeat() == 0 ? 0.0 : getTime() + sound.getSeconds() * sound.repeat();
    log("play " + number);
    if (output != null) {
      output.start(0, number);
    }
  }

  private void stop() {
    log("stop " + playing);
    playing = 0;
    if (output != null) {
      output.stop(0);
    }
  }

  private final boolean isHeld(int number) {
    final int index = 4 * number + 1;
    return index < table.length && table[index] != 0;
  }

  /**
   * The variant of a requested sound (sound 28: its group in turn).
   */
  final int getVariant(int number) {
    final int group = Bits.unsignedByte(table[4 * number + 2]);
    if (group == 0) {
      return number;
    }
    int rotation = Bits.unsignedByte(table[4 * number + 3]);
    final int variant = groups[group - 1][rotation / 2] / 4;
    rotation += 2;
    table[4 * number + 3] = (byte) (rotation == 12 ? 0 : rotation);
    return variant;
  }

  /**
   * The requests of the frame (cleared), lowest first.
   */
  final List<Integer> takeRequests() {
    final List<Integer> requests = new ArrayList<>();
    for (int number = 0; number < SoundBank.SOUND_COUNT; number++) {
      if (table[4 * number] != 0) {
        table[4 * number] = 0;
        requests.add(number);
      }
    }
    return requests;
  }

  /**
   * The numbers with commas between them.
   */
  static String toListText(List<Integer> numbers) {
    return numbers.stream().map(String::valueOf).collect(Collectors.joining(", "));
  }

  // -- the game's functions -----------------------------------------------------------------------------------------

  /**
   * Direct play (0x81): not while a sound with "hold" is playing.
   */
  public void play(int number) {
    final int current = getPlaying();
    if (current != 0 && isHeld(current)) {
      log("blocked " + number + " " + current);
      return;
    }
    start(number);
  }

  public void request(int number) {
    if (0 <= number && number < SoundBank.SOUND_COUNT) {
      table[4 * number] = (byte) (table[4 * number] + 1);
    }
  }

  /**
   * After a frame (0x113): the lowest requested sound plays.
   */
  public void frame() {
    final List<Integer> requests = takeRequests();
    if (!requests.isEmpty()) {
      log("requests " + toListText(requests) + " last " + last);
    }
    if (getPlaying() == 0) {
      last = NO_SOUND;
    }
    if (requests.isEmpty()) {
      if (last != NO_SOUND && !isHeld(last + 1)) { // (one entry too far, as the original)
        stop();
      }
      return;
    }
    final int first = requests.get(0);
    if (first == last) {
      return;
    }
    last = first;
    start(getVariant(first));
  }

  /**
   * 0xDC: stop and forget all requests.
   */
  public void stopAll() {
    stop();
    takeRequests();
  }

  /**
   * The game logic's events (pop2.logic.Sound): "play" or "request".
   */
  public final void event(String kind, int number) {
    if (kind.equals("play")) {
      play(number);
    } else {
      request(number);
    }
  }

  /**
   * The part that makes the sounds audible. SoundControl decides what plays when; without an output everything works
   * silently, as in the tests. One channel per number (the original's control uses channel 0 only).
   */
  public interface Output {

    void start(int channel, int sound);

    void stop(int channel);

    void stopAll();
  }

  /**
   * One line of the sound log: when, and what happened.
   */
  public record Entry(double time, String text) {

    /**
     * The time with three decimals and the text.
     */
    @Override
    public String toString() {
      return String.format(Locale.ROOT, "%.3f %s", time, text);
    }
  }

  SoundBank getBank() {
    return bank;
  }

  Output getOutput() {
    return output;
  }

  public List<Entry> getLog() {
    return log;
  }
}
