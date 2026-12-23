package pop2.net;

import java.nio.BufferUnderflowException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;

/**
 * The messages of a two-player game, one UDP datagram each: a mark, the kind, then the values (big endian).
 */
sealed interface NetMessage {

  /**
   * First four bytes of every datagram ("P2NT"); other datagrams are ignored.
   */
  int MARK = 0x50324E54;

  /**
   * Largest datagram this game sends or reads.
   */
  int MAX_SIZE = 1400;

  /**
   * Part of the setup in one SetupPart.
   */
  int SETUP_PART_SIZE = 1200;

  /**
   * Most ticks of commands in one Inputs message.
   */
  int MAX_TICKS_PER_MESSAGE = 64;

  /**
   * Most commands of one deity in one tick.
   */
  int MAX_COMMANDS_PER_TICK = 16;

  /**
   * The joining computer asks to play.
   *
   * @param version the version of the setup format (SessionSetup.FORMAT_VERSION)
   * @param profile looks, experience and points of the joining player's deity
   */
  record Hello(int version, byte[] profile) implements NetMessage {

    public Hello {
      profile = profile.clone();
    }

    @Override
    public byte[] profile() {
      return profile.clone();
    }
  }

  /**
   * One part of the starting state (SessionSetup) the hosting computer sends. It is too big for one datagram.
   */
  record SetupPart(int partIndex, int partCount, byte[] bytes) implements NetMessage {

    public SetupPart {
      bytes = bytes.clone();
    }

    @Override
    public byte[] bytes() {
      return bytes.clone();
    }
  }

  /**
   * The joining computer confirms that it has the first partsInOrder parts of the setup; the host then sends the next
   * ones.
   */
  record SetupReceived(int partsInOrder) implements NetMessage {}

  /**
   * Commands of the sending computer's deity from firstTick on (one list per tick), what it has received, a check sum
   * and the values for the round trip time.
   *
   * @param currentTick the next tick the sender will compute
   * @param receivedUpTo the last tick up to which the sender has all commands of the receiver (-1: none)
   * @param firstTick the tick of the first list
   * @param commandsPerTick the commands of each tick from firstTick on
   * @param checksumTick a tick whose final state the sender has checked (-1: none)
   * @param checksum the shared check sum after that tick
   * @param sentMillis the sender's clock when sending (milliseconds, low 32 bits)
   * @param echoedMillis sentMillis of the last message the sender received
   * @param echoDelayMillis how long the sender held that before this message
   */
  record Inputs(
      int currentTick,
      int receivedUpTo,
      int firstTick,
      List<List<NetCommand>> commandsPerTick,
      int checksumTick,
      int checksum,
      int sentMillis,
      int echoedMillis,
      int echoDelayMillis)
      implements NetMessage {

    public Inputs {
      commandsPerTick = commandsPerTick.stream().map(List::copyOf).toList();
    }
  }

  /**
   * The sender leaves the game, so the other one need not wait until the connection times out.
   */
  record Goodbye() implements NetMessage {}

  /**
   * The number each kind of message has in its datagram, by which the receiver recognises it.
   */
  enum Kind {

    HELLO,
    SETUP_PART,
    SETUP_RECEIVED,
    INPUTS,
    GOODBYE
  }

  /**
   * The message as a datagram (ready to send: position 0, limit at its end).
   */
  static ByteBuffer encode(NetMessage message) {
    final ByteBuffer buffer = ByteBuffer.allocate(MAX_SIZE);
    buffer.putInt(MARK);
    switch (message) {
      case Hello hello -> {
        buffer.put((byte) Kind.HELLO.ordinal());
        buffer.putShort((short) hello.version());
        buffer.put((byte) hello.profile().length);
        buffer.put(hello.profile());
      }
      case SetupPart part -> {
        buffer.put((byte) Kind.SETUP_PART.ordinal());
        buffer.putShort((short) part.partIndex());
        buffer.putShort((short) part.partCount());
        buffer.putShort((short) part.bytes().length);
        buffer.put(part.bytes());
      }
      case SetupReceived received -> {
        buffer.put((byte) Kind.SETUP_RECEIVED.ordinal());
        buffer.putShort((short) received.partsInOrder());
      }
      case Inputs inputs -> encodeInputs(buffer, inputs);
      case Goodbye goodbye -> buffer.put((byte) Kind.GOODBYE.ordinal());
    }
    buffer.flip();
    return buffer;
  }

