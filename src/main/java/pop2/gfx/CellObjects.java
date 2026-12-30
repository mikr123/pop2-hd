package pop2.gfx;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import pop2.gfx.ViewRender.Anchor;
import pop2.gfx.ViewRender.Anchors;
import pop2.gfx.ViewRender.Draw;
import pop2.gfx.ViewRender.Extras;
import pop2.gfx.ViewRender.Glow;
import pop2.logic.Cell;
import pop2.logic.CodeTable;
import pop2.logic.Effect;
import pop2.logic.Figure;
import pop2.logic.GameObject;
import pop2.logic.GameState;
import pop2.logic.NeutralType;
import pop2.logic.ObjectFlag;
import pop2.logic.ObjectKind;
import pop2.logic.ObjectState;
import pop2.logic.Position;
import pop2.logic.Sequence;
import pop2.logic.TileFlag;
import pop2.logic.Walker;

/**
 * Finds the pictures of everything that stands on one cell of the close-up, in drawing order: walkers, settlements with
 * their flags and marks, trees, effects, clouds. Used once per cell and picture.
 *
 * <p>The game walks the cell's object chain to its end and draws from the last object back to the first.
 */
public final class CellObjects {

  /**
   * How far above the ground a storm cloud and the thunderstorm cloud float (logic units).
   */
  private static final int SKY = 0x4B;

  private static final int THUNDER_UP = 0x50;
  private static final int MODEL_SKY = 165;

  /**
   * The anchor of a walker lies this far below the upper corner of its cell (logic units).
   */
  private static final int WALKER_ANCHOR = 72;

  /**
   * The height of a walker for the query tool.
   */
  private static final int WALKER_HEIGHT = 18;

  /**
   * Walls and outbuildings are anchored this far below the upper corner of their cell (logic units).
   */
  private static final int SETTLEMENT_PART_ANCHOR = 80;

  static final int LONGEST_CHAIN = 64;

  /**
   * Fine positions per cell.
   */
  private static final int CELL_SIZE = 256;

  private static final int CELL_MIDDLE = CELL_SIZE / 2;

  private final GameData gameData;
  private final GameState gameState;
  private final CellPlace place;
  private final Anchors anchors;
  private final Extras extras;
  private final Cell cell;
  private final PixelOffset logicOrigin;
  private final PictureParts parts;
  private final List<Draw> draws;

  /**
   * The objects of one cell; anchors (may be null) receives the figures the query tool can pick, extras (may be null)
   * are the program's extensions.
   */
  public CellObjects(GameData gameData, GameState gameState, CellPlace place, Anchors anchors, Extras extras) {
    this.gameData = gameData;
    this.gameState = gameState;
    this.place = place;
    this.anchors = anchors;
    this.extras = extras;
    cell = gameState.getLandMap().getCell(place.y() * Position.MAP_CELLS + place.x());
    logicOrigin = place.view().getLogicOrigin();
    parts = new PictureParts(gameData, logicOrigin, getFlagPhase(), findQueried());
    draws = parts.getDraws();
  }

  private int getFlagPhase() {
    return extras != null && extras.flagPhase() != null
        ? extras.flagPhase()
        : gameState.getProgress().getShortTick() % 2;
  }

  /**
   * The figure shown in the Colosseum while the query tool is chosen, else null.
   */
  private GameObject findQueried() {
    return gameState.getScreen().getToolCode() >= 0 ? gameState.getScreen().getShownFigure() : null;
  }

  /**
   * Finds all pictures, from the back to the front.
   */
  public List<Draw> findDraws() {
    addSettlementPart();
    noteFeet(
        new PixelOffset(CELL_MIDDLE, CELL_MIDDLE),
        2 * (place.getLogicY(cell.getLevel()) + CELL_MIDDLE / 16),
        new PixelOffset(0, 0),
        this::describeSettlementPart);
    final List<GameObject> chain = new ArrayList<>();
    for (GameObject object = cell.getFirstObject();
        object.isExisting() && chain.size() < LONGEST_CHAIN;
        object = object.getNextInCell()) {
      chain.add(object);
    }
    for (int index = chain.size() - 1; index >= 0; index--) {
      final GameObject object = chain.get(index);
      if (!ViewRender.isHiddenKind(object.getKind())) {
        final int start = draws.size();
        addObject(object);
        shift(object, start);
        if (extras == null || !extras.isShownByEngine(() -> describe(object))) {
          addGlow(object, start);
        }
        if (isSinking(object)) {
          sink(object.getSubtype(), start);
        }
        noteFeet(object);
      }
    }
    return draws;
  }

