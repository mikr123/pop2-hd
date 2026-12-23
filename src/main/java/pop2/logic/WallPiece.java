package pop2.logic;

/**
 * A piece of the city wall that a deity can build (command 34). The pieces of a deity are chained, beginning at
 * Player.getNewestWallPiece.
 */
final class WallPiece extends GameObject {

  /**
   * The bytes of a piece in the original's memory.
   */
  static final int SIZE = 16;

  private WallPiece nextPiece;

  WallPiece(GameState gameState, int address) {
    super(gameState, address);
  }

  /**
   * The piece the deity built before this one. The chain ends with the first piece of the list, see isEndOfChain.
   */
  WallPiece getNextPiece() {
    return nextPiece;
  }

  void setNextPiece(WallPiece piece) {
    nextPiece = piece;
  }

  /**
   * Does this piece mean "no more pieces"? The original uses the first place of the list for that, although a real
   * piece can stand there, too (bug list point 22).
   */
  boolean isEndOfChain() {
    return getPlace() == 0;
  }

  /**
   * How the original names a piece: how many bytes it lies after the first one.
   */
  int getPlace() {
    return getAddress() - GameState.WALLS_START;
  }

  @Override
  void read(MemoryImage image) {
    super.read(image);
    nextPiece = image.readWallPiece(getGameState());
  }

  @Override
  void write(MemoryImage image) {
    super.write(image);
    image.writeWallPiece(nextPiece);
  }
}
