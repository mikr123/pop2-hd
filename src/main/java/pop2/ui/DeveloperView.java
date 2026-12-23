package pop2.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import pop2.gfx.Colour;
import pop2.gfx.Picture;
import pop2.logic.Billing;
import pop2.logic.Bits;
import pop2.logic.CellPoint;
import pop2.logic.Command;
import pop2.logic.CommandResult;
import pop2.logic.Figure;
import pop2.logic.Game;
import pop2.logic.GameObject;
import pop2.logic.GameState;
import pop2.logic.Player;
import pop2.logic.SpecialCode;
import pop2.text.Text;

/**
 * The developer view (Tab): the close-up on the whole window with the overview map, the numbers of both deities, the
 * effect bar and the message; clicks raise / lower or cast the chosen effect, keys choose effects, scroll, pause, save;
 * key O the markers.
 */
final class DeveloperView {

  /**
   * Colours of the markers in the developer view: walkers of the good and the bad god, neutral walkers, effects.
   */
  private static final int DEVELOPER_GOOD = Colour.of(255, 230, 0);

  private static final int DEVELOPER_BAD = Colour.of(255, 50, 50);

  private static final int DEVELOPER_NEUTRAL = Colour.of(230, 230, 230);

  private static final int DEVELOPER_EFFECT = Colour.of(200, 200, 200);

  /**
   * A marker is a ring: the points between these distances from its centre.
   */
  private static final double MARKER_INNER_RADIUS = 3;

  private static final double MARKER_OUTER_RADIUS = 5;

  /**
   * At most this many records of one cell get a marker.
   */
  private static final int MARKER_CHAIN_LIMIT = 256;

  /**
   * MAGGIE: mana a neutral creature costs.
   */
  private static final long MAGGIE_COST = 60_000L;

  /**
   * The effect chosen with the keys (null: raise / lower), its direction, and whether the markers are on (key O).
   */
  private Command developerEffect;

  private int developerDirection;
  private boolean showMarkers;

  private final GameScreen screen;
  private final Game game;
  private final GameState gameState;
  private final Path gameDir;
  private final DeveloperHost host;

  DeveloperView(GameScreen screen, Path gameDir, DeveloperHost host) {
    this.screen = screen;
    this.game = screen.getGame();
    this.gameState = screen.getGameState();
    this.gameDir = gameDir;
    this.host = host;
  }

  /**
   * The label of the chosen effect for the line after a tick ("raise / lower" without one).
   */
  String getChosenEffectLabel() {
    return developerEffect != null ? Game.getEffectLabel(developerEffect) : Text.get("dev.raiseLower");
  }

  /**
   * The direction (0 - 3) for the earthquake, basalt and the wind.
   */
  int getDirection() {
    return developerDirection;
  }

  /**
   * A key of the developer view and the effect it chooses.
   */
  private record EffectKey(String key, Command command) {
  }

  /**
   * The developer view's keys, in the order of the effect bar.
   */
  private static final EffectKey[] EFFECT_KEYS = {
    new EffectKey("1", Command.FIRE_COLUMN),
    new EffectKey("2", Command.WHIRLWIND),
    new EffectKey("3", Command.WHIRLPOOL),
    new EffectKey("4", Command.CLOUD),
    new EffectKey("5", Command.LIGHTNING),
    new EffectKey("6", Command.EARTHQUAKE),
    new EffectKey("7", Command.BATHOLITH),
    new EffectKey("8", Command.VOLCANO),
    new EffectKey("9", Command.STORM),
    new EffectKey("0", Command.BASALT),
    new EffectKey("w", Command.WIND),
    new EffectKey("f", Command.FUNGUS),
    new EffectKey("t", Command.TREES),
    new EffectKey("b", Command.FONTS),
    new EffectKey("m", Command.SWAMP),
    new EffectKey("l", Command.FLOWERS),
    new EffectKey("x", Command.FIRE_RAIN),
    new EffectKey("u", Command.TIDAL_WAVE),
    new EffectKey("c", Command.WALL),
    new EffectKey("k", Command.ROAD),
    new EffectKey("j", Command.ROAD_REMOVE),
    new EffectKey("v", Command.FIRE_BURST),
    new EffectKey("p", Command.PLAGUE),
    new EffectKey("a", Command.ARMAGEDDON),
    new EffectKey("F1", Command.PERSEUS),
    new EffectKey("F2", Command.ADONIS),
    new EffectKey("F3", Command.HERACLES),
    new EffectKey("F4", Command.ODYSSEUS),
    new EffectKey("F5", Command.ACHILLES),
    new EffectKey("F6", Command.HELEN),
    new EffectKey("n", Command.PAPAL_MAGNET),
    new EffectKey("F7", Command.SETTLE),
    new EffectKey("F8", Command.GO_TO_MAGNET),
    new EffectKey("F9", Command.JOIN),
    new EffectKey("F10", Command.FIGHT)
  };

