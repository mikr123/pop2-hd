package pop2.ui;

import static pop2.ui.PanelGeometry.EFFECTS_LEFT;
import static pop2.ui.PanelGeometry.EFFECTS_TOP;
import static pop2.ui.PanelGeometry.ELEMENTS_LEFT;
import static pop2.ui.PanelGeometry.ELEMENTS_TOP;
import static pop2.ui.PanelGeometry.FULL_BUTTONS_TOP;
import static pop2.ui.PanelGeometry.FULL_EFFECTS_TOP;
import static pop2.ui.PanelGeometry.FULL_ELEMENTS_TOP;
import static pop2.ui.PanelGeometry.FULL_ELEMENT_ROW;
import static pop2.ui.PanelGeometry.FULL_MAP_BOTTOM;
import static pop2.ui.PanelGeometry.FULL_PANEL_WIDTH;
import static pop2.ui.PanelGeometry.MAP_LEFT;
import static pop2.ui.PanelGeometry.MAP_TOP;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import pop2.logic.Bits;
import pop2.logic.Command;
import pop2.logic.CommandResult;
import pop2.logic.Game;
import pop2.logic.GameKind;
import pop2.logic.GameObject;
import pop2.logic.GameState;
import pop2.logic.PaintTool;
import pop2.logic.Player;
import pop2.logic.ScreenLayout;
import pop2.logic.Sound;
import pop2.logic.SpecialCode;
import pop2.logic.Table;
import pop2.logic.TileFlag;
import pop2.text.Text;

/**
 * Pointing and clicking on the game screen in the original's layout, as the original does it. Coordinates are lo-res
 * (320 x 200).
 */
public final class Controls implements ScreenInput {

  /**
   * MAGGIE: mana a neutral creature costs.
   */
  private static final long MAGGIE_COST = 60_000L;

  /**
   * (01BA:1F96) After a click with most tools the tool goes back to raise/lower; these stay: fungus, road, city wall,
   * batholith, storm cloud / lightning, the query.
   */
  private static final Set<Command> TOOL_STAYS =
      EnumSet.of(
          Command.QUERY,
          Command.FUNGUS,
          Command.CLOUD,
          Command.LIGHTNING,
          Command.WALL,
          Command.ROAD,
          Command.ROAD_REMOVE,
          Command.BATHOLITH,
          Command.BATHOLITH_2);

  /**
   * (01BA:20BE) Tools whose right click in the close-up does nothing.
   */
  private static final Set<Command> RIGHT_NOTHING =
      EnumSet.of(
          Command.NONE,
          Command.PERSEUS,
          Command.ADONIS,
          Command.HERACLES,
          Command.ODYSSEUS,
          Command.ACHILLES,
          Command.HELEN,
          Command.ARMAGEDDON);

  /**
   * Effect slot -> tool of the icons that wait for a click on the land.
   */
  private static final Map<Integer, Command> SLOT_TOOL =
      Map.ofEntries(
          Map.entry(0, Command.RAISE),
          Map.entry(1, Command.PAPAL_MAGNET),
          Map.entry(3, Command.PLAGUE),
          Map.entry(5, Command.TREES),
          Map.entry(6, Command.TREES),
          Map.entry(7, Command.FLOWERS),
          Map.entry(8, Command.SWAMP),
          Map.entry(9, Command.FUNGUS),
          Map.entry(11, Command.ROAD),
          Map.entry(12, Command.ROAD),
          Map.entry(13, Command.WALL),
          Map.entry(14, Command.EARTHQUAKE),
          Map.entry(15, Command.BATHOLITH),
          Map.entry(17, Command.CLOUD),
          Map.entry(18, Command.CLOUD),
          Map.entry(19, Command.WHIRLWIND),
          Map.entry(20, Command.STORM),
          Map.entry(22, Command.WIND),
          Map.entry(23, Command.FIRE_COLUMN),
          Map.entry(24, Command.FIRE_COLUMN),
          Map.entry(25, Command.FIRE_RAIN),
          Map.entry(27, Command.VOLCANO),
          Map.entry(30, Command.BASALT),
          Map.entry(31, Command.WHIRLPOOL),
          Map.entry(32, Command.FONTS),
          Map.entry(34, Command.TIDAL_WAVE));

  /**
   * OBLIVIOUS (F9): the mana of command ADD_MANA (x: low byte, y: high byte).
   */
  static final int OBLIVIOUS_MANA = 10_000;

  /**
   * (01BA:621D ff.) Effect slot -> command of the icons that send it at once: Perseus, armageddon, Adonis, Heracles,
   * Odysseus, Achilles, fire burst, Helen.
   */
  private static final Map<Integer, Command> SLOT_COMMAND =
      Map.of(
          2,
          Command.PERSEUS,
          4,
          Command.ARMAGEDDON,
          10,
          Command.ADONIS,
          16,
          Command.HERACLES,
          21,
          Command.ODYSSEUS,
          26,
          Command.ACHILLES,
          28,
          Command.FIRE_BURST,
          29,
          Command.FIRE_BURST,
          33,
          Command.HELEN);

  /**
   * The pointer for tool 0xB37C (HPOINTER pictures); raise / lower: the up / down arrows where the deity may change the
   * land, otherwise the arrow. Turning pointers (earthquake, wind, basalt): base + one of 4 directions.
   */
  private static final Map<Command, Integer> TOOL_POINTER =
      Map.ofEntries(
          Map.entry(Command.FIRE_COLUMN, 4),
          Map.entry(Command.PAPAL_MAGNET, 6),
          Map.entry(Command.QUERY, 11),
          Map.entry(Command.WHIRLWIND, 5),
          Map.entry(Command.WHIRLPOOL, 8),
          Map.entry(Command.FUNGUS, 22),
          Map.entry(Command.CLOUD, 10),
          Map.entry(Command.LIGHTNING, 10),
          Map.entry(Command.CLOUD_END, 10),
          Map.entry(Command.WALL, 12),
          Map.entry(Command.FIRE_RAIN, 13),
          Map.entry(Command.ROAD, 18),
          Map.entry(Command.ROAD_REMOVE, 18),
          Map.entry(Command.TREES, 19),
          Map.entry(Command.BATHOLITH, 20),
          Map.entry(Command.BATHOLITH_2, 20),
          Map.entry(Command.FONTS, 21),
          Map.entry(Command.SWAMP, 9),
          Map.entry(Command.TIDAL_WAVE, 23),
          Map.entry(Command.VOLCANO, 24),
          Map.entry(Command.STORM, 25),
          Map.entry(Command.PLAGUE, 26),
          Map.entry(Command.FLOWERS, 35));