  /**
   * Notes where the pictures of the object stand.
   */
  private void noteFeet(GameObject object) {
    final PixelOffset shift = extras != null && extras.shift() != null ? extras.shift().get(object) : null;
    noteFeet(
        getFinePlace(object),
        getGroundRow(object),
        shift == null ? new PixelOffset(0, 0) : shift,
        () -> describe(object));
    if (extras != null
        && extras.defenders() != null
        && object instanceof Figure figure
        && figure.getState() == ObjectState.DEFEND) {
      extras
          .defenders()
          .add(createFoot(getFinePlace(object), getGroundRow(object), new PixelOffset(0, 0), describe(object)));
    }
  }

  private static PixelOffset getFinePlace(GameObject object) {
    return new PixelOffset(object.getFineX(), object.getFineY());
  }

  private int getGroundRow(GameObject object) {
    return 2 * (findGroundPoint(object).y() - WALKER_ANCHOR);
  }

  private LandScene.Foot createFoot(PixelOffset fine, int ground, PixelOffset shift, LandScene.Body body) {
    final double aside = shift.dx() / 64.0; // (one cell in x and minus one in y: 64 points)
    return new LandScene.Foot(
        place.x() + (double) fine.dx() / CELL_SIZE + aside,
        place.y() + (double) fine.dy() / CELL_SIZE - aside,
        place.view().anchorY() + LandScene.CLOSE_UP_TOP + ground + shift.dy(),
        body);
  }

  /**
   * Notes for the pictures added since the last time that they stand at this fine position of the cell, with the ground
   * this many points below the zero point of the logic units, all moved by an offset on the picture.
   */
  private void noteFeet(PixelOffset fine, int ground, PixelOffset shift, Supplier<LandScene.Body> body) {
    if (extras == null || extras.feet() == null || extras.feet().size() == draws.size()) {
      return;
    }
    final LandScene.Foot foot = createFoot(fine, ground, shift, body.get());
    while (extras.feet().size() < draws.size()) {
      extras.feet().add(foot);
    }
  }

  private LandScene.Body describeSettlementPart() {
    return new LandScene.Body(
        place.y() * Position.MAP_CELLS + place.x(),
        ObjectKind.NONE,
        ObjectState.NONE,
        cell.getSettlementPart(),
        0,
        null,
        findSettlementAround(),
        0,
        0,
        Set.of(),
        0,
        0);
  }

  /**
   * The settlement the wall or outbuilding on this cell belongs to, as LandScene.Body.sequence tells it.
   */
  private int findSettlementAround() {
    int found = 0;
    for (int index = 0; index < 9 && cell.getSettlementPart() != 0; index++) {
      final int x = place.x() + 1 - index % 3;
      final int y = place.y() + 1 - index / 3;
      if (x < 0 || y < 0 || x >= Position.MAP_CELLS || y >= Position.MAP_CELLS) {
        continue;
      }
      GameObject object = gameState.getLandMap().getCell(y * Position.MAP_CELLS + x).getFirstObject();
      for (int seen = 0; object.isExisting() && seen < LONGEST_CHAIN; seen++) {
        if (object.isKind(ObjectKind.SETTLEMENT)) {
          found = Math.max(found, object.getSubtype() * 9 + index);
        }
        object = object.getNextInCell();
      }
    }
    return found;
  }

  private LandScene.Body describe(GameObject object) {
    final Figure figure = object instanceof Figure found ? found : null;
    final boolean building = object.getKind() == ObjectKind.SETTLEMENT;
    final boolean hero = figure != null && figure.isFlag(ObjectFlag.HERO);
    final Walker walker = figure == null || building ? null : figure.getWalker();
    int form = building || figure == null ? object.getSubtype() : figure.getGraphicsClassLowByte() / 2 % 8;
    if (isSinking(object)) {
      form = getSunkDepth(object.getSubtype());
    } else if (figure != null && figure.isKind(ObjectKind.NEUTRAL)) {
      form = isTrailingPart(figure) ? 0 : figure.getNeutralType().ordinal();
    }
    return new LandScene.Body(
        System.identityHashCode(object),
        object.getKind(),
        figure == null ? ObjectState.NONE : figure.getState(),
        form,
        object.getOwner(),
        hero ? figure.getHeroType() : null,
        object.getAnimation(),
        getHeading(object, walker),
        building && figure != null ? parts.getFullness(figure) : 0,
        figure == null ? Set.of() : parts.findMarks(figure),
        getLift(object),
        isInSky(object) ? ((Effect) object).getStroke() : 0);
  }