  private Picture developerPicture;

  /**
   * The developer view on the whole window: the close-up, the overview map, the numbers of both deities (top right),
   * the effect bar (bottom: key, name, cost; grey not given, red not enough mana, yellow frame: chosen) and the
   * message.
   */
  Picture draw(int screenWidth, int screenHeight) {
    if (developerPicture == null
        || developerPicture.getWidth() != screenWidth
        || developerPicture.getHeight() != screenHeight) {
      developerPicture = new Picture(screenWidth, screenHeight);
    }
    final Picture target = developerPicture;
    screen.setDeveloperAnchorX((screenWidth - 64 * screen.getViewSize()) / 2 + (screen.getViewSize() - 1) * 32);
    screen.drawDeveloper(target);
    if (showMarkers) {
      drawMarkers(target);
    }
    final java.awt.image.BufferedImage text =
        new java.awt.image.BufferedImage(screenWidth, screenHeight, java.awt.image.BufferedImage.TYPE_INT_ARGB);
    final java.awt.Graphics2D graphics = text.createGraphics();
    graphics.setRenderingHint(
        java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    graphics.setFont(new java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 15));
    int y = 10;
    for (int owner = 1; owner <= 2; owner++) {
      final Player player = gameState.getPlayer(owner);
      graphics.setColor(owner == 1 ? new java.awt.Color(255, 230, 0) : new java.awt.Color(255, 80, 80));
      graphics.drawString(
          Text.format("dev.deity", owner, player.getMana(), player.getPopulation(), player.getSettlements()),
          screenWidth - 420,
          y + 14);
      y += 20;
    }
    drawEffectBar(graphics, screenWidth, screenHeight);
    graphics.setColor(java.awt.Color.WHITE);
    graphics.drawString(screen.getMessage(), 10, screenHeight - 24 + 14);
    graphics.dispose();
    final int[] pixels = text.getRGB(0, 0, screenWidth, screenHeight, null, 0, screenWidth);
    final int[] targetPixels = target.getPixelsToChange();
    for (int index = 0; index < pixels.length; index++) {
      if (Colour.alphaOf(pixels[index]) != 0) {
        targetPixels[index] = Picture.blendOpaque(pixels[index], targetPixels[index]);
      }
    }
    return target;
  }

  /**
   * Every effect with its key and current cost.
   */
  private void drawEffectBar(java.awt.Graphics2D graphics, int screenWidth, int screenHeight) {
    final java.awt.FontMetrics metrics = graphics.getFontMetrics();
    int x = 10;
    int y = screenHeight - 92;
    final int human = host.getHumanDeity();
    for (final EffectKey entry : EFFECT_KEYS) {
      final Command command = entry.command();
      final EffectState state = getEffectState(command, human);
      final boolean available = state.isAvailable();
      final java.awt.Color colour =
          !available
              ? new java.awt.Color(110, 110, 110)
              : state.isAffordable() ? java.awt.Color.WHITE : new java.awt.Color(255, 90, 90);
      final String label =
          entry.key()
              + " "
              + Text.get("devkey." + command.getCode())
              + (state.cost() != 0 && available ? " " + state.cost() : "");
      final int width = metrics.stringWidth(label);
      if (x + width > screenWidth - 10) {
        x = 10;
        y += 20;
      }
      if (developerEffect != null && developerEffect == command) {
        graphics.setColor(new java.awt.Color(255, 230, 0));
        graphics.drawRect(x - 3, y - 2, width + 6, 18);
      }
      graphics.setColor(colour);
      graphics.drawString(label, x, y + 14);
      x += width + 14;
    }
  }