  private static final Map<Command, Integer> TURNING_POINTER =
      Map.of(Command.EARTHQUAKE, 14, Command.BASALT, 27, Command.WIND, 31);
  private static final int POINTER_ARROW = 1;
  private static final int POINTER_LAND = 7;

  /**
   * The cursor keys and the close-up's move (Home / PgUp / End / PgDn: along x / y).
   */
  private static final int[][] SCROLL_KEYS = {
    {Keyboard.KEY_UP, -1, -1}, {Keyboard.KEY_DOWN, 1, 1}, {Keyboard.KEY_LEFT, -1, 1}, {Keyboard.KEY_RIGHT, 1, -1},
    {Keyboard.KEY_HOME, -1, 0}, {Keyboard.KEY_PAGE_UP, 0, -1}, {Keyboard.KEY_END, 0, 1}, {Keyboard.KEY_PAGE_DOWN, 1, 0}
  };

  /**
   * The turning pointers step every 8 ticks through four pictures.
   */
  private static final int TURN_TICKS = 8;

  private static final int TURN_PICTURES = 4;

  /**
   * F1-F6: the six elements; 1-5: the effect icons; Alt + 1-6: the six neutral creatures (MAGGIE).
   */
  private static final int ELEMENTS = 6;

  private static final int EFFECT_KEYS = 5;
  private static final int NEUTRAL_CREATURES = 6;

  /**
   * GAME SPEED (0xB3AC) runs from 0 to 15.
   */
  private static final int MAX_GAME_SPEED = 15;

  /**
   * S J F G: settle, join, fight, go to the papal magnet.
   */
  private static final int[] BEHAVIOUR_KEYS = {Keyboard.KEY_S, Keyboard.KEY_J, Keyboard.KEY_F, Keyboard.KEY_G};

  private static final Command[] BEHAVIOUR_COMMANDS = {
    Command.SETTLE, Command.JOIN, Command.FIGHT, Command.GO_TO_MAGNET
  };

  private final GameScreen screen;
  private final Game game;
  private final GameState gameState;

  /**
   * The chosen effect command (-1: raise/lower), the storm cloud's tool and the query tool.
   */
  private Command effect;

  private Command cloudTool = Command.CLOUD;
  private boolean queryTool;

  /**
   * The mouse in lo-res units and the buttons, as the window last reported them.
   */
  private int rawMouseX;

  private int rawMouseY;
  private boolean leftHeld;
  private boolean rightHeld;

  /**
   * (01BA:1AE6) True in the frame the right button went down (the press itself is handled as a click), and where it
   * went down.
   */
  private boolean rightFirstFrame;

  private int rightPressX;
  private int rightPressY;

  /**
   * The keys as the original's interrupt keeps them.
   */
  private final Keyboard keyboard = new Keyboard();

  /**
   * Which figure the close-up and the colosseum show.
   */
  private final FigureFocus focus;

  /**
   * The paint palette's clicks.
   */
  private final PaintPalette paintPalette;

  /**
   * Requests for the program around the game screen: the game requester (globe button, key R) and the help requester of
   * an effect slot (H + click; -1: none). Taken with takeScreenRequests().
   */
  private boolean gameRequesterRequest;

  private int helpRequest = -1;

  /**
   * True while the game screen is the screen shown: the held buttons and the storm cloud work only then.
   */
  private boolean active = true;

  @Override
  public boolean isActive() {
    return active;
  }

  /**
   * What the game screen has asked the program for since the last call, such as opening the game requester.
   *
   * @param isGameRequester the game requester is to open
   * @param helpSlot the effect slot whose help requester is to open (-1: none)
   */
  record ScreenRequests(boolean isGameRequester, int helpSlot) {
  }

  /**
   * The game requester and the help slot asked for since the last call.
   */
  ScreenRequests takeScreenRequests() {
    final ScreenRequests requests = new ScreenRequests(gameRequesterRequest, helpRequest);
    gameRequesterRequest = false;
    helpRequest = -1;
    return requests;
  }

  public Controls(GameScreen screen) {
    this.screen = screen;
    this.game = screen.getGame();
    this.gameState = screen.getGameState();
    focus = new FigureFocus(screen);
    paintPalette = new PaintPalette(screen);
  }

  private int getHuman() {
    return screen.getHumanDeity();
  }

  private Player getPlayer() {
    return gameState.getPlayer(getHuman() == 2 ? 2 : 1);
  }

  // -- tools -----------------------------------------------------------------------------------------------------

  /**
   * The original's tool 0xB37C (the command number of most tools).
   */
  @Override
  public Command getTool() {
    if (queryTool) {
      return Command.QUERY;
    }
    if (effect == null) {
      return Command.RAISE;
    }
    if (effect == Command.CLOUD) {
      return cloudTool;
    }
    if (effect == Command.BATHOLITH || effect == Command.BATHOLITH_2) {
      return effect;
    }
    return effect;
  }

