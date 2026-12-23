package pop2.logic;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * A piece of the original's memory, read or written from front to back. With it the classes of the game state turn
 * their fields into the bytes of a saved game and back. Numbers are stored with the low byte first.
 */
final class MemoryImage {

  private static final int NO_EFFECT = -1;

  private final ByteBuffer bytes;

  /**
   * Reads and writes these bytes, beginning at the place start.
   */
  MemoryImage(byte[] bytes, int start) {
    this.bytes = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).position(start);
  }

  /**
   * Goes on at this place, counted from the start of the bytes.
   */
  MemoryImage at(int place) {
    bytes.position(place);
    return this;
  }

  int readByte() {
    return Byte.toUnsignedInt(bytes.get());
  }

  int readWord() {
    return Short.toUnsignedInt(bytes.getShort());
  }

  int readSignedWord() {
    return bytes.getShort();
  }

  /**
   * A number of 32 bits.
   */
  long readDword() {
    return Integer.toUnsignedLong(bytes.getInt());
  }

  /**
   * An object, stored as its address (0: none).
   */
  GameObject readObject(GameState gameState) {
    return gameState.getObject(readWord());
  }

  Figure readFigure(GameState gameState) {
    return gameState.getFigure(readWord());
  }

  /**
   * An effect, stored as its distance from the first one.
   */
  Effect readEffect(GameState gameState) {
    return gameState.getEffect(readWord());
  }

  /**
   * An effect, or null for a negative number.
   */
  Effect readEffectOrNull(GameState gameState) {
    final int place = readSignedWord();
    return place < 0 ? null : gameState.getEffect(place);
  }

  /**
   * A piece of a wall, stored as its distance from the first one.
   */
  WallPiece readWallPiece(GameState gameState) {
    return gameState.getWallPiece(readWord());
  }

  /**
   * A cell, stored as x and y in one byte each.
   */
  CellPoint readCellPoint() {
    return new CellPoint(readByte(), readByte());
  }

  void writeByte(int value) {
    bytes.put((byte) value);
  }

  void writeWord(int value) {
    bytes.putShort((short) value);
  }

  void writeDword(long value) {
    bytes.putInt((int) value);
  }

  void writeObject(GameObject object) {
    writeWord(object.getAddress());
  }

  void writeEffect(Effect effect) {
    writeWord(effect.getPlace());
  }

  void writeEffectOrNull(Effect effect) {
    writeWord(effect == null ? NO_EFFECT : effect.getPlace());
  }

  void writeWallPiece(WallPiece piece) {
    writeWord(piece.getPlace());
  }

  void writeCellPoint(CellPoint cell) {
    writeByte(cell.x());
    writeByte(cell.y());
  }
}
