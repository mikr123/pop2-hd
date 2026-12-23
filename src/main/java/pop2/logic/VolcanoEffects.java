package pop2.logic;

import pop2.logic.EffectDetail.Stream;
import pop2.logic.EffectDetail.Volcano;

/**
 * The effects that throw up earth and lava: volcano (command 62) with its lava and bombs, basalt (74) and fire rain
 * (38). Starts them and advances them in every tick.
 */
final class VolcanoEffects {

  /**
   * CodeTable.LAVA_STARTS: 8 records of 4 bytes (a packed offset and a word).
   */
  private static final int LAVA_START_SIZE = 4;

  private static final int LAVA_START_BYTES = 8 * LAVA_START_SIZE;

  /**
   * The flight of a volcano bomb in ticks.
   */
  private static final int BOMB_FLIGHT = 24;

  private final EffectContext context;
  private final GameState gameState;
  private final World world;
  private final ProcessTables processTables;
  private final WalkerTables walkerTables;
  private final ObjectTable objects;
  private final Mortality mortality;
  private final SettlementActions settlements;
  private final DisasterActions disasters;
  private final FireEffects fire;

  /**
   * Owner of the last bombs of a deity (stands for what lies on the stack, bug list point 39).
   */
  private int stackOwner = 1;

  VolcanoEffects(EffectContext context, FireEffects fire) {
    this.context = context;
    gameState = context.getGameState();
    world = context.getWorld();
    processTables = context.getProcessTables();
    walkerTables = context.getWalkerTables();
    objects = context.getObjects();
    mortality = context.getMortality();
    settlements = context.getSettlements();
    disasters = context.getDisasters();
    this.fire = fire;
  }

  boolean castVolcano(int owner, int x, int y) {
    final int slot = context.findFreeSlot();
    if (slot < 0) {
      return false;
    }
    final Effect effect = context.getEffectInSlot(slot);
    effect.setOwner(owner);
    effect.setCellX(x);
    effect.setCellY(y);
    final int fireExperience = owner < 2 ? gameState.getPlayer(owner).getExperience(Element.FIRE) : 0;
    effect.start(ProcessType.VOLCANO_GROW, new Volcano(3 - fireExperience / 64));
    return true;
  }

  /**
   * One growth stage: flatten a square around the center to sea level, raise (or lower) the center once for every stage
   * so far, turn the slopes into volcanic slopes. Both quirks of the original (bug list points 10, 11).
   */
  private int growVolcanoStage(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    final int stage = effect.getDetail(Volcano.class).stage();
    final int radius = processTables.getVolcanoStages()[stage][0];
    final int x = effect.getCellX();
    final int y = effect.getCellY();
    final int left = Math.max(x - radius / 2 - 1, 0);
    final int top = Math.max(y - radius / 2 - 1, 0);
    final int[] cells = new int[(radius + 2) * (radius + 2) * 2];
    int cellCount = 0;
    for (int rowStep = radius + 1; rowStep > 0; rowStep--) {
      for (int columnStep = radius + 1; columnStep > 0; columnStep--) {
        final int cellX = left + columnStep - 1;
        final int cellY = top + rowStep - 1;
        if (cellX >= 64 || cellY >= 64) {
          continue;
        }
        cells[cellCount++] = cellX;
        cells[cellCount++] = cellY;
        final int cell = cellY * 64 + cellX;
        final int level = context.cellAt(cell).getLevel();
        if (level == 0 && context.getTileAt(cell) == Tile.WATER) {
          continue;
        }
        // quirk: the x passed to "lower point" is the low byte of the cell
        // index (x + 64 * (y mod 4)); only rows with y mod 4 == 0 are hit
        final int pointX = Bits.unsignedByte(cellY * 64 + cellX);
        if (pointX > 64) {
          continue;
        }
        for (int step = 0; step < level + 1; step++) {
          world.lowerPoint(pointX, cellY);
        }
      }
    }
    for (int step = 0; step <= stage; step++) {
      final int centreChange = processTables.getVolcanoStages()[step][1];
      final int secondChange = processTables.getVolcanoStages()[step][2];
      if (centreChange > 0) {
        world.raisePoint(x, y);
      } else if (centreChange < 0) {
        world.lowerPoint(x, y);
      }
      if (secondChange > 0) {
        world.raisePoint(x, y);
      } else if (secondChange < 0) {
        // Yes, intentionally (bug list point 11, 01BA:B528-B544): the original calls "lower point" here with
        // registers left over from before -- x = the centre's y, y = 0 -- so it lowers the point (y, 0) on the
        // top edge of the map instead of the centre.
        world.lowerPoint(y, 0);
      }
    }
    for (int cellIndex = 0; cellIndex < cellCount; cellIndex += 2) {
      final int cell = cells[cellIndex + 1] * 64 + cells[cellIndex];
      final int flags = TileShape.getCorners(processTables.getTileFlags()[context.getTileAt(cell)]);
      if (flags != 0 && flags != TileShape.ALL_CORNERS) {
        context.setTile(cell, Tile.LAVA_ROCK + flags);
      }
    }
    return stage;
  }

