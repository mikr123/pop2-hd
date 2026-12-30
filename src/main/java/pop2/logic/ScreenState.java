package pop2.logic;

/**
 * What the player at this computer sees and has chosen: the layout and the place of the close-up, the figure in the
 * Colosseum, the tools, and which deity is played here. In a game of two players everyone has values of their own; they
 * are neither sent nor compared.
 */
public final class ScreenState implements MemoryVariables {

  // where the original keeps the values
  private static final int LAYOUT = 0xB33C;
  private static final int PAINT_TOOL = 0xB340;
  private static final int SHOW_TICKS = 0xB360;
  private static final int FIGURE_BEFORE = 0xB362;
  private static final int SHOWN_FIGURE = 0xB364;
  private static final int SELECTED_ELEMENT = 0xB366;
  private static final int VIEW_X = 0xB370;
  private static final int VIEW_Y = 0xB372;
  private static final int TOOL = 0xB37C;
  private static final int LAST_HERO = 0xB380;
  private static final int HUMAN_DEITY = 0xB3A6;

  private static final int[] ALL = {
    LAYOUT,
    PAINT_TOOL,
    SHOW_TICKS,
    FIGURE_BEFORE,
    SHOWN_FIGURE,
    SELECTED_ELEMENT,
    VIEW_X,
    VIEW_Y,
    TOOL,
    LAST_HERO,
    HUMAN_DEITY
  };

  private final GameState gameState;

  private int layoutCode;
  private PaintTool paintTool;
  private int showTicks;
  private GameObject figureBefore;
  private GameObject shownFigure;
  private int selectedElement;
  private int viewX;
  private int viewY;
  private int toolCode;
  private Figure lastHero;
  private int humanDeity;

  ScreenState(GameState gameState) {
    this.gameState = gameState;
    figureBefore = GameObject.none(gameState);
    shownFigure = figureBefore;
    lastHero = gameState.getFigure(0);
  }

  public boolean isLayout(ScreenLayout layout) {
    return layoutCode == layout.getCode();
  }

  /**
   * The code of the ScreenLayout.
   */
  public int getLayoutCode() {
    return layoutCode;
  }

  public void setLayout(ScreenLayout layout) {
    layoutCode = layout.getCode();
  }

  /**
   * The tool chosen in the paint mode, or null.
   */
  public PaintTool getPaintTool() {
    return paintTool;
  }

  public void setPaintTool(PaintTool tool) {
    paintTool = tool;
  }

  /**
   * The figure in the Colosseum.
   */
  public GameObject getShownFigure() {
    return shownFigure;
  }

  public void setShownFigure(GameObject figure) {
    shownFigure = figure;
  }

  /**
   * Shows a figure for some ticks; after that the one from before comes back.
   */
  public void showFigureFor(GameObject figure, int ticks) {
    if (shownFigure.isExisting()) {
      if (showTicks <= 0) {
        figureBefore = shownFigure;
      }
      showTicks = ticks;
    }
    shownFigure = figure;
  }

  /**
   * One tick has passed: the figure from before comes back when the time is over, and a figure that has died is no
   * longer shown.
   */
  public void tick() {
    if (showTicks != 0) {
      showTicks = Bits.signed16(showTicks - 1);
      if (showTicks == 0) {
        shownFigure = figureBefore;
      }
    }
    if (shownFigure.isExisting() && shownFigure.getOwner() == 0) {
      shownFigure = GameObject.none(gameState);
    }
  }

  /**
   * The element selected in the panel, 0 to 5.
   */
  public int getSelectedElement() {
    return selectedElement;
  }

  public void setSelectedElement(int element) {
    selectedElement = element;
  }

  /**
   * The upper left corner of the close-up.
   */
  public int getViewX() {
    return viewX;
  }

  public int getViewY() {
    return viewY;
  }

  public void setView(int x, int y) {
    viewX = Bits.signed16(x);
    viewY = Bits.signed16(y);
  }

  /**
   * The tool at the mouse: mostly the number of its command (2: raise and lower land). Negative: none.
   */
  public int getToolCode() {
    return toolCode;
  }

  public void setToolCode(int toolCode) {
    this.toolCode = Bits.signed16(toolCode);
  }

  /**
   * The hero that was shown last; the search for the next one starts behind it.
   */
  public Figure getLastHero() {
    return lastHero;
  }

  public void setLastHero(Figure hero) {
    lastHero = hero;
  }

  /**
   * The deity played at this computer, 1 or 2 (0: not chosen yet).
   */
  public int getHumanDeity() {
    return humanDeity;
  }

  /**
   * The same, but deity 1 as long as none is chosen.
   */
  public int getPlayedDeity() {
    return humanDeity != 0 ? humanDeity : 1;
  }

  public void setHumanDeity(int deity) {
    humanDeity = Bits.unsignedWord(deity);
  }

  /**
   * Sets all values to 0 in an image of the memory.
   */
  static void clear(MemoryImage image) {
    for (final int address : ALL) {
      image.at(address).writeWord(0);
    }
  }

  @Override
  public void read(MemoryImage image) {
    layoutCode = image.at(LAYOUT).readWord();
    paintTool = PaintTool.of(image.at(PAINT_TOOL).readWord());
    showTicks = image.at(SHOW_TICKS).readSignedWord();
    figureBefore = image.at(FIGURE_BEFORE).readObject(gameState);
    shownFigure = image.at(SHOWN_FIGURE).readObject(gameState);
    selectedElement = image.at(SELECTED_ELEMENT).readWord() / 2; // (the original counts in steps of 2)
    viewX = image.at(VIEW_X).readSignedWord();
    viewY = image.at(VIEW_Y).readSignedWord();
    toolCode = image.at(TOOL).readSignedWord();
    lastHero = image.at(LAST_HERO).readFigure(gameState);
    humanDeity = image.at(HUMAN_DEITY).readWord();
  }

  @Override
  public void write(MemoryImage image) {
    image.at(LAYOUT).writeWord(layoutCode);
    image.at(PAINT_TOOL).writeWord(paintTool == null ? 0 : paintTool.getCode());
    image.at(SHOW_TICKS).writeWord(showTicks);
    image.at(FIGURE_BEFORE).writeObject(figureBefore);
    image.at(SHOWN_FIGURE).writeObject(shownFigure);
    image.at(SELECTED_ELEMENT).writeWord(2 * selectedElement);
    image.at(VIEW_X).writeWord(viewX);
    image.at(VIEW_Y).writeWord(viewY);
    image.at(TOOL).writeWord(toolCode);
    image.at(LAST_HERO).writeObject(lastHero);
    image.at(HUMAN_DEITY).writeWord(humanDeity);
  }
}
