package pop2.logic;

/**
 * A part of the game state that is kept as objects with fields and not as bytes. It knows where and how the original
 * stores it, so a saved game can be read and written, and faults of the original that look at a wrong place in memory
 * still find the bytes they found there.
 */
interface MemoryPart {

  /**
   * The address of its first byte in the original's memory.
   */
  int getStart();

  /**
   * How many bytes it takes there.
   */
  int getSize();

  void read(MemoryImage image);

  void write(MemoryImage image);

  default boolean isCovering(int address) {
    return address >= getStart() && address < getStart() + getSize();
  }

  /**
   * The part alone, as the original stores it.
   */
  default byte[] toBytes() {
    final byte[] bytes = new byte[getSize()];
    write(new MemoryImage(bytes, 0));
    return bytes;
  }

  /**
   * The byte the original has at this address.
   */
  default int getByte(int address) {
    return Bits.unsignedByte(toBytes()[address - getStart()]);
  }

  /**
   * Changes the byte the original has at this address.
   */
  default void setByte(int address, int value) {
    final byte[] bytes = toBytes();
    bytes[address - getStart()] = (byte) value;
    read(new MemoryImage(bytes, 0));
  }
}