  void growVolcano(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    final int stage = growVolcanoStage(slot);
    if (stage < processTables.getLastVolcanoStage()) {
      effect.start(ProcessType.VOLCANO_GROW, new Volcano(stage + 1));
      Sound.request(Sound.VOLCANO);
      return;
    }
    effect.start(ProcessType.VOLCANO_ERUPT);
    effect.setTimer(0);
    erupt(slot);
    Sound.request(Sound.ERUPTION);
    Sound.request(Sound.VOLCANO);
  }

  /**
   * The moment the mountain is complete: fire columns, crater, lava.
   */
  private void erupt(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    final int x = effect.getCellX();
    final int y = effect.getCellY();
    final int owner = effect.getOwner();
    for (int index = 0; index < processTables.getEruptColumns(); index++) {
      fire.castFireColumn(owner, x, y);
    }
    for (final int[] craterCell : processTables.getCraterCracks()) {
      final int cell = Position.cellAtOffset(x, y, craterCell[0]);
      if (cell >= 0 && TileShape.getCorners(processTables.getTileFlags()[context.getTileAt(cell)]) == craterCell[1]) {
        context.setTile(cell, craterCell[2]);
      }
    }
    final int count = context.nextRandom("B65E") % processTables.getLavaCount() + 1;
    for (int index = 0; index < count; index++) {
      // (the original draws a byte offset 0..31 into the 8 records of 4 bytes)
      final int[] lavaStart =
          processTables.getLavaStarts()[(context.nextRandom("B66D") % LAVA_START_BYTES) / LAVA_START_SIZE];
      placeLava(Position.addOffset(x, y, lavaStart[0]), owner, Direction.of(lavaStart[1] / 2));
    }
  }

  /**
   * After the eruption: every vent that still holds lava throws out volcanic bombs, until none does. The original loses
   * count after the first throw, skips vents or takes program code for further ones; always corrected (bug list point
   * 40).
   */
  void spitVolcanicBombs(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    if (effect.decrementTimer() >= 0) {
      return;
    }
    final int x = effect.getCellX();
    final int y = effect.getCellY();
    boolean active = false;
    for (final VolcanoVent vent : processTables.getVolcanoVents()) {
      if (isLavaCrater(x + vent.cellDx(), y + vent.cellDy())) {
        active = true;
        dropBombs(effect.getOwner(), Math.max(0, x + vent.bombDx()), Math.max(0, y + vent.bombDy()));
      }
    }
    if (active) {
      effect.setTimer(Bits.unsignedByte(context.nextRandom("9AAC")));
    } else {
      effect.setOwner(0);
    }
  }

  private boolean isLavaCrater(int x, int y) {
    return 0 <= x
        && x < Position.MAP_CELLS
        && 0 <= y
        && y < Position.MAP_CELLS
        && context.getTileAt(y * Position.MAP_CELLS + x) == Tile.LAVA_CRATER;
  }