  /**
   * (01BA:2187) The pointer of the game screen by the tool; current = the one shown so far (kept for other tools).
   */
  @Override
  public int choosePointer(int tick, int current) {
    final Command tool = getTool();
    if (tool == Command.RAISE || tool == Command.LOWER) {
      final PickedPoint point = screen.pickPoint(getMouseX(), getMouseY());
      return point != null && screen.isLandAllowed(point.x(), point.y()) ? POINTER_LAND : POINTER_ARROW;
    }
    if (TURNING_POINTER.containsKey(tool)) {
      return TURNING_POINTER.get(tool) + getTurnStep(tick);
    }
    return TOOL_POINTER.getOrDefault(tool, current);
  }

  void setTool(Command tool) {
    queryTool = tool == Command.QUERY;
    if (tool == Command.RAISE || tool == Command.LOWER || tool == Command.QUERY) {
      effect = null;
    } else if (tool == Command.CLOUD || tool == Command.LIGHTNING || tool == Command.CLOUD_END) {
      effect = Command.CLOUD;
      cloudTool = tool;
    } else {
      effect = tool;
    }
    gameState.getScreen().setToolCode(tool.getCode());
  }

  private static String getEffectName(Command command) {
    return command == null ? "?" : Game.getEffectLabel(command);
  }

  // -- clicks ----------------------------------------------------------------------------------------------------

  /**
   * (01BA:1AC1) A click of the original screen: button 1 left, 3 right; first = the frame of the press (a held right
   * button repeats the click every frame with first = false). Returns true when the click is used.
   */
  public boolean click(int clickX, int clickY, int button, boolean first) {
    final boolean left = button == 1;
    final boolean normalLayout = screen.isNormalLayout();
    int lowResX = clickX;
    int lowResY = clickY;
    final BigTable table = normalLayout ? screen.getBigTable() : null;
    if (table != null) {
      // the bigger table: the palette of the paint mode lies on it; a click on the panels or the
      // islands means the point of the 640 x 400 screen shown there, elsewhere only the land
      final int highResX = 2 * clickX;
      final int highResY = 2 * clickY;
      final int scale = table.getScale();
      if (left && first && paintPalette.click(highResX / scale / 2, highResY / scale / 2, getHuman())) {
        return true;
      }
      final ScreenPoint point = screen.getShownScreenPoint(table, highResX, highResY);
      lowResX = point != null ? point.x() / 2 : -1000;
      lowResY = point != null ? point.y() / 2 : -1000;
    } else if ((normalLayout || pop2.logic.Fixes.isActive(68))
        && left
        && first
        && paintPalette.click(clickX, clickY, getHuman())) {
      return true;
    }
    if (!normalLayout) {
      // (01BA:1BD8) FULL SCREEN: the map (one pixel per cell) and the buttons below the effects
      final int panelScale = screen.getPanelScale();
      if (panelScale > 1 && PanelGeometry.isOnFullPanel(lowResX, lowResY, panelScale)) {
        lowResX /= panelScale; // the scaled panel
        lowResY /= panelScale;
      }
      if (PanelGeometry.isOnFullPanel(lowResX, lowResY, 1)) { // (below the panel the land)
        if (lowResY <= FULL_MAP_BOTTOM) {
          screen.setOriginX(GameScreen.clampOrigin(2 * lowResX));
          screen.setOriginY(GameScreen.clampOrigin(2 * lowResY));
          return true;
        }
        if (lowResY >= FULL_BUTTONS_TOP) {
          final int number = PanelGeometry.fullPanelButton(lowResX, lowResY);
          if (number != 0) {
            clickPanelButton(number, button, first);
          }
          return true;
        }
      }
      if (clickIcon(lowResX, lowResY, button, first)) {
        return true;
      }
      return viewClick(lowResX, lowResY, button, first);
    }
    // (01BA:1B09) the overview map: left moves the close-up one cell towards the clicked cell (- 3, - 3), right puts
    // it there
    final int mapColumn = Math.floorDiv(lowResX - MAP_LEFT, 2);
    final int mapRow = lowResY - MAP_TOP;
    int cellX = mapColumn + mapRow;
    int cellY = mapRow - mapColumn;
    if (PanelGeometry.isOnMap(cellX, cellY)) {
      cellX -= 3;
      cellY -= 3;
      if (left) {
        cellX = screen.getOriginX() + Integer.signum(cellX - screen.getOriginX());
        cellY = screen.getOriginY() + Integer.signum(cellY - screen.getOriginY());
      }
      screen.setOriginX(GameScreen.clampOrigin(cellX));
      screen.setOriginY(GameScreen.clampOrigin(cellY));
      return true;
    }
    // (01BA:1B8A) the band around the map: 3 x 3 fields of 28 cells, the close-up one cell in that direction
    if (cellX + 12 >= 0 && cellY + 12 >= 0 && (cellX + 12) / 28 <= 2 && (cellY + 12) / 28 <= 2) {
      screen.setOriginX(GameScreen.clampOrigin(screen.getOriginX() + (cellX + 12) / 28 - 1));
      screen.setOriginY(GameScreen.clampOrigin(screen.getOriginY() + (cellY + 12) / 28 - 1));
      return true;
    }
    // (01BA:1C4F) the buttons on the right: 1 globe, 2 "?", 3 join, 4 fight, 5 settle, 6 papal magnet
    final int number = PanelGeometry.diamondButton(lowResX, lowResY);
    if (number != 0) {
      clickPanelButton(number, button, first);
      return true;
    }
    if (clickIcon(lowResX, lowResY, button, first)) {
      return true;
    }
    return viewClick(lowResX, lowResY, button, first);
  }

