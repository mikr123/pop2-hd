package pop2.logic;

/**
 * The records of the deities: 1 and 2, and record 0 of the neutral side, on which the original falls back. They lie
 * directly before the cells of the map (0x5F7A to 0x6327).
 */
final class Players implements MemoryPart {

  private static final int START = 0x5F7A;
  private static final int COUNT = 3;

  private final GameState gameState;
  private final Player[] players = new Player[COUNT];

  Players(GameState gameState) {
    this.gameState = gameState;
    for (int number = 0; number < COUNT; number++) {
      players[number] = new Player(gameState, number);
    }
  }

  /**
   * The address of a record in the original's memory.
   */
  static int getAddress(int number) {
    return START + Player.SIZE * number;
  }

  /**
   * The record with this number. For the neutral owner (3) some effects of the original take the bytes behind the last
   * record for one; what is changed in it is lost here.
   */
  Player getPlayer(int number) {
    if (number < COUNT) {
      return players[number];
    }
    final Player behind = new Player(gameState, number);
    behind.read(new MemoryImage(gameState.toImage(), getAddress(number)));
    return behind;
  }

  /**
   * Writes only the land rules of both deities. The picture adds to them what the close-up shows, so they differ on the
   * two computers of a two-player game; every tick begins by setting them again.
   */
  void writeLandRules(MemoryImage image) {
    for (int deity = 1; deity <= 2; deity++) {
      image.at(Player.getLandRuleAddress(deity)).writeWord(getPlayer(deity).getLandRule());
    }
  }

  static void clearLandRules(MemoryImage image) {
    for (int deity = 1; deity <= 2; deity++) {
      image.at(Player.getLandRuleAddress(deity)).writeWord(0);
    }
  }

  @Override
  public int getStart() {
    return START;
  }

  @Override
  public int getSize() {
    return Player.SIZE * COUNT;
  }

  @Override
  public void read(MemoryImage image) {
    for (final Player player : players) {
      player.read(image);
    }
  }

  @Override
  public void write(MemoryImage image) {
    for (final Player player : players) {
      player.write(image);
    }
  }
}