  /**
   * Lava (or basalt over water) on the packed position, unless it is off the map, lava is already there, the land has
   * no slope or the effect table is full. (The original returns 1 / -1 / 0 for that; no caller tests it.)
   */
  private void placeLava(int packedPosition, int owner, Direction direction) {
    if (Position.isOffMap(packedPosition)) {
      return;
    }
    final int cell = Position.getCell(packedPosition);
    if (objects.isKindOnCell(cell, ObjectKind.LAVA)) {
      return;
    }
    final int flags = TileShape.getCorners(processTables.getTileFlags()[context.getTileAt(cell)]);
    if (flags == 0) {
      createBasalt(packedPosition, owner, processTables.getBasaltBase(), direction);
      return;
    }
    final int slot = context.findFreeSlot();
    if (slot < 0) {
      return;
    }
    final Effect effect = context.getEffectInSlot(slot);
    effect.setCellX(Position.getColumn(packedPosition));
    effect.setCellY(Position.getRow(packedPosition));
    int animation = processTables.getLavaAnimation()[flags];
    if (animation == 0) {
      effect.setCellX(0); // (the original leaves this behind)
      return;
    }
    if (animation < 0) {
      animation = processTables.getLavaFlat()[direction.getIndex()];
    }
    animation = Bits.unsignedWord(animation);
    effect.setAnimation(
        256 * Bits.unsignedByte(animation) + animation / 256); // stored byte-swapped, as the original does
    effect.setOwner(owner);
    effect.setFineX(0);
    effect.setFineY(0);
    effect.setKind(ObjectKind.LAVA);
    final int delay = context.nextRandom("B766") % processTables.getLavaDelay() + 1;
    effect.setTimer(delay);
    effect.setStrength(delay);
    effect.start(ProcessType.LAVA, new Stream(direction));
    context.link(effect, cell);
  }

  void flowLava(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    final int x = effect.getCellX();
    final int y = effect.getCellY();
    final Direction direction = effect.getDetail(Stream.class).direction();
    final int cell = y * 64 + x;
    if (effect.decrementTimer() == 0) { // the stream moves on
      placeLava(
          Position.addOffset(x, y, processTables.getLavaAhead()[direction.getIndex()]), effect.getOwner(), direction);
      // (the result is tested on the flags of the stack correction, so the
      // wait is always reloaded -- bug list point 33)
      effect.setTimer(processTables.getLavaDelay() * 2);
    }
    int animation =
        processTables.getLavaAnimation()[TileShape.getCorners(processTables.getTileFlags()[context.getTileAt(cell)])];
    if (animation == 0) {
      context.releaseRecord(effect); // lava cannot lie here
      return;
    }
    if (animation < 0) {
      animation = processTables.getLavaFlat()[direction.getIndex()];
    }
    effect.setAnimation(animation + 4 * ((context.getGameState().getProgress().getShortTick() + cell) % 2));
    if (effect.decrementStrength() <= 0) {
      fire.scorchCell(cell);
      effect.setStrength(3);
      final int behind = Position.cellAtOffset(x, y, processTables.getLavaBehind()[direction.getIndex()]);
      if (behind < 0) {
        context.releaseRecord(effect);
        return;
      }
      if (context.getTileAt(behind) != Tile.LAVA_CRATER && !objects.isKindOnCell(behind, ObjectKind.LAVA)) {
        context.releaseRecord(effect); // nothing flows in from behind
        return;
      }
    }
    GameObject other = objects.getFirstInCell(cell);
    if (!other.isExisting()) {
      fire.scorchCell(cell);
      return;
    }
    for (int visited = 0; other.isExisting() && visited < 400; visited++) {
      touchByLava(other, processTables.getLavaPush()[direction.getIndex()]);
      other = other.getNextInCell();
    }
  }

  private static boolean isBurnedByLava(ObjectKind kind) {
    return kind == ObjectKind.SETTLEMENT
        || kind == ObjectKind.WALKER
        || kind == ObjectKind.BURNING_PERSON
        || kind == ObjectKind.WHIRLED_PERSON
        || kind == ObjectKind.DROWNING_PERSON
        || kind == ObjectKind.CRACK_VICTIM
        || kind == ObjectKind.CONVERTED
        || kind == ObjectKind.SWAMP_VICTIM
        || kind == ObjectKind.CORPSE;
  }

