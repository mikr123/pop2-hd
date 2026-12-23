package pop2.sound;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;

/**
 * The program's extension: sounds mixed instead of the original's one channel. Every sound number has its own channel,
 * so sounds of different kinds play at the same time and none blocks another ("hold" no longer matters):
 *
 * <ul>
 *   <li>a requested sound plays while at least one requests it, once however many request it; when it ends and is still
 *       requested, it starts again; when nothing requests it any more, a loop stops, a single sound plays to its end;
 *   <li>a direct sound (a hero, a click, a death ...) starts at once on its channel (again from the start if it already
 *       plays);
 *   <li>the variants of sound 28 (fights) take turns as in the original.
 * </ul>
 *
 * <p>With --original (or --sound-one-channel) the original's control (SoundControl) plays instead.
 */
public final class MixControl extends SoundControl {

  /**
   * Channel (sound number) -> end time (null: a loop), in the order the channels started.
   */
  private final Map<Integer, Double> until = new LinkedHashMap<>();

  /**
   * Channels started by a request.
   */
  private final BitSet byRequest = new BitSet();

  public MixControl(byte[] exe, SoundBank bank, DoubleSupplier clock, Output output) {
    super(exe, bank, clock, output);
  }

  private boolean isBusy(int channel) {
    if (!until.containsKey(channel)) {
      return false;
    }
    final Double end = until.get(channel);
    if (end != null && getTime() >= end) {
      until.remove(channel);
      byRequest.clear(channel);
      return false;
    }
    return true;
  }

  private void start(int channel, int number, boolean requested) {
    final SoundBank.Entry sound =
        number > 0 && number < SoundBank.SOUND_COUNT ? getBank().getSounds().get(number) : null;
    if (sound == null || sound.vocOffset() == 0) {
      return;
    }
    until.put(channel, sound.repeat() == 0 ? null : getTime() + sound.getSeconds() * sound.repeat());
    if (requested) {
      byRequest.set(channel);
    } else {
      byRequest.clear(channel);
    }
    log("play " + number);
    if (getOutput() != null) {
      getOutput().start(channel, number);
    }
  }

  private void stopChannel(int channel) {
    if (until.containsKey(channel)) {
      log("stop " + channel);
      until.remove(channel);
    }
    byRequest.clear(channel);
    if (getOutput() != null) {
      getOutput().stop(channel);
    }
  }

  @Override
  public int getPlaying() {
    for (final int channel : new ArrayList<>(until.keySet())) {
      if (isBusy(channel)) {
        return channel;
      }
    }
    return 0;
  }

  /**
   * A direct sound: at once, on its own channel.
   */
  @Override
  public void play(int number) {
    start(number, number, false);
  }

  @Override
  public void frame() {
    final List<Integer> requests = takeRequests();
    if (!requests.isEmpty()) {
      log("requests " + toListText(requests) + " playing " + until.size());
    }
    for (final int number : requests) {
      if (!isBusy(number)) {
        start(number, getVariant(number), true);
      }
    }
    // no longer requested: a loop stops (in channel order; halt only clears the bit just read)
    for (int channel = byRequest.nextSetBit(0); channel >= 0; channel = byRequest.nextSetBit(channel + 1)) {
      if (!requests.contains(channel) && isBusy(channel) && until.get(channel) == null) {
        stopChannel(channel);
      }
    }
  }

  @Override
  public void stopAll() {
    for (final int channel : new ArrayList<>(until.keySet())) {
      stopChannel(channel);
    }
    if (getOutput() != null) {
      getOutput().stopAll();
    }
    takeRequests();
  }
}