  /**
   * What lies under lo-res point (x, y) of the canvas, as a click would see it, without doing anything, or null (the
   * close-up).
   */
  PanelTarget getHoverTarget(int lowResX, int lowResY) {
    int x = lowResX;
    int y = lowResY;
    final boolean normalLayout = screen.isNormalLayout();
    final BigTable table = normalLayout ? screen.getBigTable() : null;
    if (table != null) {
      final ScreenPoint point = screen.getShownScreenPoint(table, 2 * x, 2 * y);
      if (point == null) {
        return null;
      }
      x = point.x() / 2;
      y = point.y() / 2;
    }
    if (normalLayout) {
      final int across = Math.floorDiv(x - MAP_LEFT, 2);
      final int down = y - MAP_TOP;
      if (PanelGeometry.isOnMap(across + down, down - across)) {
        return new PanelTarget(PanelTarget.Kind.MAP, ScreenLayout.NORMAL.getCode());
      }
      final int number = PanelGeometry.diamondButton(x, y);
      if (number != 0) {
        return new PanelTarget(PanelTarget.Kind.BUTTON, number);
      }
    } else {
      final int panelScale = screen.getPanelScale();
      if (panelScale > 1 && PanelGeometry.isOnFullPanel(x, y, panelScale)) {
        x /= panelScale;
        y /= panelScale;
      }
      if (PanelGeometry.isOnFullPanel(x, y, 1)) {
        if (y <= FULL_MAP_BOTTOM) {
          return new PanelTarget(PanelTarget.Kind.MAP, ScreenLayout.FULL_SCREEN.getCode());
        }
        if (y >= FULL_BUTTONS_TOP) {
          final int button = PanelGeometry.fullPanelButton(x, y);
          return button != 0 ? new PanelTarget(PanelTarget.Kind.BUTTON, button) : null;
        }
      }
    }

    return getIconAt(x, y);
  }

  /**
   * The step (0 - 3) of the turning pointers at a tick.
   */
  private static int getTurnStep(int tick) {
    return tick / TURN_TICKS % TURN_PICTURES;
  }

  /**
   * (01BA:5F8A) The element or effect icon at the point, or null: two diagonal rows from (0x3B, 0x89) and (0x2A, 0x97).
   */
  private PanelTarget getIconAt(int lowResX, int lowResY) {
    if (!screen.isNormalLayout()) {
      // FULL SCREEN: elements in rows of 0x18 (y 0x21-0x67), effects in rows of 14 from y 0x68 to 0x98 -- the icons
      // are 16 high (bug list point 60)
      if (!(0 <= lowResX && lowResX < FULL_PANEL_WIDTH)) {
        return null;
      }
      if (FULL_MAP_BOTTOM < lowResY && lowResY < FULL_EFFECTS_TOP) {
        return PanelTarget.element(2 * ((lowResY - FULL_ELEMENTS_TOP) / FULL_ELEMENT_ROW) + lowResX / 16);
      }
      if (FULL_EFFECTS_TOP <= lowResY && lowResY <= FULL_BUTTONS_TOP) {
        final int rows = pop2.logic.Fixes.isActive(60) ? 16 : 14;
        final int effect = 2 * ((lowResY - FULL_EFFECTS_TOP) / rows) + lowResX / 16;
        return effect <= 5 ? PanelTarget.effect(effect) : null;
      }
      return null;
    }
    final int[][] rows = {{ELEMENTS_LEFT, ELEMENTS_TOP}, {EFFECTS_LEFT, EFFECTS_TOP}};
    for (int row = 0; row < 2; row++) {
      final int column = Math.floorDiv(lowResX - rows[row][0], 2);
      final int down = lowResY - rows[row][1];
      final int index = Math.floorDiv(column + down, 16); // (rounded down: -1 left of the row, not 0)
      if (Math.floorDiv(down - column, 16) == 0 && 0 <= index && index <= 5) {
        return row == 0 ? PanelTarget.element(index) : PanelTarget.effect(index);
      }
    }
    return null;
  }

  /**
   * (01BA:5F8A ff.) Element and effect icons. The right click (first frame) skips the mana test and is ignored by most
   * icons; a held right button acts like a left click, except on the magnet and the heroes.
   *
   * <p>The click (sound 57) of the game screen: panel buttons, element and effect icons, keys (01BA:1CC9 ff., 5FE2,
   * 1C0E:000A).
   */
  private static void playClickSound() {
    Sound.play(Sound.CLICK);
  }

  private boolean clickIcon(int lowResX, int lowResY, int button, boolean first) {
    final PanelTarget icon = getIconAt(lowResX, lowResY);
    return icon != null && clickIcon(icon, button, first);
  }