  private static double getHeading(GameObject object, Walker walker) {
    if (walker != null) {
      return Math.atan2(walker.getSignedVelocityX(), walker.getSignedVelocityY());
    }
    final boolean directed = object.getKind() == ObjectKind.FIRE_RAY || object.getKind() == ObjectKind.TIDAL_WAVE;
    return directed && object instanceof Effect effect
        ? Math.atan2(effect.getSignedVelocityX(), effect.getSignedVelocityY())
        : 0;
  }

  /**
   * The creature that lowers the land has a second part, which follows it one cell behind.
   */
  private boolean isTrailingPart(Figure creature) {
    return creature.isNeutralType(NeutralType.LOWERS_LAND)
        && creature.getAnimation() >= gameData.getEntry(CodeTable.NEUTRAL_HOUSE_SEQUENCE, 0);
  }

  /**
   * Clouds of a model float higher than the original's pictures: they are wider and would cover what is struck below.
   */
  private int getLift(GameObject object) {
    final int highest = isInSky(object) || object.getKind() == ObjectKind.THUNDER_CLOUD ? MODEL_SKY : 0;
    return highest == 0 ? 0 : 2 * Math.min(highest, findGroundPoint(object).y() - getSkyTop());
  }

  // -- the kinds of objects ------------------------------------------------------------------------------------------

  /**
   * The wall or outbuilding of a settlement on the cell, below everything else: at the middle of the cell, without the
   * height of the ground.
   */
  private void addSettlementPart() {
    final int[] sequences = gameData.getSettlementPartSequences();
    final int part = cell.getSettlementPart();
    if (part != 0 && part < sequences.length && sequences[part] != 0) {
      parts.addParts(
          sequences[part],
          new LogicPoint(place.getLogicX(), place.getLogicY(cell.getLevel()) + SETTLEMENT_PART_ANCHOR));
    }
  }

  private void addObject(GameObject object) {
    final LogicPoint ground = findGroundPoint(object);
    if (isInSky(object)) {
      addStormOrBolt((Effect) object, ground);
      return;
    }
    if (object.getKind() == ObjectKind.THUNDER_CLOUD) {
      addThunderCloud(object, ground);
      return;
    }
    final ObjectSequence sequence = ViewRender.getObjectSequence(gameData, object);
    if (sequence == null) {
      return;
    }
    final LogicPoint anchor = new LogicPoint(ground.x(), ground.y() - WALKER_ANCHOR + sequence.anchorOffset());
    if (isSwimming(object)) {
      addSwimmingCreature(sequence.address(), anchor);
    } else if (object instanceof Figure figure && figure.isFigure()) {
      addFigure(figure, sequence.address(), anchor, ground);
    } else {
      parts.addParts(sequence.address(), anchor);
    }
  }

  /**
   * Where a walker at the object's place would have its anchor, on the ground inside the cell.
   */
  private LogicPoint findGroundPoint(GameObject object) {
    final int fineX = object.getFineX();
    final int fineY = object.getFineY();
    return new LogicPoint(
        place.getLogicX() + Math.floorDiv(fineX - fineY, 16),
        place.getLogicY(cell.getLevel()) + ViewRender.getGroundOffset(gameData, cell, fineX, fineY) + WALKER_ANCHOR);
  }

  /**
   * The top line of the screen in logic units.
   */
  private int getSkyTop() {
    return Math.floorDiv(-logicOrigin.dy(), 2);
  }

  private static boolean isInSky(GameObject object) {
    final ObjectKind kind = object.getKind();
    return object instanceof Effect && (kind == ObjectKind.STORM_CLOUD || kind == ObjectKind.LIGHTNING);
  }

  /**
   * Storm cloud (0x36) and lightning (0x2A): a column of lightning or rain hanging from the sky towards the ground; the
   * cloud floats SKY units up and also draws the extra sequence at +0x1A (on the ground).
   */
  private void addStormOrBolt(Effect effect, LogicPoint ground) {
    final int highest = ground.y() - SKY;
    final int boltFlags = effect.getTimer();
    if (!effect.isKind(ObjectKind.STORM_CLOUD)) {
      addColumn(boltFlags, new LogicPoint(ground.x(), highest), ground.y());
      return;
    }
    final LogicPoint top = new LogicPoint(ground.x(), Math.max(highest, getSkyTop()));
    if (boltFlags != 0) {
      addColumn(boltFlags, top, ground.y());
    }
    addSequence(effect.getImpactAnimation(), new LogicPoint(ground.x(), ground.y() + 8));
    addSequence(effect.getAnimation(), top);
  }

