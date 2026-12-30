package pop2.logic;

import java.util.Arrays;
import java.util.List;

/**
 * Everything the game keeps while it runs: the figures, effects and other objects, the map, the deities, the scenario,
 * the level, the course of the game and what this computer's screen shows. Each of them is a class of its own; this one
 * holds them together and always shows the present tick. (GameSnapshot is a copy of one tick that no longer changes.)
 *
 * <p>It also turns them into the memory of the original program and back (toImage, loadImage). Saved games and the
 * two-player game need that: a saved game is the beginning of that memory, so games go back and forth between the
 * original and this program.
 *
 * <p>Single bytes can still be read under their old addresses (getByte). Only faults of the original need that, where
 * it looks at a wrong place in its memory, for example behind the end of the map.
 */
public final class GameState {

  /**
   * The size of the data segment.
   */
  static final int SEGMENT_SIZE = 0x10000;

  /**
   * The length of a saved game: the memory up to here (45998 bytes).
   */
  private static final int SAVED_GAME_SIZE = 0xB3AE;

  /**
   * Where the original ends the name on the deity screen with a mark.
   */
  private static final int DEITY_NAME_END = 0xB3A4;

  private static final byte NAME_END_MARK = (byte) 0xFF;

  /**
   * Where the lists of objects begin in the original's memory, and how many objects they have.
   */
  static final int EFFECTS_START = 0x3CF0;

  private static final int MAGNETS_START = 0x4FB0;
  static final int WALLS_START = 0x5106;
  private static final int SCENERY_START = 0x5746;

  private static final int FIGURES = 300;
  private static final int EFFECTS = 150;
  private static final int MAGNETS = 3;
  private static final int WALL_PIECES = 100;
  private static final int SCENERY = 150;

  /**
   * The bytes nobody knows a meaning for, at their old addresses. (At the other places it holds old values.)
   */
  private final byte[] bytes = new byte[SEGMENT_SIZE];

  /**
   * The objects of the game. The first figure is "no object" (GameObject.none).
   */
  private final ObjectList<Figure> figures =
      new ObjectList<>(0, Figure.SIZE, FIGURES, address -> new Figure(this, address));

  private final ObjectList<Effect> effects =
      new ObjectList<>(EFFECTS_START, Effect.SIZE, EFFECTS, address -> new Effect(this, address));

  /**
   * The papal magnets of deity 1 and 2 (the first one is not used).
   */
  private final ObjectList<GameObject> magnets =
      new ObjectList<>(MAGNETS_START, GameObject.SIZE, MAGNETS, address -> new GameObject(this, address));

  private final ObjectList<WallPiece> wallPieces =
      new ObjectList<>(WALLS_START, WallPiece.SIZE, WALL_PIECES, address -> new WallPiece(this, address));

  /**
   * Trees and rocks.
   */
  private final ObjectList<GameObject> scenery =
      new ObjectList<>(SCENERY_START, GameObject.SIZE, SCENERY, address -> new GameObject(this, address));

  private final Scenario scenario = new Scenario(this);
  private final Players players = new Players(this);
  private final LandMap landMap = new LandMap(this);

  private final LevelInfo level = new LevelInfo();
  private final GameProgress progress = new GameProgress();
  private final GameRandom random = new GameRandom();
  private final ScreenState screen = new ScreenState(this);
  private final SpecialCodes specialCodes = new SpecialCodes();

  /**
   * The lists and tables, in the order of their addresses.
   */
  private final MemoryPart[] parts = {figures, effects, magnets, scenario, wallPieces, scenery, players, landMap};

  private final MemoryVariables[] variables = {level, progress, random, screen, specialCodes};

  /**
   * From a memory image of the original or a saved game, which is shorter.
   */
  public GameState(byte[] image) {
    loadImage(Arrays.copyOf(image, SEGMENT_SIZE));
  }

  /**
   * Walkers, settlements and creatures.
   */
  public ObjectList<Figure> getFigures() {
    return figures;
  }

  public ObjectList<Effect> getEffects() {
    return effects;
  }

  /**
   * The papal magnets, by the number of the deity.
   */
  public ObjectList<GameObject> getMagnets() {
    return magnets;
  }

  ObjectList<WallPiece> getWallPieces() {
    return wallPieces;
  }

  ObjectList<GameObject> getScenery() {
    return scenery;
  }

  /**
   * The object with this address (0: "no object"). A damaged saved game may have an address where none begins; then it
   * is an empty object that belongs to no list.
   */
  GameObject getObject(int address) {
    for (final ObjectList<? extends GameObject> list : List.of(figures, effects, magnets, wallPieces, scenery)) {
      final GameObject object = list.find(address);
      if (object != null) {
        return object;
      }
    }
    return clear(new GameObject(this, address), GameObject.SIZE);
  }

  /**
   * The figure with this address; see getObject.
   */
  Figure getFigure(int address) {
    final Figure figure = figures.find(address);
    return figure != null ? figure : clear(new Figure(this, address), Figure.SIZE);
  }

  /**
   * The effect whose place begins so many bytes after the first one; see getObject.
   */
  Effect getEffect(int distance) {
    final Effect effect = effects.find(EFFECTS_START + distance);
    return effect != null ? effect : clear(new Effect(this, EFFECTS_START + distance), Effect.SIZE);
  }

