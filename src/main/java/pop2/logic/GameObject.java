package pop2.logic;

/**
 * Everything that can stand or lie on the map: walkers, settlements and creatures (Figure), running effects (Effect),
 * pieces of a city wall (WallPiece), trees, rocks and papal magnets. This class has what they all share: what it is,
 * whose it is, where it is and how it looks.
 *
 * <p>All objects on one cell are linked one to the next, beginning at the cell (Cell.getFirstObject). "No object" is an
 * object, too: the one with address 0, for which isExisting is false.
 *
 * <p>The objects are never created or thrown away during the game. Each has its place in one of the lists of GameState;
 * a free place has owner 0. The address is that of the place in the original's memory; saved games store it for a link.
 */
public class GameObject {

  /**
   * The bytes of these fields in the original's memory. Trees, rocks and papal magnets have no others.
   */
  static final int SIZE = 14;

  private final GameState gameState;
  private final int address;

  private ObjectKind kind;

  private int subtype;
  private GameObject nextInCell;
  private GameObject previousInCell;
  private int cellX;

  /**
   * The place within the cell, 0 to 255.
   */
  private int fineX;

  private int cellY;
  private int fineY;

  /**
   * An offset into the sequences of HSEQ.ANI.
   */
  private int animation;

  private int owner;

  /**
   * The bits of ObjectFlag.
   */
  private int flags;

  GameObject(GameState gameState, int address) {
    this.gameState = gameState;
    this.address = address;
  }

  /**
   * "No object".
   */
  public static Figure none(GameState gameState) {
    return gameState.getFigures().get(0);
  }

  GameState getGameState() {
    return gameState;
  }

  int getAddress() {
    return address;
  }

  /**
   * Whether this is an object and not "none".
   */
  public boolean isExisting() {
    return address != 0;
  }

  @Override
  public String toString() {
    return getClass().getSimpleName() + "@" + Integer.toHexString(address);
  }

  // -- what it is ----------------------------------------------------------------------------------------------------

  public ObjectKind getKind() {
    return kind;
  }

  public boolean isKind(ObjectKind other) {
    return kind == other;
  }

  void setKind(ObjectKind kind) {
    this.kind = kind;
  }

  /**
   * By kind: the size of a settlement (0 to 18), the sinking counter of scenery, the sub type of an effect.
   */
  public int getSubtype() {
    return subtype;
  }

  int getSignedSubtype() {
    return Bits.signed8(subtype);
  }

  void setSubtype(int value) {
    subtype = Bits.unsignedByte(value);
  }

  /**
   * The animation: an offset into the sequences of HSEQ.ANI.
   */
  public int getAnimation() {
    return animation;
  }

  public void setAnimation(int value) {
    animation = Bits.unsignedWord(value);
  }

  // -- whose it is ---------------------------------------------------------------------------------------------------

  /**
   * The owner: 0 a free place, 1 and 2 the deities, 3 neutral.
   */
  public int getOwner() {
    return owner;
  }

  int getSignedOwner() {
    return Bits.signed8(owner);
  }

  void setOwner(int value) {
    owner = Bits.unsignedByte(value);
  }

  /**
   * The player of the owner; the original's index loop maps owner 0 to player 1, above 2 to player 0.
   */
  Player getOwnerPlayer() {
    return gameState.getPlayerOfOwner(owner);
  }

  /**
   * Is the rule set for the owner (rule words 0xB390 for deity 1, 0xB392 for every other owner)?
   */
  boolean isOwnerRule(GameRule rule) {
    return rule.isIn(gameState.getLevel().getRules(owner));
  }

  // -- the flags (ObjectFlag) ----------------------------------------------------------------------------------------

  public int getFlags() {
    return flags;
  }

  void setFlags(int value) {
    flags = Bits.unsignedByte(value);
  }

  public boolean isFlag(ObjectFlag flag) {
    return flag.isIn(flags);
  }

  public void addFlag(ObjectFlag flag) {
    addFlags(flag.getBit());
  }

  public void addFlags(int bits) {
    setFlags(flags | bits);
  }

  public void removeFlags(ObjectFlag... removed) {
    setFlags(flags & ~ObjectFlag.maskOf(removed));
  }

  /**
   * Only a Figure has people. The original does not check that when somebody enters a cell: for a tree, a magnet or an
   * effect it takes the numbers that lie at the same distance in its memory.
   */
  long getPeople() {
    return gameState.getDword(address + Figure.PEOPLE_PLACE);
  }

  // -- where it is ---------------------------------------------------------------------------------------------------

  /**
   * The exact place on the map in 1/256 of a cell.
   */
  int getExactX() {
    return Position.toExact(cellX, fineX);
  }

  int getExactY() {
    return Position.toExact(cellY, fineY);
  }

  /**
   * The next object on the same cell.
   */
  public GameObject getNextInCell() {
    return nextInCell;
  }

  void setNextInCell(GameObject other) {
    nextInCell = other;
  }

  public void clearNextInCell() {
    nextInCell = none(gameState);
  }

  /**
   * The previous object on the same cell.
   */
  GameObject getPreviousInCell() {
    return previousInCell;
  }

  void setPreviousInCell(GameObject other) {
    previousInCell = other;
  }

  public void clearPreviousInCell() {
    previousInCell = none(gameState);
  }

  public int getCellX() {
    return cellX;
  }

  void setCellX(int value) {
    cellX = Bits.unsignedByte(value);
  }

  public int getFineX() {
    return fineX;
  }

  void setFineX(int value) {
    fineX = Bits.unsignedByte(value);
  }

  public int getCellY() {
    return cellY;
  }

  int getSignedCellY() {
    return Bits.signed8(cellY);
  }

  void setCellY(int value) {
    cellY = Bits.unsignedByte(value);
  }

  public int getFineY() {
    return fineY;
  }

  void setFineY(int value) {
    fineY = Bits.unsignedByte(value);
  }

  // -- the original's memory: the fields in this order ---------------------------------------------------------------

  void read(MemoryImage image) {
    kind = ObjectKind.of(image.readByte());
    subtype = image.readByte();
    nextInCell = image.readObject(gameState);
    previousInCell = image.readObject(gameState);
    cellX = image.readByte();
    fineX = image.readByte();
    cellY = image.readByte();
    fineY = image.readByte();
    animation = image.readWord();
    owner = image.readByte();
    flags = image.readByte();
  }

  void write(MemoryImage image) {
    image.writeByte(kind.getCode());
    image.writeByte(subtype);
    image.writeObject(nextInCell);
    image.writeObject(previousInCell);
    image.writeByte(cellX);
    image.writeByte(fineX);
    image.writeByte(cellY);
    image.writeByte(fineY);
    image.writeWord(animation);
    image.writeByte(owner);
    image.writeByte(flags);
  }
}