  private boolean clickIcon(PanelTarget icon, int button, boolean first) {
    if (icon.isElement()) {
      playClickSound();
      gameState.getScreen().setSelectedElement(icon.index());
      screen.setMessage(Text.format("msg.element", Text.get("element." + icon.index())));
      return true;
    }
    final boolean rightFirst = button == 3 && first;
    final int slot = 6 * gameState.getScreen().getSelectedElement() + icon.index();
    final int human = getHuman();
    final Player player = getPlayer();
    if (button == 1 && first && keyboard.isHeld(Keyboard.KEY_TAB) && !game.isCommandSinkSet()) {
      // (01BA:60D3) hidden test function: Tab + click negates the effect's byte (1 <-> -1; 0 stays 0) and
      // builds the computer deities' strategy lists anew (01BA:48B5)
      player.setAvailability(slot, Bits.unsignedByte(-player.getAvailability(slot)));
      keyboard.markTabClicked();
      pop2.logic.ComputerDeity.buildStrategies(gameState, game.getObjectSimulation().getGameTables());
      final int value = player.getAvailability(slot);
      screen.setMessage(Text.format(player.isEffectGiven(slot) ? "msg.tabSlot.on" : "msg.tabSlot.off", slot));
      return true;
    }
    if (!player.isEffectGiven(slot)) {
      return true; // (an effect the level does not give)
    }
    if (keyboard.isHeld(Keyboard.KEY_H)) {
      playClickSound();
      helpRequest = slot; // (01BA:6102) H + click: the effect's help requester
      return true;
    }
    if (!rightFirst) {
      if (gameState.getProgress().isPaintMode()) {
        gameState.getScreen().setPaintTool(null); // (paint mode: no costs)
      } else if (!game.getEffects().isAffordable(gameState, human, slot)) {
        return true; // (01BA:6124: not enough mana, nothing happens)
      }
    }
    playClickSound();
    if (slot == 0) {
      setTool(Command.RAISE);
      screen.setMessage(Text.get("msg.raiseLower"));
    } else if (slot == 1) {
      if (rightFirst) {
        focus.viewTo(player.getMagnet()); // (01BA:61BA) to the papal magnet
        setTool(Command.RAISE);
      } else if (player.getLeader().isExisting()) {
        setTool(Command.PAPAL_MAGNET); // (01BA:61F9) only with a leader
        screen.setMessage(Text.get("msg.magnetClick"));
      } else {
        screen.setMessage(Text.get("msg.magnetNoLeader"));
      }
    } else if (slot == 2 || slot == 10 || slot == 16 || slot == 21 || slot == 26 || slot == 33) {
      if (button == 3) {
        focus.showNextHero(human, !first); // (01BA:6530)
      } else {
        final Command command = SLOT_COMMAND.get(slot);
        final String requested = game.requestCommand(human, command, 0, 0, 0);
        screen.setMessage(Text.format("msg.requestNamed", requested, getEffectName(command)));
      }
    } else if (rightFirst) {
      return true; // (every other icon ignores the right click)
    } else if (SLOT_COMMAND.containsKey(slot)) {
      final Command command = SLOT_COMMAND.get(slot); // armageddon, fire burst
      final String requested = game.requestCommand(human, command, 0, 0, 0);
      screen.setMessage(Text.format("msg.requestNamed", requested, getEffectName(command)));
    } else if (slot == 17 || slot == 18) {
      if (getTool() != Command.LIGHTNING) {
        setTool(Command.CLOUD); // (01BA:632F) the storm cloud follows the mouse
      }
      screen.setMessage(Text.get("msg.cloud"));
    } else if (SLOT_TOOL.containsKey(slot)) {
      setTool(SLOT_TOOL.get(slot));
      screen.setMessage(Text.format("msg.effectClick", getEffectName(effect)));
    }
    return true;
  }

  /**
   * (01BA:1DE9 ff.) A click in the close-up, at the point under the mouse.
   */
  private boolean viewClick(int lowResX, int lowResY, int button, boolean first) {
    if (button == 3 && !first) {
      return false;
    }
    final PickedPoint point = screen.pickPoint(getMouseX(), getMouseY()); // (the point under the mouse)
    if (point == null) {
      return false;
    }
    final Command tool = getTool();
    final int human = getHuman();
    final PaintTool paintTool = gameState.getScreen().getPaintTool();
    if (gameState.getProgress().isPaintMode() && paintTool != null) {
      // (01BA:1F6C, 20A0) the paint mode with a palette tool: the left click puts it there (commands 82 / 84 / 86 /
      // 88, table 01BA:2D20), the right click removes the first object of the cell (command 102)
      final Command command = button == 1 ? paintTool.getCommand() : Command.PAINT_REMOVE;
      game.queueCommand(human, command, Bits.unsignedByte(point.x()), Bits.unsignedByte(point.y()));
      screen.setMessage(Text.format("msg.paint", getEffectName(command), point.x(), point.y()));
      return true;
    }
    if (button == 3) {
      if (tool == Command.RAISE || tool == Command.LOWER) {
        changeLand(point.x(), point.y(), false);
      } else if (tool == Command.CLOUD || tool == Command.LIGHTNING) {
        setTool(Command.CLOUD_END);
        game.queueCommand(human, Command.CLOUD_END, 0, 0); // cloud end
        screen.setMessage(Text.get("msg.cloudEnd"));
      } else if (tool == Command.ROAD || tool == Command.ROAD_REMOVE) {
        // (01BA:2132) on a road tile (flag 0x40 of 2A47:0300) the road goes; elsewhere back to raise/lower
        final int tile = gameState.getLandMap().getCellAtPoint(point.x(), point.y()).getTile();
        if (TileFlag.ROAD.isIn(game.getObjectSimulation().getGameTables().getEntry(Table.TILE_CLASS, tile))) {
          final String answer = game.requestCommand(human, Command.ROAD_REMOVE, point.x(), point.y(), 0);
          screen.setMessage(Text.format("msg.at", answer, point.x(), point.y()));
        } else {
          setTool(Command.RAISE);
        }
      } else if (!RIGHT_NOTHING.contains(tool)) {
        setTool(Command.RAISE);
        screen.setMessage(Text.get("msg.raiseLower"));
      }
      return true;
    }
    return leftClickInView(point.x(), point.y(), tool, human, getMouseX(), getMouseY());
  }

  /**
   * (01BA:1F89) The left click in the close-up by tool (table 01BA:1F96).
   */
  private boolean leftClickInView(int pointX, int pointY, Command tool, int human, int lowResX, int lowResY) {
    final int x = Math.min(pointX, 63);
    final int y = Math.min(pointY, 63);
    if (tool == Command.RAISE || tool == Command.LOWER) {
      changeLand(pointX, pointY, true);
      return true;
    }
    if (tool == Command.QUERY) {
      focus.queryFigureAt(lowResX, lowResY); // (the tool stays)
      return true;
    }
    if (tool == Command.CLOUD || tool == Command.LIGHTNING || tool == Command.CLOUD_END) {
      // (01BA:205E, 2065, 206E) lightning from the cloud while the mana lasts, then the cloud ends
      if (tool != Command.CLOUD_END
          && game.getEffects().isAffordable(gameState, human, game.getPanelSlot(Command.LIGHTNING))) {
        setTool(Command.LIGHTNING);
        screen.setMessage(Text.format("msg.at", game.requestCommand(human, Command.LIGHTNING, x, y, 0), x, y));
      } else {
        setTool(Command.RAISE);
        game.queueCommand(human, Command.CLOUD_END, 0, 0);
        screen.setMessage(Text.get("msg.cloudEnd"));
      }
      return true;
    }
    if (tool == Command.BATHOLITH || tool == Command.BATHOLITH_2) {
      // (01BA:2046) the batholith: tool 0x32, command 50 (= 48)
      setTool(Command.BATHOLITH_2);
      final String result = game.requestCommand(human, Command.BATHOLITH_2, x, y, 0);
      if (!result.startsWith("queued")) {
        setTool(Command.RAISE);
      }
      screen.setMessage(Text.format("msg.at", result, x, y));
      return true;
    }
    if (tool == Command.WALL && !screen.isLandAllowedAnywhere()) {
      screen.setMessage(Text.get("msg.wallOwn")); // (01BA:1FFF)
      return true;
    }
    if (!tool.isEffect()) {
      return true;
    }
    final int direction = getTurnStep(gameState.getProgress().getShortTick()); // (pointer_turn: the turning pointers)
    screen.setMessage(Text.format("msg.at", game.requestCommand(human, tool, x, y, direction), x, y));
    if (!TOOL_STAYS.contains(tool)) {
      setTool(Command.RAISE); // (01BA:202D)
    }
    return true;
  }