  private static void encodeInputs(ByteBuffer buffer, Inputs inputs) {
    buffer.put((byte) Kind.INPUTS.ordinal());
    buffer.putInt(inputs.currentTick());
    buffer.putInt(inputs.receivedUpTo());
    buffer.putInt(inputs.firstTick());
    buffer.put((byte) inputs.commandsPerTick().size());
    for (final List<NetCommand> commands : inputs.commandsPerTick()) {
      buffer.put((byte) commands.size());
      for (final NetCommand command : commands) {
        buffer.put((byte) command.code());
        buffer.put((byte) command.x());
        buffer.put((byte) command.y());
      }
    }
    buffer.putInt(inputs.checksumTick());
    buffer.putInt(inputs.checksum());
    buffer.putInt(inputs.sentMillis());
    buffer.putInt(inputs.echoedMillis());
    buffer.putInt(inputs.echoDelayMillis());
  }

  /**
   * The message in a received datagram, or null if it is not one of this game's (wrong mark, kind or length).
   */
  static NetMessage decode(ByteBuffer buffer) {
    try {
      if (buffer.getInt() != MARK) {
        return null;
      }
      final int kindIndex = Byte.toUnsignedInt(buffer.get());
      if (kindIndex >= Kind.values().length) {
        return null;
      }
      return switch (Kind.values()[kindIndex]) {
        case HELLO -> {
          final int version = Short.toUnsignedInt(buffer.getShort());
          final byte[] profile = new byte[Byte.toUnsignedInt(buffer.get())];
          buffer.get(profile);
          yield new Hello(version, profile);
        }
        case SETUP_PART -> {
          final int partIndex = Short.toUnsignedInt(buffer.getShort());
          final int partCount = Short.toUnsignedInt(buffer.getShort());
          final byte[] bytes = new byte[Short.toUnsignedInt(buffer.getShort())];
          buffer.get(bytes);
          yield new SetupPart(partIndex, partCount, bytes);
        }
        case SETUP_RECEIVED -> new SetupReceived(Short.toUnsignedInt(buffer.getShort()));
        case INPUTS -> decodeInputs(buffer);
        case GOODBYE -> new Goodbye();
      };
    } catch (BufferUnderflowException | IllegalArgumentException damaged) {
      return null;
    }
  }

  private static Inputs decodeInputs(ByteBuffer buffer) {
    final int currentTick = buffer.getInt();
    final int receivedUpTo = buffer.getInt();
    final int firstTick = buffer.getInt();
    final int tickCount = Byte.toUnsignedInt(buffer.get());
    final List<List<NetCommand>> commandsPerTick = new ArrayList<>();
    for (int tick = 0; tick < tickCount; tick++) {
      final int commandCount = Byte.toUnsignedInt(buffer.get());
      final List<NetCommand> commands = new ArrayList<>();
      for (int index = 0; index < commandCount; index++) {
        commands.add(
            new NetCommand(
                Byte.toUnsignedInt(buffer.get()), Byte.toUnsignedInt(buffer.get()), Byte.toUnsignedInt(buffer.get())));
      }
      commandsPerTick.add(commands);
    }
    return new Inputs(
        currentTick,
        receivedUpTo,
        firstTick,
        commandsPerTick,
        buffer.getInt(),
        buffer.getInt(),
        buffer.getInt(),
        buffer.getInt(),
        buffer.getInt());
  }
}