  /**
   * A house or a person in the lava catches fire; false: the lava does nothing to it.
   */
  private boolean burnByLava(Figure figure) {
    if (figure.isKind(ObjectKind.SETTLEMENT)) {
      if (!figure.isState(ObjectState.LAVA)) {
        disasters.burnHouse(figure);
        figure.setState(ObjectState.LAVA);
      }
      return true;
    }
    if (figure.isState(ObjectState.AT_MAGNET)) {
      return false;
    }
    if (!figure.isState(ObjectState.LAVA)) {
      if (figure.isFlag(ObjectFlag.HERO)) {
        // a hero gets his own burning animation by type; 0 there (the fire hero) means the lava does nothing to him
        final int animation =
            processTables.getEntryAtOffset(CodeTable.HERO_LAVA_SEQUENCE, figure.getHeroType().getCode());
        if (animation == 0) {
          return false;
        }
        figure.setAnimation(animation);
      } else {
        figure.setAnimation(Sequence.LAVA_DEATH);
      }
      figure.setState(ObjectState.LAVA);
    }
    return true;
  }

  /**
   * What lava does to an object on its cell (burn, then push along).
   */
  private void touchByLava(GameObject other, int[] push) {
    final ObjectKind kind = other.getKind();
    if (other instanceof Figure figure && isBurnedByLava(kind)) {
      if (!burnByLava(figure)) {
        return;
      }
    } else if (kind == ObjectKind.TREE) {
      other.setKind(ObjectKind.BURNING_TREE);
      other.setAnimation(Sequence.BURNING_TREE);
    } else if (kind != ObjectKind.PAPAL_MAGNET
        && kind != ObjectKind.ROCK
        && kind != ObjectKind.WALL_PIECE
        && kind != ObjectKind.WALL_RUBBLE
        && kind != ObjectKind.BURNING_TREE) {
      return;
    }
    final int pushSpeed = processTables.getLavaPushSpeed();
    final int nextX = Bits.unsignedWord(other.getExactX() + push[0] * pushSpeed);
    final int nextY = Bits.unsignedWord(other.getExactY() + push[1] * pushSpeed);
    if (Position.isFineWordOffMap(nextX) || Position.isFineWordOffMap(nextY)) {
      if (!other.isKind(ObjectKind.PAPAL_MAGNET)) {
        other.setOwner(0);
        objects.unlink(other);
      }
      return;
    }
    if (other instanceof Figure figure && figure.isKind(ObjectKind.SETTLEMENT) && mortality != null) {
      settlements.releaseLand(figure, Tile.GRASS);
    }
    final int oldCell = other.getCellY() * 64 + other.getCellX();
    final int newCell = (nextY / Position.FINE_PER_CELL) * 64 + nextX / Position.FINE_PER_CELL;
    context.moveToCell(other, oldCell, newCell);
    other.setCellX(nextX / Position.FINE_PER_CELL);
    other.setFineX(nextX);
    other.setCellY(nextY / Position.FINE_PER_CELL);
    other.setFineY(nextY);
    if (newCell != oldCell) {
      context.link(other, newCell);
      context.cellAt(newCell).addFootprint();
    }
  }

  boolean castBasalt(int owner, int commandX, int y) {
    final int strength =
        processTables.getBasaltBase() + (owner <= 2 ? gameState.getPlayer(owner).getExperience(Element.WATER) : 0);
    return createBasalt(
            Position.pack(CommandTarget.getColumn(commandX), y),
            owner,
            strength,
            Direction.of(CommandTarget.getDirection(commandX)))
        != 0;
  }

  private int createBasalt(int packedPosition, int owner, int strength, Direction direction) {
    if (Position.isOffMap(packedPosition)) {
      return 0;
    }
    final int cell = Position.getCell(packedPosition);
    if (processTables.getTileFlags()[context.getTileAt(cell)] != 0) {
      return 0;
    }
    final int slot = context.findFreeSlot();
    if (slot < 0) {
      return 0;
    }
    final Effect effect = context.getEffectInSlot(slot);
    context.setTile(cell, Tile.LAVA_ROCK);
    effect.setOwner(owner);
    effect.setStrength(strength);
    effect.setCellX(Position.getColumn(packedPosition));
    effect.setFineX(Position.CELL_MIDDLE);
    effect.setCellY(Position.getRow(packedPosition));
    effect.setFineY(Position.CELL_MIDDLE);
    effect.setKind(ObjectKind.BASALT);
    effect.setAnimation(Sequence.WATER_SPLASH);
    effect.start(ProcessType.BASALT, new Stream(direction));
    effect.setTimer(context.nextRandom("B29E") % processTables.getBasaltDelay() + 4);
    context.link(effect, cell);
    return 1;
  }