  /**
   * Raise / lower a corner point with the original's rules and billing; refused by the interface when the close-up does
   * not allow it or the deity cannot pay one corner.
   */
  private void changeLand(int pointX, int pointY, boolean up) {
    final int human = getHuman();
    if (!screen.isLandAllowed(pointX, pointY)) {
      screen.setMessage(Text.get("msg.landNotAllowed"));
      return;
    }
    if (!game.getEffects().isAffordable(gameState, human, 0)) {
      screen.setMessage(Text.get("msg.mana"));
      return;
    }
    if (game.isCommandSinkSet()) { // (two-player game: as a command in its tick, on both computers)
      game.queueCommand(human, up ? Command.RAISE : Command.LOWER, pointX, pointY);
      return;
    }
    final CommandResult result = game.changeLand(human, up ? Command.RAISE : Command.LOWER, pointX, pointY);
    screen.setMessage(
        Text.format(
            "msg.land",
            Text.get(up ? "msg.raised" : "msg.lowered"),
            pointX,
            pointY,
            Text.get(result.isDone() ? "msg.yes" : "msg.refused"),
            gameState.getProgress().getChangedCorners(),
            result.paid()));
  }

  /**
   * (01BA:1CC9 ff.) The buttons of the panel.
   */
  private void clickPanelButton(int number, int button, boolean first) {
    playClickSound();
    final int human = getHuman();
    if (number == 1) {
      gameRequesterRequest = true; // (command 118) the game requester
    } else if (number == 2) {
      // (01BA:1CC9) "?": the right click brings the figure of the colosseum into the close-up, else the query tool
      if (button == 3 && first) {
        final GameObject queried = gameState.getScreen().getShownFigure();
        if (queried.isExisting()) {
          focus.viewTo(queried);
        }
      } else {
        setTool(Command.QUERY);
        screen.setMessage(Text.get("msg.queryClick"));
      }
    } else if (number == 6 && button == 3) {
      // (01BA:1D3A) right button on the magnet: the close-up to the leader (who becomes the figure in the colosseum)
      // or the magnet
      GameObject target = getPlayer().getLeader();
      if (target.isExisting()) {
        focus.showInColosseum(target);
      } else {
        target = getPlayer().getMagnet();
      }
      focus.viewTo(target);
    } else {
      final Command command =
          number == 3
              ? Command.JOIN
              : number == 4 ? Command.FIGHT : number == 5 ? Command.SETTLE : Command.GO_TO_MAGNET;
      game.queueCommand(human, command, 0, 0);
      screen.setMessage(Text.format("msg.behaviour", getEffectName(command)));
    }
  }

  // -- every frame -----------------------------------------------------------------------------------------------

  /**
   * The mouse moved (lo-res units).
   */
  public void mouseMoved(int lowResX, int lowResY) {
    rawMouseX = lowResX;
    rawMouseY = lowResY;
  }

  /**
   * The mouse in lo-res units, limited to the surface it points into (the original's mouse handler 1003:00A4) --
   * limited when read, so that a change of the screen limits it anew.
   */
  @Override
  public int getMouseX() {
    return Math.max(0, Math.min(mouseLimitWidth - 1, rawMouseX));
  }

  @Override
  public int getMouseY() {
    return Math.max(0, Math.min(mouseLimitHeight - 1, rawMouseY));
  }

  /**
   * The size of the surface the mouse points into (lo-res), set by App.
   */
  private int mouseLimitWidth = 320;

  private int mouseLimitHeight = 200;

  /**
   * The sum the computer deity mixes into one decision.
   */
  public int getMouseSum() {
    return Math.max(0, Math.min(319, rawMouseX)) + Math.max(0, Math.min(199, rawMouseY));
  }

  /**
   * A button went down (1 left, 3 right): a click; the right button then repeats every frame while held.
   */
  public void pressed(int lowResX, int lowResY, int button) {
    mouseMoved(lowResX, lowResY);
    if (!active) {
      if (button == 1) {
        leftHeld = true; // (another screen takes the click; the button is held all the same)
      } else {
        rightHeld = true;
      }
      return;
    }
    if (game.getResult() == null) {
      click(lowResX, lowResY, button, true); // (after the level's end: the result requester)
    }
    if (button == 1) {
      leftHeld = true;
    } else {
      rightHeld = true;
      rightFirstFrame = true;
      rightPressX = lowResX;
      rightPressY = lowResY;
    }
  }

  public void released(int button) {
    if (button == 1) {
      leftHeld = false;
    } else {
      rightHeld = false;
      rightFirstFrame = false;
    }
  }

