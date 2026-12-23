package pop2.logic;

/**
 * The ten rules that can be switched on for a deity in GAME OPTIONS, for example that it cannot raise land. A conquest
 * level brings its own.
 *
 * <p>Bits of the words 0xB390 / 0xB392, in the order of the requester; the first two also in the player's land rule,
 * +0x4A.
 */
public enum GameRule {

  RAISE_LOWER_ANYWHERE_ON_MAP(0x001),
  RAISE_LOWER_ANYWHERE_AT_SEA_LEVEL(0x002),
  /**
   * No land change next to the opponent's farmland.
   */
  CANNOT_CHANGE_OPPONENTS_LAND(0x004),
  CANNOT_RAISE_LAND(0x008),
  CANNOT_LOWER_LAND(0x010),
  /**
   * Walkers in water drown at once.
   */
  WATER_IS_FATAL(0x020),
  OPPONENTS_DOTS_HIDDEN(0x040),
  /**
   * The right mouse button on an own settlement does not send people out.
   */
  NO_SPROG_WITH_RIGHT_BUTTON(0x080),
  DISASTER_DOTS_HIDDEN(0x100),
  /**
   * A walker sinking into a swamp fills it up (the swamp becomes grass).
   */
  SWAMPS_ARE_SHALLOW(0x200);

  /**
   * The bit in the rules word.
   */
  private final int bit;

  GameRule(int bit) {
    this.bit = bit;
  }

  /**
   * Whether the rules word has this rule.
   */
  public boolean isIn(int rules) {
    return (rules & bit) != 0;
  }
}
