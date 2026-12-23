package pop2.logic;

/**
 * Which level is played: the kind of game, the number, the kind of land and the rules of each deity.
 */
public final class LevelInfo implements MemoryVariables {

  // where the original keeps the values
  static final int WORLD_TYPE = 0xB386;
  private static final int SEED = 0xB388;
  private static final int RULES_1 = 0xB390;
  private static final int RULES_2 = 0xB392;
  private static final int KIND = 0xB3A8;
  private static final int NUMBER = 0xB3AA;

  private GameKind kind;
  private int number;
  private int worldType;
  private long seed;
  private int rulesOfDeity1;
  private int rulesOfDeity2;

  public GameKind getKind() {
    return kind;
  }

  public boolean isKind(GameKind other) {
    return kind == other;
  }

  public void setKind(GameKind kind) {
    this.kind = kind;
  }

  /**
   * The conquest level, 0 to 999.
   */
  public int getNumber() {
    return number;
  }

  public void setNumber(int number) {
    this.number = Bits.unsignedWord(number);
  }

  /**
   * The kind of land: fertile, winter, barren or sludge.
   */
  public int getWorldType() {
    return worldType;
  }

  void setWorldType(int worldType) {
    this.worldType = Bits.unsignedWord(worldType);
  }

  /**
   * The state of the random generator before the land was built. With it the same land can be built again (RESTART MAP,
   * the progress picture).
   */
  public long getSeed() {
    return seed;
  }

  void setSeed(long seed) {
    this.seed = Bits.unsigned32(seed);
  }

  /**
   * The rules for a deity, one bit for each GameRule. Every other owner has those of deity 2.
   */
  public int getRules(int deity) {
    return deity == 1 ? rulesOfDeity1 : rulesOfDeity2;
  }

  public void setRules(int deity, int rules) {
    if (deity == 1) {
      rulesOfDeity1 = Bits.unsignedWord(rules);
    } else {
      rulesOfDeity2 = Bits.unsignedWord(rules);
    }
  }

  @Override
  public void read(MemoryImage image) {
    worldType = image.at(WORLD_TYPE).readWord();
    seed = image.at(SEED).readDword();
    rulesOfDeity1 = image.at(RULES_1).readWord();
    rulesOfDeity2 = image.at(RULES_2).readWord();
    kind = GameKind.of(image.at(KIND).readWord());
    number = image.at(NUMBER).readWord();
  }

  @Override
  public void write(MemoryImage image) {
    image.at(WORLD_TYPE).writeWord(worldType);
    image.at(SEED).writeDword(seed);
    image.at(RULES_1).writeWord(rulesOfDeity1);
    image.at(RULES_2).writeWord(rulesOfDeity2);
    image.at(KIND).writeWord(kind.getCode());
    image.at(NUMBER).writeWord(number);
  }
}
