package pop2.ui;

/**
 * What a hotspot of the program's CHEATS or FIXES requester does.
 *
 * @param kind the action
 * @param value its number: +1 / -1 for mana, level and page, the element, the correction; else 0
 * @param second the effect in the element's row (a picture of CHEATS); else 0
 */
record HotspotAction(Kind kind, int value, int second) {

  /**
   * Everything that can be clicked on the CHEATS and FIXES requesters.
   */
  enum Kind {

    /**
     * CHEATS: the other deity.
     */
    FOR,
    /**
     * CHEATS: mana up or down.
     */
    MANA,
    /**
     * No effect given (CHEATS) / no correction on (FIXES).
     */
    NONE,
    /**
     * Every effect given (CHEATS) / every correction on (FIXES).
     */
    ALL,
    /**
     * CHEATS: the effects of one element on or off.
     */
    ELEMENT,
    /**
     * CHEATS: one effect on or off (its picture).
     */
    SPELL,
    /**
     * CHEATS: the paint mode on or off.
     */
    PAINT,
    /**
     * CHEATS: GAME OPTIONS with the rules.
     */
    RULES,
    /**
     * CHEATS: the next world type.
     */
    LANDSCAPE,
    /**
     * CHEATS: the level up or down.
     */
    LEVEL,
    /**
     * FIXES: the program's standard corrections.
     */
    STANDARD,
    /**
     * FIXES: one correction on or off.
     */
    FIX,
    /**
     * FIXES: the next or the previous page.
     */
    PAGE,
    /**
     * OK: back to the game requester.
     */
    OK
  }

  /**
   * An action without a number.
   */
  static HotspotAction of(Kind kind) {
    return new HotspotAction(kind, 0, 0);
  }

  /**
   * An action with a number.
   */
  static HotspotAction of(Kind kind, int value) {
    return new HotspotAction(kind, value, 0);
  }
}
