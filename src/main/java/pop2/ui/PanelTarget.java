package pop2.ui;

/**
 * What lies under a point of the game screen's panel, as a click would see it.
 *
 * @param kind element icon, effect icon, button or map
 * @param index the element (0 - 5), the effect in the selected element's row (0 - 5), the button number, or for the map
 *     its click routine (the layout code 8 or 0x18)
 */
record PanelTarget(Kind kind, int index) {

  /**
   * What a click on the panel of the game screen can hit.
   */
  enum Kind {

    ELEMENT,
    EFFECT,
    BUTTON,
    MAP
  }

  /**
   * The element icon with this index.
   */
  static PanelTarget element(int index) {
    return new PanelTarget(Kind.ELEMENT, index);
  }

  /**
   * The effect icon with this index in the selected element's row.
   */
  static PanelTarget effect(int index) {
    return new PanelTarget(Kind.EFFECT, index);
  }

  /**
   * True for {@link Kind#ELEMENT}.
   */
  boolean isElement() {
    return kind == Kind.ELEMENT;
  }
}