  void solidifyBasalt(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    if (effect.decrementStrength() <= 0) {
      context.releaseRecord(effect);
      return;
    }
    walkerTables.stepAnimation(effect, true);
    if (effect.decrementTimer() > 0) {
      return;
    }
    final int x = effect.getCellX();
    final int y = effect.getCellY();
    final Direction direction = effect.getDetail(Stream.class).direction();
    createBasalt(
        Position.addOffset(x, y, processTables.getBasaltStep()[direction.getIndex()]),
        effect.getOwner(),
        effect.getStrength(),
        direction);
    context.releaseRecord(effect);
  }

  /**
   * Command 38: a rain of volcanic bombs around (x, y). Returns whether bombs fall and are to be paid. In the original
   * the rain is free when the effect table gets full on the way; always corrected (bug list point 77).
   */
  boolean castFireRain(int owner, int x, int y) {
    return dropBombs(owner, x, y);
  }

  /**
   * A volley of volcanic bombs around (x, y); false when there was no place for any.
   */
  private boolean dropBombs(int owner, int x, int y) {
    final int strength =
        processTables.getBombBase() + (owner <= 2 ? gameState.getPlayer(owner).getExperience(Element.FIRE) / 32 : 0);
    final int count = strength / 4 + context.nextRandom("A7E9") % strength;
    final boolean lavaRain =
        context.getGameState().getSpecialCodes().isOn(SpecialCode.FRENZY); // the rain lays lava instead
    Effect effect = null;
    for (int index = 0; index < count + 1; index++) {
      if (!lavaRain) {
        final int slot = context.findFreeSlot();
        if (slot < 0) {
          return index > 0;
        }
        effect = context.getEffectInSlot(slot);
      }
      final int packedPosition = Position.addOffset(x, y, Position.chooseScatterOffset(context.nextRandom("A815")));
      if (Position.isOffMap(packedPosition)) {
        continue;
      }
      if (lavaRain) {
        final int cell = Position.getCell(packedPosition);
        if (TileShape.isRaisedFlat(processTables.getTileFlags()[context.getTileAt(cell)])) {
          context.setTile(cell, Tile.LAVA_CRATER);
        }
        continue;
      }
      effect.setCellX(Position.getColumn(packedPosition));
      effect.setCellY(Position.getRow(packedPosition));
      effect.setFineX(Position.CELL_MIDDLE);
      effect.setFineY(Position.CELL_MIDDLE);
      if (owner <= 2) {
        stackOwner = owner;
      }
      // owner > 2 (neutral volcano, scenario fire rain): the bomb gets what
      // lies on the stack (bug list point 39); fix 39: the neutral side 3
      effect.setOwner(owner <= 2 ? owner : Fixes.isActive(39) ? 3 : stackOwner);
      effect.setTimer(context.nextRandom("A845") % 9);
      effect.setStrength(BOMB_FLIGHT);
      effect.setKind(ObjectKind.VOLCANO_BOMB);
      effect.setAnimation(Sequence.VOLCANO_BOMB);
      effect.start(ProcessType.BOMB_WAIT);
    }
    return true;
  }

  void waitBomb(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    if (effect.decrementTimer() > 0) {
      return;
    }
    effect.setType(ProcessType.BOMB_FLY);
    context.link(effect, effect.getCellY() * 64 + effect.getCellX());
    flyBomb(slot);
  }

  void flyBomb(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    final int nextStep = effect.getAnimation() + 4;
    final int cell = effect.getCellY() * 64 + effect.getCellX();
    if (context.getSequenceWord(nextStep) >= 0) {
      effect.setAnimation(nextStep);
      effect.decrementStrength();
      final int tile = context.getTileAt(cell);
      final int height =
          context.cellAt(cell).getLevel() + TileShape.getOwnCornerRaise(processTables.getTileFlags()[tile]);
      if (3 * height < effect.getSignedStrength()) {
        return;
      }
    }
    fire.scorchCell(cell);
    if (fire.burnCell(cell) != 0) {
      context.releaseRecord(effect);
      return;
    }
    effect.setType(ProcessType.BOMB_LAND);
    effect.setAnimation(
        TileFlag.WATER.isIn(processTables.getTileClass()[context.getTileAt(cell)])
            ? Sequence.WATER_SPLASH
            : Sequence.BOMB_IMPACT);
    fire.endFireColumn(slot);
  }
}