  /**
   * What the developer view shows of an effect: whether the deity has it, can pay for it, and its cost.
   */
  private record EffectState(boolean isAvailable, boolean isAffordable, long cost) {
  }

  /**
   * Availability, affordability and cost of an effect for a deity, as the original's interface sees it.
   */
  private EffectState getEffectState(Command command, int owner) {
    final int slot = game.getPanelSlot(command);
    final Player player = gameState.getPlayer(owner);
    final boolean given = 0 <= slot && slot < Player.EFFECT_SLOTS && player.isEffectGiven(slot);
    final boolean free = command.getBilling() == Billing.FREE;
    final boolean available = free || given;
    final long cost = free ? 0 : game.getEffects().calculateCost(gameState, owner, slot);
    return new EffectState(available, free || cost <= player.getMana(), cost);
  }

  /**
   * (key O, the program's own) Markers on and off: circles on the records in the developer view, the outline of the
   * close-up on the overview map in the normal layout.
   */
  void toggleMarkers() {
    showMarkers = !showMarkers;
    screen.setShowViewOutline(showMarkers);
  }

  /**
   * (key O) Circles on the records linked into the cells of the developer view: objects by owner (1 yellow, 2 red,
   * others light grey), effect processes and magnets grey.
   */
  private void drawMarkers(Picture target) {
    final int mapCells = pop2.logic.Position.MAP_CELLS;
    for (int cellY = screen.getOriginY(); cellY < screen.getOriginY() + screen.getViewSize(); cellY++) {
      for (int cellX = screen.getOriginX(); cellX < screen.getOriginX() + screen.getViewSize(); cellX++) {
        if (cellX < 0 || cellX >= mapCells || cellY < 0 || cellY >= mapCells) {
          continue;
        }
        GameObject record = gameState.getLandMap().getCell(cellY * mapCells + cellX).getFirstObject();
        for (int visited = 0; record.isExisting() && visited < MARKER_CHAIN_LIMIT; visited++) {
          drawMarker(target, record, cellX, cellY);
          record = record.getNextInCell();
        }
      }
    }
  }

  /**
   * One circle at the fine position of a record linked into cell (cellX, cellY): objects by owner, effect processes and
   * magnets grey.
   */
  private void drawMarker(Picture target, GameObject record, int cellX, int cellY) {
    final double fineX = cellX - screen.getOriginX() + record.getFineX() / 256.0;
    final double fineY = cellY - screen.getOriginY() + record.getFineY() / 256.0;
    final int x = (int) (screen.getDeveloperAnchorX() + 32 + (fineX - fineY) * 32);
    final int y =
        (int)
            (screen.getDeveloperAnchorY()
                + 16
                + (fineX + fineY) * 16
                - 16 * (game.getWorld().getLevel(cellX, cellY) + 1));
    final int owner = record.getOwner();
    final int colour =
        record instanceof Figure
            ? owner == 1 ? DEVELOPER_GOOD : owner == 2 ? DEVELOPER_BAD : DEVELOPER_NEUTRAL
            : DEVELOPER_EFFECT;
    final int reach = (int) MARKER_OUTER_RADIUS;
    for (int down = -reach; down <= reach; down++) {
      for (int right = -reach; right <= reach; right++) {
        final double distance = Math.hypot(right, down);
        if (distance > MARKER_INNER_RADIUS && distance <= MARKER_OUTER_RADIUS) {
          target.setPixel(x + right, y + down, colour);
        }
      }
    }
  }