  /**
   * The piece of a wall whose place begins so many bytes after the first one; see getObject.
   */
  WallPiece getWallPiece(int distance) {
    final WallPiece piece = wallPieces.find(WALLS_START + distance);
    return piece != null ? piece : clear(new WallPiece(this, WALLS_START + distance), WallPiece.SIZE);
  }

  private static <T extends GameObject> T clear(T object, int size) {
    object.read(new MemoryImage(new byte[size], 0));
    return object;
  }

  /**
   * The cells of the map.
   */
  public LandMap getLandMap() {
    return landMap;
  }

  public Scenario getScenario() {
    return scenario;
  }

  /**
   * What belongs to deity 1 or 2 (0: the neutral side).
   */
  public Player getPlayer(int deity) {
    return players.getPlayer(deity);
  }

  /**
   * The player of an owner number as the original picks it: owner 0 counts as deity 1, above 2 as the neutral side.
   */
  Player getPlayerOfOwner(int owner) {
    return players.getPlayer(owner == 0 ? 1 : owner <= 2 ? owner : 0);
  }

  public LevelInfo getLevel() {
    return level;
  }

  public GameProgress getProgress() {
    return progress;
  }

  public GameRandom getRandom() {
    return random;
  }

  public ScreenState getScreen() {
    return screen;
  }

  public SpecialCodes getSpecialCodes() {
    return specialCodes;
  }

  /**
   * Sets the end mark of the original's name on the deity screen, which only the saved games still hold.
   */
  public void markDeityNameEnd() {
    bytes[DEITY_NAME_END] = NAME_END_MARK;
  }

  // -- the original's memory as a whole ------------------------------------------------------------------------------

  /**
   * Everything as the original has it in its memory: for the two-player game, to go back to an earlier tick and for
   * check sums.
   */
  public byte[] toImage() {
    final byte[] image = bytes.clone();
    for (final MemoryPart part : parts) {
      part.write(new MemoryImage(image, part.getStart()));
    }
    writeVariables(image);
    return image;
  }

  /**
   * The bytes of a saved game: the memory without its end, as the original stores it.
   */
  public byte[] toSavedGame() {
    return Arrays.copyOf(toImage(), SAVED_GAME_SIZE);
  }

  /**
   * Takes over a saved game; what it does not hold (the special codes) stays.
   */
  public void loadSavedGame(byte[] savedGame) {
    final byte[] image = toImage();
    System.arraycopy(savedGame, 0, image, 0, Math.min(savedGame.length, SAVED_GAME_SIZE));
    loadImage(image);
  }

  /**
   * Takes over the memory image of the other computer in a two-player game, but keeps what belongs to this one's
   * screen.
   */
  void loadSharedImage(byte[] image) {
    final byte[] whole = image.clone();
    screen.write(new MemoryImage(whole, 0));
    players.writeLandRules(new MemoryImage(whole, 0));
    loadImage(whole);
  }

  /**
   * A copy of a memory image without what belongs to the screen of one computer: the same on both computers of a
   * two-player game.
   */
  static byte[] toSharedImage(byte[] image) {
    final byte[] shared = image.clone();
    ScreenState.clear(new MemoryImage(shared, 0));
    Players.clearLandRules(new MemoryImage(shared, 0));
    return shared;
  }

  /**
   * Clears what a new level begins without: everything but the kind of game, its settings and the special codes.
   */
  void clearForNewLevel() {
    final byte[] image = toImage();
    Arrays.fill(image, 0, LevelInfo.WORLD_TYPE, (byte) 0);
    loadImage(image);
  }

  /**
   * Takes over an image of the whole memory.
   */
  public void loadImage(byte[] image) {
    System.arraycopy(image, 0, bytes, 0, bytes.length);
    for (final MemoryPart part : parts) {
      part.read(new MemoryImage(bytes, part.getStart()));
    }
    for (final MemoryVariables group : variables) {
      group.read(new MemoryImage(bytes, 0));
    }
  }

  private void writeVariables(byte[] image) {
    for (final MemoryVariables group : variables) {
      group.write(new MemoryImage(image, 0));
    }
  }

  // -- single bytes under their old addresses ------------------------------------------------------------------------

  /**
   * The byte the original has at this address.
   */
  int getByte(int address) {
    final MemoryPart part = findPart(address);
    if (part != null) {
      return part.getByte(address);
    }
    writeVariables(bytes);
    return Bits.unsignedByte(bytes[address]);
  }

  private int getWord(int address) {
    return getByte(address) + 256 * getByte(address + 1);
  }

  /**
   * A number of 32 bits.
   */
  long getDword(int address) {
    return Bits.toDword(getWord(address + 2), getWord(address));
  }

  private void setByte(int address, int value) {
    final MemoryPart part = findPart(address);
    if (part != null) {
      part.setByte(address, value);
      return;
    }
    writeVariables(bytes);
    bytes[address] = (byte) value;
    for (final MemoryVariables group : variables) {
      group.read(new MemoryImage(bytes, 0));
    }
  }

  public void setWord(int address, int value) {
    setByte(address, value);
    setByte(address + 1, Bits.unsignedWord(value) / 256);
  }

  /**
   * The list or table that has this address, or null.
   */
  private MemoryPart findPart(int address) {
    if (address >= LandMap.END) {
      return null;
    }
    for (final MemoryPart part : parts) {
      if (part.isCovering(address)) {
        return part;
      }
    }
    return null;
  }
}
