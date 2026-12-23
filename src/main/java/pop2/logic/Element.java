package pop2.logic;

/**
 * The six elements. Each has six effects and an experience of the deity: the more experience, the cheaper and stronger
 * its effects.
 */
public enum Element {

  PEOPLE,
  VEGETATION,
  EARTH,
  AIR,
  FIRE,
  WATER;

  /**
   * The element of index 0 to 5.
   */
  public static Element of(int index) {
    return values()[index];
  }
}