  /**
   * (01BA:18E3, 1F2D) Before each tick: tool 0x1C moves the storm cloud to the point under the mouse; with any other
   * tool than cloud and lightning the cloud ends as soon as the mouse is over the land again (01BA:1908; the original
   * notes at 0xC247 that there was a cloud in the last tick); with tool 0x1E (lightning) a held left button strikes
   * again, releasing it ends the cloud, and so does the mouse off the land; tool 0x32 (batholith) works while the left
   * button is held.
   */
  @Override
  public void beforeTick() {
    if (!active) {
      return;
    }
    final PickedPoint point = screen.pickPoint(getMouseX(), getMouseY());
    final Command tool = getTool();
    final int human = getHuman();
    if (point == null || point.screenY() == 0) {
      if (tool == Command.LIGHTNING) {
        game.queueCommand(human, Command.CLOUD_END, 0, 0);
      }
      return;
    }
    if (tool == Command.CLOUD) {
      game.queueCommand(human, Command.CLOUD, Bits.unsignedByte(point.x()), Bits.unsignedByte(point.y()));
    } else if (tool != Command.LIGHTNING && tool != Command.CLOUD_END && getPlayer().isStormCloudActive()) {
      game.queueCommand(human, Command.CLOUD_END, 0, 0); // (01BA:1908) another tool was chosen: the cloud ends
    }
    if (tool == Command.LIGHTNING || tool == Command.BATHOLITH_2) {
      if (leftHeld) {
        leftClickInView(point.x(), point.y(), tool, human, getMouseX(), getMouseY());
      } else if (tool == Command.LIGHTNING) {
        // (01BA:1F52) released: tool 0x20, handled as a click at once -- the cloud ends
        setTool(Command.CLOUD_END);
        leftClickInView(point.x(), point.y(), Command.CLOUD_END, human, getMouseX(), getMouseY());
      } else {
        setTool(Command.RAISE);
      }
    }
  }

  /**
   * (01BA:1AE6) Every frame (30 per second) while the right button is held, the original runs its click routine again
   * with the current mouse: dragging over the map moves the close-up, the magnet button and the hero icons follow their
   * figure. (01BA:5786) The colosseum brings its figure into the close-up while the button, pressed on it, is held.
   */
  public void repeatHeldRightButton() {
    if (!active) {
      return;
    }
    if (!rightHeld || game.getResult() != null) {
      return;
    }
    if (rightFirstFrame) {
      rightFirstFrame = false;
    } else {
      click(getMouseX(), getMouseY(), 3, false);
    }
    int pressX = rightPressX;
    int pressY = rightPressY;
    final BigTable table = screen.getLayout() == 8 ? screen.getBigTable() : null;
    if (table != null) {
      final ScreenPoint point = screen.getShownScreenPoint(table, 2 * pressX, 2 * pressY);
      pressX = point != null ? point.x() / 2 : -1000;
      pressY = point != null ? point.y() / 2 : -1000;
    }
    if (screen.getLayout() == 8 && 245 <= pressX && pressX < 315 && 0 <= pressY && pressY < 46) { // (01BA:2E48)
      final GameObject queried = gameState.getScreen().getShownFigure();
      if (queried.isExisting()) {
        focus.viewTo(queried);
      }
    }
  }

  // -- keyboard -------------------------------------------------------------------------------------------------

  /**
   * (01BA:C8A5) A key went down / up (PC scancode).
   */
  public void keyEvent(int scancode, boolean down) {
    keyboard.keyEvent(scancode, down);
  }

  /**
   * Was Tab used for a click since it went down? (Tab alone switches the developer view)
   */
  public boolean isTabClicked() {
    return keyboard.isTabClicked();
  }

  boolean isKeyHeld(int scancode) {
    return keyboard.isHeld(scancode);
  }

  /**
   * What a key on the game screen asks of the program around it, because the game screen cannot do it itself.
   */
  public enum KeyAction {

    NONE,
    PAUSE,
    QUIT_MAP,
    FULL_SCREEN,
    GAME_REQUESTER
  }

  /**
   * (1C0E:000A) The keys of the game screen, every frame (from the click routine 01BA:1AC1). Keys taken are cleared;
   * the cursor keys work while held.
   *
   * <pre>
   *   Shift + Esc   QUIT MAP (command 112)
   *   Alt + 1-6     a neutral creature at the cursor for 60,000 mana (special code MAGGIE, option 0x10)
   *   Alt + C       the game becomes a custom game (0xB3A8 = 4)
   *   F9            +10,000 mana (special code OBLIVIOUS, option 1)
   *   F10           pause (0xB368)
   *   F1-F6         element;  1-5  the effect icons 1-5 of the element
   *   F7            FULL SCREEN on / off
   *   S J F G       settle, join, fight, go to the papal magnet
   *   /             query tool
   *   cursor keys   the close-up diagonally, Home / PgUp / End / PgDn along x / y
   *   - / =         GAME SPEED (0xB3AC) +1 / -1 (0..15; not in a two player game)
   *   R             the game requester (command 118)
   * </pre>
   */
  public KeyAction handleOriginalKeys() {
    if (!keyboard.isAnyKeyPressed()) {
      return KeyAction.NONE;
    }
    final int human = getHuman();
    if (keyboard.isHeld(Keyboard.KEY_ESCAPE) && keyboard.isHeld(Keyboard.KEY_SHIFT)) {
      keyboard.release(Keyboard.KEY_ESCAPE);
      keyboard.release(Keyboard.KEY_SHIFT);
      return KeyAction.QUIT_MAP;
    }
    final boolean networkGame = game.isCommandSinkSet(); // (these keys change only this computer's game)
    if (gameState.getSpecialCodes().isOn(SpecialCode.MAGGIE) && keyboard.isHeld(Keyboard.KEY_ALT) && !networkGame) {
      handleMaggieKeys(human);
    }
    if (keyboard.isHeld(Keyboard.KEY_C) && keyboard.isHeld(Keyboard.KEY_ALT) && !networkGame) {
      gameState.getLevel().setKind(GameKind.CUSTOM);
      screen.setMessage(Text.get("msg.altC"));
      return KeyAction.NONE;
    }
    if (gameState.getSpecialCodes().isOn(SpecialCode.OBLIVIOUS) && keyboard.take(Keyboard.KEY_F9)) {
      game.queueCommand(human, Command.ADD_MANA, Bits.unsignedByte(OBLIVIOUS_MANA), OBLIVIOUS_MANA / 256);
      screen.setMessage(Text.get("msg.oblivious"));
      return KeyAction.NONE;
    }
    if (keyboard.take(Keyboard.KEY_F10)) {
      gameState.getProgress().togglePaused();
      return KeyAction.PAUSE;
    }
    for (int group = 0; group < ELEMENTS; group++) {
      if (keyboard.take(Keyboard.KEY_F1 + group)) {
        playClickSound();
        gameState.getScreen().setSelectedElement(group);
        screen.setMessage(Text.format("msg.element", Text.get("element." + group)));
        return KeyAction.NONE;
      }
    }
    for (int icon = 0; icon < EFFECT_KEYS; icon++) {
      if (keyboard.take(Keyboard.KEY_1 + icon)) {
        clickIcon(PanelTarget.effect(icon), 1, false);
      }
    }
    if (keyboard.take(Keyboard.KEY_F7)) {
      return KeyAction.FULL_SCREEN;
    }
    for (int index = 0; index < BEHAVIOUR_KEYS.length; index++) {
      if (keyboard.take(BEHAVIOUR_KEYS[index])) {
        playClickSound();
        game.queueCommand(human, BEHAVIOUR_COMMANDS[index], 0, 0);
        screen.setMessage(Text.format("msg.behaviour", getEffectName(BEHAVIOUR_COMMANDS[index])));
      }
    }
    if (keyboard.take(Keyboard.KEY_SLASH)) {
      setTool(Command.QUERY);
    }
    handleScrollKeys();
    if (!gameState.getLevel().isKind(GameKind.TWO_PLAYER)) {
      if (keyboard.take(Keyboard.KEY_EQUALS)) {
        gameState.getProgress().setSpeed(Math.max(0, gameState.getProgress().getSpeed() - 1));
      }
      if (keyboard.take(Keyboard.KEY_MINUS)) {
        gameState.getProgress().setSpeed(Math.min(MAX_GAME_SPEED, gameState.getProgress().getSpeed() + 1));
      }
    }
    if (keyboard.take(Keyboard.KEY_R)) {
      playClickSound();
      return KeyAction.GAME_REQUESTER;
    }
    return KeyAction.NONE;
  }

