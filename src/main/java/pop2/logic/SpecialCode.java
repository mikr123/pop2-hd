package pop2.logic;

/**
 * The eight codes that can be typed in GAME OPTIONS and switch something hidden on or off, in the order of the
 * original's list (125C:953E). SpecialCodes says which ones are on.
 */
public enum SpecialCode {

  /**
   * Key F9: +10,000 mana.
   */
  OBLIVIOUS(0x01),
  /**
   * Alt + 1 - 6: a neutral creature at the mouse for 60,000 mana.
   */
  MAGGIE(0x10),
  /**
   * The fire column becomes the 8 rays of the fire burst at the target.
   */
  PLUMPLEYS(0x02),
  /**
   * The rain of fire lays lava (bug list point 35).
   */
  FRENZY(0x04),
  /**
   * The human deity's walkers need no upkeep.
   */
  BIGLEGGY(0x08),
  /**
   * The map shows heights instead of the kind of land; the only code kept from battle to battle.
   */
  CARTOG(0x20),
  /**
   * All effects for the human deity (no bit).
   */
  KABOODLE(0),
  /**
   * A bit the game never reads.
   */
  DEBUG(0x80);

  /**
   * The bit in SpecialCodes (0: none).
   */
  private final int bit;

  SpecialCode(int bit) {
    this.bit = bit;
  }

  int getBit() {
    return bit;
  }
}
