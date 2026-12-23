package pop2.logic;

/**
 * How a figure moves: the part of a figure that a walker, a hero, somebody carried away or a neutral creature uses. It
 * is still there while the people live in a house: a house that loses its land goes on as the walker who built it.
 */
public final class Walker implements Role {

  /**
   * How far it moves in a tick, in 1/256 of a cell.
   */
  private int velocityX;

  private int velocityY;

  private int speed;

  /**
   * How far he looks around: 2 x the size of the house he left (an index, see WalkerTables.getSearchCount).
   */
  private int searchRange;

  /**
   * Ticks left in the state: steps to the next cell, or how long he waits.
   */
  private int stepsLeft;

  /**
   * What he does when he has arrived.
   */
  private ObjectState nextState;

  int getVelocityX() {
    return velocityX;
  }

  int getVelocityY() {
    return velocityY;
  }

  public int getSignedVelocityX() {
    return Bits.signed16(velocityX);
  }

  public int getSignedVelocityY() {
    return Bits.signed16(velocityY);
  }

  void setVelocity(int x, int y) {
    velocityX = Bits.unsignedWord(x);
    velocityY = Bits.unsignedWord(y);
  }

  int getSpeed() {
    return speed;
  }

  void setSpeed(int value) {
    speed = Bits.unsignedByte(value);
  }

  int getSearchRange() {
    return searchRange;
  }

  void setSearchRange(int value) {
    searchRange = Bits.unsignedByte(value);
  }

  @Override
  public int getCounter() {
    return stepsLeft;
  }

  void setStepsLeft(int value) {
    stepsLeft = Bits.unsignedWord(value);
  }

  ObjectState getNextState() {
    return nextState;
  }

  void setNextState(ObjectState state) {
    nextState = state;
  }
}