  /**
   * A column of lightning or rain (sequence 0xD30 + 4 (word +0x14 &amp; 1)) from the sky to the ground, at most SKY
   * units long.
   */
  private void addColumn(int boltFlags, LogicPoint top, int groundY) {
    int usedHeight = 0;
    for (final FramePart part : gameData.getFrameParts(Sequence.BOLT + 4 * (boltFlags % 2))) {
      final PictureParts.PlacedPart placed = parts.addPart(part, top);
      if (placed == null) {
        return;
      }
      final int belowGround = placed.logicY() + placed.halfHeight() - groundY;
      if (belowGround > 0) {
        // the piece reaches below the ground: the original then draws only
        // `belowGround` rows of it and skips it when that is more than its height
        draws.remove(draws.size() - 1);
        if (belowGround <= placed.halfHeight()) {
          parts.addSprite(gameData.getCroppedSprite(part.sprite(), belowGround), placed.logicX(), placed.logicY());
        }
      }
      usedHeight += placed.halfHeight();
      if (usedHeight >= SKY) {
        return;
      }
    }
  }

  /**
   * (01BA:0D33) The thunderstorm cloud: 80 units up, not above the screen.
   */
  private void addThunderCloud(GameObject cloud, LogicPoint ground) {
    addSequence(cloud.getAnimation(), new LogicPoint(ground.x(), Math.max(ground.y() - THUNDER_UP, getSkyTop())));
  }

  /**
   * Is this the creature that cracks the land, in water?
   */
  private boolean isSwimming(GameObject object) {
    return object.getKind() == ObjectKind.NEUTRAL
        && object instanceof Figure creature
        && creature.isNeutralType(NeutralType.CRACKS_LAND)
        && TileFlag.WATER.isIn(gameData.getTileClass()[cell.getTile()]);
  }

  /**
   * A swimming creature: only its second part, at the anchor itself.
   */
  private void addSwimmingCreature(int sequence, LogicPoint anchor) {
    final List<FramePart> all = gameData.getFrameParts(sequence);
    if (all.size() > 1) {
      parts.addPart(new FramePart(0, 0, all.get(1).sprite()), anchor);
    }
  }

  private void addFigure(Figure figure, int sequence, LogicPoint anchor, LogicPoint ground) {
    if (anchors != null) {
      noteForQuery(figure, sequence, anchor);
    }
    parts.addFigure(figure, sequence, anchor);
    if (figure.getState() == ObjectState.STRUCK_SETTLEMENT) { // (a burning settlement: + its own sequence)
      parts.addParts(figure.getAnimation(), ground);
    }
  }

  /**
   * Remembers a figure the query tool can pick (01BA:09BE, 0BAD): walkers in the walking states with an owner, and
   * settlements with the height of their last part that is not the flag.
   */
  private void noteForQuery(Figure figure, int sequence, LogicPoint anchor) {
    final int lowResX = anchor.x() + Math.floorDiv(logicOrigin.dx(), 2);
    final int lowResY = anchor.y() + Math.floorDiv(logicOrigin.dy(), 2);
    if (figure.getState() == ObjectState.SETTLEMENT) { // (0x1E, burning: 01BA:0BEE, no query)
      for (final FramePart part : gameData.getFrameParts(sequence)) {
        if (part.sprite() != PictureParts.FLAG_SPRITE && gameData.isDrawable(part.sprite())) {
          anchors.setCarry(gameData.getSprites().get(part.sprite()).getHeight() / 2);
        }
      }
      anchors.getFound().add(new Anchor(figure, 'h', lowResX, lowResY, anchors.getCarry()));
    } else if (figure.getOwner() != 0 && ViewRender.isWalkState(figure.getState())) {
      anchors.getFound().add(new Anchor(figure, 'w', lowResX, lowResY, WALKER_HEIGHT));
    }
  }

  /**
   * The parts of a sequence step, if it is one.
   */
  private void addSequence(int sequence, LogicPoint anchor) {
    if (ViewRender.isSequenceStep(sequence)) {
      parts.addParts(sequence, anchor);
    }
  }