  /**
   * (special code MAGGIE) Alt + 1-6: a neutral creature at the point under the mouse for 60,000 mana.
   */
  private void handleMaggieKeys(int human) {
    for (int creature = 0; creature < NEUTRAL_CREATURES; creature++) {
      if (keyboard.take(Keyboard.KEY_1 + creature)) {
        final Player player = getPlayer();
        final long mana = (int) player.getMana() - MAGGIE_COST;
        if (mana >= 0) {
          player.setMana((int) mana);
          keyboard.release(Keyboard.KEY_ALT);
          final PickedPoint point = screen.pickPoint(getMouseX(), getMouseY());
          final Command command = Command.ofNeutralCreature(creature);
          game.queueCommand(human, command, point == null ? 0 : point.x(), point == null ? 0 : point.y());
          screen.setMessage(Text.format("msg.maggie", getEffectName(command)));
        }
        return;
      }
    }
  }

  /**
   * The cursor keys move the close-up while they are held (01BA:47C1 in the tick).
   */
  private void handleScrollKeys() {
    int moveX = 0;
    int moveY = 0;
    for (final int[] scroll : SCROLL_KEYS) {
      if (keyboard.isHeld(scroll[0])) {
        moveX += scroll[1];
        moveY += scroll[2];
      }
    }
    if (moveX != 0 || moveY != 0) {
      screen.setOriginX(GameScreen.clampOrigin(screen.getOriginX() + moveX));
      screen.setOriginY(GameScreen.clampOrigin(screen.getOriginY() + moveY));
    }
  }

  /**
   * (extension; not with --original) The mouse at an edge of the window moves the close-up as the cursor key of that
   * side would, every frame: top (-1, -1), bottom (+1, +1), left (-1, +1), right (+1, -1); in a corner both. edges:
   * {top, bottom, left, right} touched.
   */
  public boolean scrollAtEdge(boolean top, boolean bottom, boolean left, boolean right) {
    final int moveX = (top ? -1 : 0) + (bottom ? 1 : 0) + (left ? -1 : 0) + (right ? 1 : 0);
    final int moveY = (top ? -1 : 0) + (bottom ? 1 : 0) + (left ? 1 : 0) + (right ? -1 : 0);
    if (!(top || bottom || left || right)) {
      return false;
    }
    screen.setOriginX(GameScreen.clampOrigin(screen.getOriginX() + moveX));
    screen.setOriginY(GameScreen.clampOrigin(screen.getOriginY() + moveY));
    return true;
  }

  // -- the paint mode and its scenario editor ------------------------------------------

  /**
   * True while a scenario field takes typed digits (the game stands still, keys go there).
   */
  public boolean isScenarioEditing() {
    return screen.getScenario().isEditing();
  }

  /**
   * The number typed into a scenario field goes into the entry (the command only even and below 0x80; the original
   * takes only odd ones, so none could be entered).
   */
  public void commitScenario() {
    showMessage(screen.getScenario().commit());
  }

  /**
   * Typing into a scenario field: digits, "BACKSPACE", "ENTER" takes the number, "ESCAPE" drops it.
   */
  public void typeIntoScenario(String key, String text) {
    showMessage(screen.getScenario().key(key, text));
  }

  private void showMessage(String message) {
    if (message != null) {
      screen.setMessage(message);
    }
  }

  void setActive(boolean active) {
    this.active = active;
  }

  void setMouseLimitWidth(int mouseLimitWidth) {
    this.mouseLimitWidth = mouseLimitWidth;
  }

  void setMouseLimitHeight(int mouseLimitHeight) {
    this.mouseLimitHeight = mouseLimitHeight;
  }
}
