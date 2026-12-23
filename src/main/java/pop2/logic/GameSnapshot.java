package pop2.logic;

import java.util.List;
import java.util.zip.CRC32C;

/**
 * A copy of everything the game logic needs to go on from one tick: the data segment and the few values the Java port
 * keeps outside it. Taken by {@link Game#takeSnapshot()}, put back by {@link Game#restoreSnapshot(GameSnapshot)}; used
 * to go back a few ticks (rollback) and to start a second game from the same point (two-player game).
 *
 * @param memory the 64 KB data segment
 * @param slots the command slots (command, x, y) of deity 1 and 2, six values
 * @param queuedCommands the commands waiting for a free slot, per deity (index 0 deity 1)
 * @param result the result once the level has ended, else null
 * @param loser the deity without people the object simulation found (0: none yet)
 * @param farmBuffer the new-farmland buffer of the tables segment (the original reads older entries from it)
 */
public record GameSnapshot(
    byte[] memory, int[] slots, List<List<int[]>> queuedCommands, Game.Result result, int loser, int[] farmBuffer) {

  public GameSnapshot {
    memory = memory.clone();
    slots = slots.clone();
    farmBuffer = farmBuffer.clone();
    queuedCommands = queuedCommands.stream().map(commands -> commands.stream().map(int[]::clone).toList()).toList();
  }

  @Override
  public byte[] memory() {
    return memory.clone();
  }

  @Override
  public int[] slots() {
    return slots.clone();
  }

  @Override
  public int[] farmBuffer() {
    return farmBuffer.clone();
  }

  /**
   * Copies the data segment into the given one (without another copy in between).
   */
  void copyMemoryTo(GameState target) {
    target.loadImage(memory);
  }

  /**
   * Copies the data segment into the given one, but keeps the target's screen values (this computer's view, tools and
   * deity).
   */
  void copySharedMemoryTo(GameState target) {
    target.loadSharedImage(memory);
  }

  /**
   * Check sum of the shared game: the data segment without the screen values, the command slots and queues, the loser,
   * the new-farmland buffer. Two computers in one game must have the same value after the same tick.
   */
  public int getSharedChecksum() {
    final CRC32C checksum = new CRC32C();
    checksum.update(GameState.toSharedImage(memory));
    for (final int value : slots) {
      updateWithInt(checksum, value);
    }
    for (final List<int[]> commands : queuedCommands) {
      updateWithInt(checksum, commands.size());
      for (final int[] command : commands) {
        for (final int value : command) {
          updateWithInt(checksum, value);
        }
      }
    }
    updateWithInt(checksum, loser);
    for (final int entry : farmBuffer) {
      updateWithInt(checksum, entry);
    }
    return (int) checksum.getValue();
  }

  private static void updateWithInt(CRC32C checksum, int value) {
    checksum.update(value);
    checksum.update(value >> Byte.SIZE);
    checksum.update(value >> (2 * Byte.SIZE));
    checksum.update(value >> (3 * Byte.SIZE));
  }
}