  // -- changes to the pictures of one object (from start on) ---------------------------------------------------------

  /**
   * Smooth movement: moves the object's pictures to where it is between two ticks.
   */
  private void shift(GameObject object, int start) {
    final PixelOffset offset = extras != null && extras.shift() != null ? extras.shift().get(object) : null;
    if (offset == null) {
      return;
    }
    for (int index = start; index < draws.size(); index++) {
      final Draw draw = draws.get(index);
      draws.set(index, new Draw(draw.sprite(), draw.x() + offset.dx(), draw.y() + offset.dy(), draw.visibleRows()));
    }
  }

  /**
   * Notes the object's glowing parts for the bloom. Of storm cloud and lightning only the lightning column glows.
   */
  private void addGlow(GameObject object, int start) {
    if (extras == null || extras.glow() == null) {
      return;
    }
    final boolean sky = isInSky(object);
    final String kind = sky ? "bolt" : getGlowKind(object, extras.glowHome());
    if (kind == null) {
      return;
    }
    for (final Draw draw : draws.subList(start, draws.size())) {
      if (!sky || gameData.isBoltSprite(draw.sprite())) {
        extras.glow().add(new Glow(getStillFlag(draw), kind));
      }
    }
  }

  /**
   * What glows with the bloom: effect processes by kind (fire column, volcanic bombs, fire burst, lava), a burning man
   * (kind 6), a burning settlement (state 0x1E) or one catching fire (0x28), a settlement of the deity `home`, a
   * burning tree (scenery kind 0x1E while byte +1 is 0); else null.
   */
  private static String getGlowKind(GameObject object, int home) {
    final ObjectKind kind = object.getKind();
    if (object instanceof Effect) {
      return switch (kind) {
        case FIRE_COLUMN, VOLCANO_BOMB, FIRE_RAY -> "fire";
        case LAVA -> "lava";
        default -> null;
      };
    }
    if (object instanceof Figure figure) {
      final ObjectState state = figure.getState();
      if (object.getOwner() != 0
          && (kind == ObjectKind.BURNING_PERSON
              || state == ObjectState.STRUCK_SETTLEMENT
              || state == ObjectState.BURNING_SETTLEMENT)) {
        return "fire";
      }
      if (home != 0 && kind == ObjectKind.SETTLEMENT && object.getOwner() == home && state == ObjectState.SETTLEMENT) {
        return "home";
      }
    }
    if (kind == ObjectKind.BURNING_TREE && object.getSubtype() == 0) {
      return "fire";
    }
    return null;
  }

  /**
   * A waving flag glows with its first picture, placed as that one would be.
   */
  private Draw getStillFlag(Draw draw) {
    final int sprite = draw.sprite();
    final int flagPicture = sprite - PictureParts.FLAG_SPRITE;
    if (flagPicture != 1 && flagPicture != 3) {
      return draw;
    }
    final Picture shown = gameData.getSprites().get(sprite);
    final Picture first = gameData.getSprites().get(sprite - 1);
    return new Draw(
        sprite - 1,
        draw.x() + 2 * (shown.getWidth() / 4 - first.getWidth() / 4),
        draw.y() + 2 * (shown.getHeight() / 2 - first.getHeight() / 2),
        draw.visibleRows());
  }

  /**
   * Is this a tree or a rock that sinks into the ground (byte +1 not 0)?
   */
  private static boolean isSinking(GameObject object) {
    return switch (object.getKind()) {
      case TREE, ROCK, BURNING_TREE -> object.getSubtype() != 0;
      default -> false;
    };
  }

  /**
   * A sinking tree or rock: drawn |counter| units lower and cut off at its normal bottom line.
   */
  private void sink(int counter, int start) {
    final int depth = getSunkDepth(counter);
    for (int index = draws.size() - 1; index >= start; index--) {
      final Draw draw = draws.get(index);
      final int visibleRows = gameData.getSprites().get(draw.sprite()).getHeight() - depth;
      if (visibleRows <= 0) {
        draws.remove(index);
      } else {
        draws.set(index, new Draw(draw.sprite(), draw.x(), draw.y() + depth, visibleRows));
      }
    }
  }

  /**
   * How many points a tree or rock with this counter has sunk.
   */
  private static int getSunkDepth(int counter) {
    return 2 * Math.abs(counter > Byte.MAX_VALUE ? counter - 256 : counter);
  }
}