  /**
   * A click at window point (x, y): on the overview map the view goes there; else at the nearest corner point the
   * chosen effect (left button) or raise (left) / lower (right).
   */
  void click(int x, int y, int button) {
    final int across = Math.floorDiv(x - 10, 2) - 64;
    final int down = Math.floorDiv(y - 10, 2);
    final int cellX = Math.floorDiv(2 * down + across, 2);
    final int cellY = Math.floorDiv(2 * down - across, 2);
    if (0 <= cellX && cellX < 64 && 0 <= cellY && cellY < 64) {
      screen.moveViewTo(cellX - screen.getViewSize() / 2, cellY - screen.getViewSize() / 2);
      return;
    }
    final CellPoint point = screen.pickDeveloperPoint(x, y);
    if (point == null) {
      return;
    }
    final int human = host.getHumanDeity();
    if (developerEffect != null && button == 1) {
      final int pointX = Math.min(point.x(), 63);
      final int pointY = Math.min(point.y(), 63);
      if (!getEffectState(developerEffect, human).isAvailable()) {
        screen.setMessage(Text.format("dev.notGiven", Game.getEffectLabel(developerEffect)));
        return;
      }
      screen.setMessage(
          Text.format(
              "dev.at",
              game.requestCommand(human, developerEffect, pointX, pointY, developerDirection),
              pointX,
              pointY));
      return;
    }
    changeLand(point.x(), point.y(), button == 1, false);
  }

  /**
   * Raises / lowers corner point (x, y) for the human; checkRule: the land rule of the original's close-up applies (the
   * script outside the developer view). Returns the message.
   */
  String changeLand(int x, int y, boolean up, boolean checkRule) {
    final int human = host.getHumanDeity();
    if (checkRule && !screen.isLandAllowed(x, y)) {
      screen.setMessage(Text.get("dev.landNotAllowed"));
      return screen.getMessage();
    }
    if (!game.getEffects().isAffordable(gameState, human, 0)) {
      screen.setMessage(Text.get("dev.mana"));
      return screen.getMessage();
    }
    final CommandResult result = game.changeLand(human, up ? Command.RAISE : Command.LOWER, x, y);
    screen.setMessage(
        Text.format(
            "dev.land",
            Text.get(up ? "dev.raised" : "dev.lowered"),
            x,
            y,
            Text.get(result.isDone() ? "dev.done" : "dev.refused"),
            gameState.getProgress().getChangedCorners(),
            result.paid(),
            getMaxNeighbourStep()));
    return screen.getMessage();
  }

  /**
   * An effect by its name (spaces left out, or its last word) for deity 1; returns the message.
   */
  String cast(String name, int x, int y, int direction) {
    for (final Command command : Command.getEffects()) {
      final String effectName = command.getLogName();
      final String[] words = effectName.split(" ");
      if (name.equals(effectName.replace(" ", "")) || name.equals(words[words.length - 1])) {
        screen.setMessage(Text.format("dev.at", game.requestCommand(1, command, x, y, direction), x, y));
        return screen.getMessage();
      }
    }
    screen.setMessage(Text.format("dev.unknownEffect", name));
    return screen.getMessage();
  }

  /**
   * Returns true when the key was used. name: the key's name (letters small, "F1".."F12", "LEFT", "RIGHT", "UP",
   * "DOWN", "PAGE_UP", "PAGE_DOWN", "ESCAPE", "SPACE"), alt: Alt held.
   */
  boolean key(String name, boolean alt) {
    switch (name) {
      case "ESCAPE" -> { // back to the main menu (the level is given up)
        host.quitToMenu();
        return true;
      }
      case "LEFT", "RIGHT", "UP", "DOWN" -> {
        screen.moveViewTo(
            screen.getOriginX() + (name.equals("LEFT") ? -1 : name.equals("RIGHT") ? 1 : 0),
            screen.getOriginY() + (name.equals("UP") ? -1 : name.equals("DOWN") ? 1 : 0));
        return true;
      }
      case "s" -> {
        screen.setMessage(Text.format("dev.saved", save()));
        return true;
      }
      case "g", "SPACE" -> {
        host.togglePause();
        return true;
      }
      case "PAGE_UP", "PAGE_DOWN" -> {
        final int step = name.equals("PAGE_UP") ? 1 : -1;
        screen.setMessage(Text.format("dev.speed", host.changeSpeed(step)));
        return true;
      }
      case "o" -> {
        toggleMarkers();
        return true;
      }
      case "r" -> {
        developerEffect = null;
        screen.setMessage(Text.get("dev.raiseLower"));
        return true;
      }
      case "d" -> {
        developerDirection = (developerDirection + 1) % 4;
        screen.setMessage(Text.format("dev.direction", developerDirection));
        return true;
      }
      default -> {}
    }
    if (handleCheatKey(name, alt)) {
      return true;
    }
    for (final EffectKey entry : EFFECT_KEYS) {
      if (entry.key().equals(name)) {
        developerEffect = entry.command();
        screen.setMessage(
            Text.format(name.startsWith("F") ? "dev.hero" : "dev.effect", Game.getEffectLabel(developerEffect)));
        return true;
      }
    }
    return false;
  }

