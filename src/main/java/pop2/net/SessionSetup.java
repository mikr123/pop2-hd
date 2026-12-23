package pop2.net;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.DeflaterOutputStream;
import java.util.zip.InflaterInputStream;
import pop2.logic.GameSnapshot;

/**
 * What the hosting computer sends before a two-player game starts: which deity it plays, the delay of local commands,
 * the active corrections of the original's bugs, and the whole starting state. Sent compressed (Deflate).
 *
 * @param hostDeity the deity of the hosting computer (1 or 2); the joining computer plays the other one
 * @param inputDelay ticks between entering a command and its tick (the same on both computers)
 * @param fixes the active corrections (Fixes); both computers must use the same
 * @param snapshot the game at tick 0
 */
public record SessionSetup(int hostDeity, int inputDelay, Set<Integer> fixes, GameSnapshot snapshot) {

  /**
   * Version of this format; a computer with another version is refused.
   */
  static final int FORMAT_VERSION = 12;

  private static final int COMMAND_VALUES = 3;

  public SessionSetup {
    fixes = Set.copyOf(fixes);
  }

  /**
   * The deity of the joining computer.
   */
  int getJoinerDeity() {
    return 3 - hostDeity;
  }

  /**
   * The setup as compressed bytes. A finished level (snapshot with a result) cannot be sent.
   */
  byte[] encode() {
    if (snapshot.result() != null) {
      throw new IllegalArgumentException("a finished level cannot start a two-player game");
    }
    final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
    try (DataOutputStream out = new DataOutputStream(new DeflaterOutputStream(bytes))) {
      out.writeInt(FORMAT_VERSION);
      out.writeByte(hostDeity);
      out.writeByte(inputDelay);
      out.writeShort(fixes.size());
      for (final int fix : new TreeSet<>(fixes)) {
        out.writeShort(fix);
      }
      writeBytes(out, snapshot.memory());
      for (final int slotValue : snapshot.slots()) {
        out.writeInt(slotValue);
      }
      for (final List<int[]> commands : snapshot.queuedCommands()) {
        out.writeShort(commands.size());
        for (final int[] command : commands) {
          for (int index = 0; index < COMMAND_VALUES; index++) {
            out.writeInt(command[index]);
          }
        }
      }
      out.writeByte(snapshot.loser());
      final int[] farmBuffer = snapshot.farmBuffer();
      out.writeShort(farmBuffer.length);
      for (final int entry : farmBuffer) {
        out.writeInt(entry);
      }
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
    return bytes.toByteArray();
  }

  /**
   * The setup from the bytes of encode().
   */
  static SessionSetup decode(byte[] encoded) {
    try (DataInputStream in = new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(encoded)))) {
      final int version = in.readInt();
      if (version != FORMAT_VERSION) {
        throw new IOException("setup format " + version + ", expected " + FORMAT_VERSION);
      }
      final int hostDeity = in.readUnsignedByte();
      final int inputDelay = in.readUnsignedByte();
      final Set<Integer> fixes = new TreeSet<>();
      final int fixCount = in.readUnsignedShort();
      for (int index = 0; index < fixCount; index++) {
        fixes.add(in.readUnsignedShort());
      }
      final byte[] memory = readBytes(in);
      final int[] slots = new int[2 * COMMAND_VALUES];
      for (int index = 0; index < slots.length; index++) {
        slots[index] = in.readInt();
      }
      final List<List<int[]>> queuedCommands = new ArrayList<>();
      for (int deity = 1; deity <= 2; deity++) {
        final List<int[]> commands = new ArrayList<>();
        final int commandCount = in.readUnsignedShort();
        for (int index = 0; index < commandCount; index++) {
          commands.add(new int[] {in.readInt(), in.readInt(), in.readInt()});
        }
        queuedCommands.add(commands);
      }
      final int loser = in.readUnsignedByte();
      final int[] farmBuffer = new int[in.readUnsignedShort()];
      for (int index = 0; index < farmBuffer.length; index++) {
        farmBuffer[index] = in.readInt();
      }
      final GameSnapshot snapshot = new GameSnapshot(memory, slots, queuedCommands, null, loser, farmBuffer);
      return new SessionSetup(hostDeity, inputDelay, fixes, snapshot);
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
  }

  private static void writeBytes(DataOutputStream out, byte[] values) throws IOException {
    out.writeInt(values.length);
    out.write(values);
  }

  private static byte[] readBytes(DataInputStream in) throws IOException {
    final byte[] values = new byte[in.readInt()];
    in.readFully(values);
    return values;
  }
}
