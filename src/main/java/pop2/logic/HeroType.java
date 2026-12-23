package pop2.logic;

/**
 * Which of the heroes a hero is; his abilities and his pictures depend on it. Stored as 2 x the number of the hero in
 * word +0x28 of a record with the flag HERO.
 */
public enum HeroType {

  /**
   * A code that is no hero.
   */
  UNKNOWN(-1, Element.PEOPLE),
  PERSEUS(0, Element.PEOPLE),
  ADONIS(2, Element.VEGETATION),
  HERACLES(4, Element.EARTH),
  /**
   * Odysseus, the fastest hero: his base speed counts twice (see DeityCommands.makeHero).
   */
  ODYSSEUS(6, Element.AIR),
  ACHILLES(8, Element.FIRE),
  /**
   * Helen of Troy; she charms enemy walkers instead of fighting them.
   */
  HELEN(10, Element.WATER);

  /**
   * The word +0x28: 2 x the number of the hero (a byte offset into the hero tables).
   */
  private final int code;

  /**
   * The hero's element: its experience is meant to add to the hero's speed (the original reads the wrong byte for
   * Helen, see DeityCommands.makeHero, bug list point 26).
   */
  private final Element experienceElement;

  HeroType(int code, Element experienceElement) {
    this.code = code;
    this.experienceElement = experienceElement;
  }

  /**
   * The hero with this code, UNKNOWN for any other.
   */
  public static HeroType of(int code) {
    for (final HeroType hero : values()) {
      if (hero.code == code) {
        return hero;
      }
    }
    return UNKNOWN;
  }

  /**
   * The number of the hero 0..5.
   */
  public int getNumber() {
    return code / 2;
  }

  int getCode() {
    return code;
  }

  Element getExperienceElement() {
    return experienceElement;
  }
}