  /**
   * The special codes' keys in the developer view: MAGGIE (option 0x10) Alt + 1-6 puts a neutral creature at the middle
   * of the view for 60,000 mana; OBLIVIOUS (option 1) F9 queues command 120 (+10,000 mana).
   */
  private boolean handleCheatKey(String name, boolean alt) {
    final int human = host.getHumanDeity();
    if (gameState.getSpecialCodes().isOn(SpecialCode.MAGGIE)
        && alt
        && name.length() == 1
        && '1' <= name.charAt(0)
        && name.charAt(0) <= '6') {
      final Player player = gameState.getPlayer(human == 1 ? 1 : 2);
      final long mana = player.getMana();
      if (mana < MAGGIE_COST) {
        return true;
      }
      player.setMana((int) (mana - MAGGIE_COST));
      final Command command = Command.ofNeutralCreature(name.charAt(0) - '1');
      game.queueCommand(
          human,
          command,
          Math.min(screen.getOriginX() + screen.getViewSize() / 2, 63),
          Math.min(screen.getOriginY() + screen.getViewSize() / 2, 63));
      screen.setMessage(Text.format("dev.maggie", Game.getEffectLabel(command)));
      return true;
    }
    if (gameState.getSpecialCodes().isOn(SpecialCode.OBLIVIOUS) && name.equals("F9")) {
      game.queueCommand(
          human, Command.ADD_MANA, Bits.unsignedByte(Controls.OBLIVIOUS_MANA), Controls.OBLIVIOUS_MANA / 256);
      screen.setMessage(Text.get("dev.oblivious"));
      return true;
    }
    return false;
  }

  /**
   * The game next to the save game it came from, as NAME_EDIT.GAM (POPSAVE/PROTO_EDIT.GAM without one).
   */
  String save() {
    return save(getEditPath());
  }

  /**
   * NAME_EDIT.GAM next to the save game the game came from (POPSAVE/PROTO_EDIT.GAM without one).
   */
  private Path getEditPath() {
    final Path path = gameDir.resolve("POPSAVE").resolve("PROTO_EDIT.GAM");
    final String savePath = host.getSavePath();
    if (!savePath.equals("?")) {
      final Path given = Path.of(savePath);
      final String fileName = given.getFileName().toString();
      final int dot = fileName.lastIndexOf('.');
      return given.resolveSibling(
          (dot < 0 ? fileName : fileName.substring(0, dot)) + "_EDIT" + (dot < 0 ? "" : fileName.substring(dot)));
    }
    return path;
  }

  /**
   * The game (with the close-up's middle as the original's 8 x 8 close-up) written to a file; returns its name, or the
   * failure in brackets.
   */
  String save(Path path) {
    try {
      gameState
          .getScreen()
          .setView(
              screen.getOriginX() + (screen.getViewSize() - 8) / 2,
              screen.getOriginY() + (screen.getViewSize() - 8) / 2);
      Files.write(path, gameState.toSavedGame());
    } catch (IOException failure) {
      return "(" + failure.getMessage() + ")";
    }
    return path.toString();
  }

  /**
   * The largest height step between neighbouring corners (should be at most 1).
   */
  private int getMaxNeighbourStep() {
    game.getWorld().updateHeightsFromCells(0, 0, 64, 64);
    int worst = 0;
    final int[][] steps = {{1, 0}, {0, 1}, {1, 1}, {1, -1}};
    for (int y = 0; y <= 64; y++) {
      for (int x = 0; x <= 64; x++) {
        for (final int[] step : steps) {
          final int otherX = x + step[0];
          final int otherY = y + step[1];
          if (0 <= otherX && otherX <= 64 && 0 <= otherY && otherY <= 64) {
            worst =
                Math.max(
                    worst,
                    Math.abs(game.getWorld().getPointHeight(x, y) - game.getWorld().getPointHeight(otherX, otherY)));
          }
        }
      }
    }
    return worst;
  }
}
