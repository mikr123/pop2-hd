package pop2.logic;

import pop2.logic.EffectDetail.Bolt;
import pop2.logic.EffectDetail.Cloud;
import pop2.logic.EffectDetail.Drift;
import pop2.logic.EffectDetail.Storm;
import pop2.logic.EffectDetail.Wind;

/**
 * The effects of the air: storm cloud and lightning (commands 28, 30, 32), whirlwind (22), storm (64) and wind (76).
 * Starts them and advances them in every tick.
 */
final class WeatherEffects {

  private final EffectContext context;
  private final GameState gameState;
  private final ProcessTables processTables;
  private final WalkerTables walkerTables;
  private final ObjectTable objects;
  private final Mortality mortality;
  private final SettlementActions settlements;
  private final FireEffects fire;
  private final WaterEffects water;

  /**
   * The register state scenario commands leave for the whirlwind (see Game.scenarioTick).
   */
  private int scenarioRegister;

  WeatherEffects(EffectContext context, FireEffects fire, WaterEffects water) {
    this.context = context;
    gameState = context.getGameState();
    processTables = context.getProcessTables();
    walkerTables = context.getWalkerTables();
    objects = context.getObjects();
    mortality = context.getMortality();
    settlements = context.getSettlements();
    this.fire = fire;
    this.water = water;
  }

  /**
   * Scenario commands hand their y in the upper half of a register to the whirlwind (Game.scenarioTick).
   */
  void setScenarioRegister(int value) {
    scenarioRegister = value;
  }

  /**
   * Command 28: place the deity's storm cloud, or move it if it exists. Free.
   */
  boolean castCloud(int owner, int x, int y) {
    final Player player = gameState.getPlayer(owner);
    final Effect cloud = findCloud(owner);
    if (cloud != null) {
      final int oldCell = cloud.getCellY() * 64 + cloud.getCellX();
      final int newCell = y * 64 + x;
      context.moveToCell(cloud, oldCell, newCell);
      cloud.setCellX(x);
      cloud.setFineX(Position.CELL_MIDDLE);
      cloud.setCellY(y);
      cloud.setFineY(Position.CELL_MIDDLE);
      if (newCell != oldCell) {
        context.link(cloud, newCell);
        context.cellAt(newCell).addFootprint();
      }
      return true;
    }
    final int slot = context.findFreeSlot();
    if (slot < 0) {
      return false;
    }
    final Effect effect = context.getEffectInSlot(slot);
    player.setStormCloud(effect);
    effect.setOwner(owner);
    effect.setCellX(x);
    effect.setFineX(Position.CELL_MIDDLE);
    effect.setCellY(y);
    effect.setFineY(Position.CELL_MIDDLE);
    effect.setKind(ObjectKind.THUNDER_CLOUD);
    effect.start(ProcessType.CLOUD, new Cloud(null));
    effect.setStrength(processTables.getCloudLife());
    effect.setAnimation(Sequence.CLOUD);
    context.link(effect, y * 64 + x);
    player.setEffectsCast(player.getEffectsCast() + 1);
    return true;
  }

  /**
   * Command 30: lightning from the storm cloud (needs a cloud without active bolts).
   */
  boolean castLightning(int owner, int x, int y) {
    final Player player = gameState.getPlayer(owner);
    final Effect cloud = findCloud(owner);
    if (cloud == null) {
      return false;
    }
    if (isFlashing(cloud)) {
      return false;
    }
    final Cloud cloudDetail = cloud.getDetail(Cloud.class);
    cloudDetail.setNewestBolt(null);
    final int count = player.getExperience(Element.AIR) / 32 + 1; // air experience
    for (int index = 0; index < count + 1; index++) { // (the loop runs once more than n)
      final int slot = context.findFreeSlot();
      if (slot < 0) {
        return false;
      }
      final Effect effect = context.getEffectInSlot(slot);
      final int[] spot = processTables.getBoltSpots()[context.nextRandom("A332") % processTables.getBoltSpotCount()];
      final int boltX = Bits.unsignedByte(cloud.getCellX() + spot[0]);
      final int boltY = Bits.unsignedByte(cloud.getCellY() + spot[1]);
      effect.setCellX(boltX < Position.MAP_CELLS ? boltX : cloud.getCellX());
      effect.setCellY(boltY < Position.MAP_CELLS ? boltY : cloud.getCellY());
      effect.setFineX(Position.CELL_MIDDLE);
      effect.setFineY(Position.CELL_MIDDLE);
      effect.setOwner(cloud.getOwner());
      effect.start(ProcessType.BOLT, new Bolt(cloud, cloudDetail.getNewestBolt(), 0));
      cloudDetail.setNewestBolt(effect);
      effect.setKind(ObjectKind.LIGHTNING);
      effect.setAnimation(0);
      context.link(effect, effect.getCellY() * 64 + effect.getCellX());
    }
    return true;
  }

  void moveCloud(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    if (effect.decrementStrength() <= 0) {
      endCloud(effect);
      return;
    }
    int nextStep = effect.getAnimation() + 4;
    if (context.getSequenceWord(nextStep) < 0) {
      nextStep = Sequence.CLOUD_LOOP;
    }
    effect.setAnimation(nextStep);
  }

  /**
   * Command 32: the deity's storm cloud fades at once (free).
   */
  boolean stopCloud(int owner, int x, int y) {
    final Effect cloud = findCloud(owner);
    if (cloud != null) {
      endCloud(cloud);
    }
    return true;
  }

  /**
   * The cloud fades; all its bolts disappear at once.
   */
  private void endCloud(Effect cloud) {
    gameState.getPlayer(cloud.getOwner()).setStormCloud(null);
    cloud.setType(ProcessType.CLOUD_FADE);
    cloud.setAnimation(Sequence.CLOUD_FADE);
    Effect bolt = cloud.getDetail(Cloud.class).getNewestBolt();
    while (bolt != null && isBoltOf(bolt, cloud)) { // (behind one that was blown away: see flickerBolt)
      endBolt(bolt);
      bolt = bolt.getDetail(Bolt.class).getPreviousBolt();
    }
  }

  /**
   * The storm cloud of a deity, or null. When the wind has blown the cloud off the map, its place is free or belongs to
   * another effect; then the deity forgets it. The original does not check that (bug list point 75): no new cloud
   * appears, the bolts of the lost one go on, and other effects are moved or ended instead. This fault is always
   * corrected, also without any of the corrections in Fixes.
   */
  private Effect findCloud(int owner) {
    final Player player = gameState.getPlayer(owner);
    final Effect cloud = player.getStormCloud();
    if (cloud != null && !isCloudOf(cloud, owner)) {
      player.setStormCloud(null);
      return null;
    }
    return cloud;
  }

  private static boolean isCloudOf(Effect effect, int owner) {
    return effect.getOwner() == owner
        && effect.isKind(ObjectKind.THUNDER_CLOUD)
        && effect.getType() == ProcessType.CLOUD;
  }

  private static boolean isBoltOf(Effect effect, Effect cloud) {
    return effect.getOwner() != 0
        && effect.getType() == ProcessType.BOLT
        && effect.getDetail(Bolt.class).getCloud() == cloud;
  }

  private boolean isFlashing(Effect cloud) {
    for (final Effect effect : gameState.getEffects()) {
      if (isBoltOf(effect, cloud)) {
        return true;
      }
    }
    return false;
  }

  private void endBolt(Effect bolt) {
    bolt.setOwner(0);
    objects.unlink(bolt);
  }

  private void strikeFigure(Figure figure, Effect bolt) {
    final ObjectState state = figure.getState();
    if (figure.isKind(ObjectKind.WALKER)) {
      if (state != ObjectState.AT_MAGNET && state != ObjectState.STRUCK) {
        if (figure.isFlag(ObjectFlag.HERO)) {
          // a hero: own animation by type; 0 (the air hero) = not hurt
          final int sequence =
              processTables.getEntryAtOffset(CodeTable.HERO_STRUCK_SEQUENCE, figure.getHeroType().getCode());
          if (sequence != 0) {
            figure.setAnimation(sequence);
            figure.setState(ObjectState.STRUCK);
          }
        } else {
          figure.setAnimation(Sequence.STRUCK_PERSON);
          figure.setState(ObjectState.STRUCK);
        }
      }
      figure.setEffect(bolt);
    } else if (figure.isKind(ObjectKind.SETTLEMENT)) {
      if (state != ObjectState.RUIN && state != ObjectState.STRUCK_SETTLEMENT) {
        figure.setState(ObjectState.STRUCK_SETTLEMENT);
        figure.setAnimation(Sequence.STRUCK_SETTLEMENT);
      }
      figure.setEffect(bolt);
    }
  }

  /**
   * A bolt flickers on its cell every tick: people are struck, houses catch it, the ground burns.
   */
  void flickerBolt(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    final Bolt bolt = effect.getDetail(Bolt.class);
    if (!isCloudOf(bolt.getCloud(), effect.getOwner())) {
      endBolt(effect); // (its cloud was blown away)
      return;
    }
    final int random = context.nextRandom("9368");
    bolt.setShape(random);
    effect.setFineX(random);
    effect.setFineY(random / 4);
    final int cell = effect.getCellY() * 64 + effect.getCellX();
    GameObject other = objects.getFirstInCell(cell);
    for (int visited = 0; other.isExisting() && visited < 400; visited++) {
      final ObjectKind kind = other.getKind();
      if (kind == ObjectKind.WALL_PIECE) {
        return; // (no scorching either)
      }
      if (other instanceof Figure figure) {
        strikeFigure(figure, effect);
      }
      other = other.getNextInCell();
    }
    fire.scorchCell(cell);
  }

  /**
   * Command 22.
   */
  boolean castWhirlwind(int owner, int x, int y) {
    final int slot = context.findFreeSlot();
    if (slot < 0) {
      return false;
    }
    final Effect effect = context.getEffectInSlot(slot);
    effect.setOwner(owner);
    effect.setCellX(x);
    effect.setFineX(Position.CELL_MIDDLE);
    effect.setCellY(y);
    effect.setFineY(Position.CELL_MIDDLE);
    effect.setTimer(1);
    effect.setKind(ObjectKind.WHIRLWIND);
    effect.setAnimation(Sequence.WHIRLWIND);
    effect.start(ProcessType.WHIRLWIND_RISE, new Drift(processTables.getWhirlwindSpeed()));
    // air experience; for a neutral creature (owner 3) the register still
    // holds the owner number, which is added instead (bug list point 37);
    // scenario commands leave the target's y in the upper half (scenarioRegister)
    effect.setStrength(
        processTables.getWhirlwindBase()
            + (owner <= 2 ? context.getExperience(owner, Element.AIR) : 256 * scenarioRegister + owner));
    context.link(effect, y * 64 + x);
    return true;
  }

  void riseWhirlwind(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    if (walkerTables.stepAnimation(effect, false)) {
      return;
    }
    effect.setAnimation(Sequence.WHIRLWIND);
    effect.setType(ProcessType.WHIRLWIND_MOVE);
    moveWhirlwind(slot);
  }

  /**
   * Wander uphill-ish like the fire column, try whirlpools on water, pick up people and houses.
   */
  void moveWhirlwind(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    if (effect.decrementStrength() <= 0) {
      effect.setType(ProcessType.WHIRLWIND_END);
      effect.setAnimation(Sequence.WHIRLWIND_END);
      endWhirlwind(slot);
      return;
    }
    walkerTables.stepAnimation(effect, true);
    if (effect.decrementTimer() <= 0) {
      final int x = effect.getCellX();
      final int y = effect.getCellY();
      int level = context.cellAt((y * 64 + x)).getLevel(); // (own cell: without the tile bonus)
      final int random = context.nextRandom("8D4C");
      final int firstChoice = Position.chooseNeighbour(random);
      int randomBits = random;
      int choice = 0;
      int choiceIndex = 4 * firstChoice;
      for (int index = 0; index < 8; index++) {
        final int packedPosition = Position.addOffset(x, y, processTables.getFireNear()[firstChoice + index]);
        if (!Position.isOffMap(packedPosition)) {
          final int cell = Position.getCell(packedPosition);
          final int otherLevel =
              context.cellAt(cell).getLevel()
                  + TileShape.getOwnCornerRaise(processTables.getTileFlags()[context.getTileAt(cell)]);
          boolean take = otherLevel > level;
          if (otherLevel == level) {
            take = Bits.isNegativeWord(randomBits); // ties: next bit from the top
            randomBits = Bits.unsignedWord(2 * randomBits);
          }
          if (take) {
            level = otherLevel;
            choice = choiceIndex;
          }
        }
        choiceIndex += 4;
      }
      if (choice == 0) {
        choice = EffectContext.chooseFireDirection(randomBits);
      }
      final int speed = effect.getDetail(Drift.class).speed();
      effect.setVelocityX(processTables.getFireVelocity()[choice / 2] * speed);
      effect.setVelocityY(processTables.getFireVelocity()[choice / 2 + 1] * speed);
      effect.setTimer(8 * (context.nextRandom("8DED") / 8 % 16));
    }
    final int nextX = Bits.unsignedWord(effect.getExactX() + effect.getVelocityX());
    final int nextY = Bits.unsignedWord(effect.getExactY() + effect.getVelocityY());
    if (Position.isFineWordOffMap(nextX) || Position.isFineWordOffMap(nextY)) {
      dropWhirlwindLoad(effect);
      return;
    }
    context.moveRecord(effect, nextX, nextY);
    if (context.nextRandom("8E38") % processTables.getWhirlwindPoolChance() == 0) {
      water.castWhirlpool(effect.getOwner(), effect.getCellX(), effect.getCellY());
    }
    GameObject other = objects.getFirstInCell(effect.getCellY() * 64 + effect.getCellX());
    for (int visited = 0; other.isExisting() && visited < 400; visited++) {
      if (other instanceof Figure figure) {
        if (figure.isKind(ObjectKind.WALKER) || figure.isKind(ObjectKind.DROWNING_PERSON)) {
          pickUp(effect, figure);
        }
        if (figure.isKind(ObjectKind.SETTLEMENT) && !figure.isState(ObjectState.RUIN)) {
          if (mortality != null) {
            settlements.releaseLand(figure, Tile.GRASS);
          }
          pickUp(effect, figure);
        }
      }
      other = other.getNextInCell();
    }
  }

  private void pickUp(Effect whirlwind, Figure figure) {
    if (figure.isState(ObjectState.AT_MAGNET)) {
      return;
    }
    if (figure.isFlag(ObjectFlag.HERO)) { // hero: own animation or immune
      final int sequence =
          processTables.getEntryAtOffset(CodeTable.HERO_WHIRLWIND_SEQUENCE, figure.getHeroType().getCode());
      if (sequence == 0) {
        return;
      }
      figure.setAnimation(sequence);
    } else {
      figure.setAnimation(Sequence.WHIRLED);
    }
    figure.setKind(ObjectKind.WHIRLED_PERSON);
    figure.setState(ObjectState.WHIRLED);
    figure.setStrength(1);
    figure.setEffect(whirlwind);
  }

  void endWhirlwind(int slot) {
    final GameObject whirlwind = context.getEffectInSlot(slot);
    if (walkerTables.stepAnimation(whirlwind, false)) {
      return;
    }
    dropWhirlwindLoad(whirlwind);
  }

  /**
   * The whirlwind ends (or left the map): what it carries is dropped on a random neighbor cell.
   */
  private void dropWhirlwindLoad(GameObject object) {
    object.setOwner(0);
    objects.unlink(object);
    final int x = object.getCellX();
    final int y = object.getCellY();
    GameObject other = objects.getFirstInCell(y * 64 + x);
    for (int visited = 0; other.isExisting() && visited < 400; visited++) {
      final GameObject next = other.getNextInCell();
      if (other instanceof Figure figure && figure.isKind(ObjectKind.WHIRLED_PERSON)) {
        final int packedPosition =
            Position.addOffset(
                x, y, processTables.getWhirlwindDrop()[Position.chooseNeighbour(context.nextRandom("8F0C"))]);
        if (Position.isOffMap(packedPosition)) {
          context.killOrReleaseRecord(other, false);
        } else {
          context.moveRecord(
              other,
              Position.toExact(Position.getColumn(packedPosition), Position.CELL_MIDDLE),
              Position.toExact(Position.getRow(packedPosition), Position.CELL_MIDDLE));
          figure.setState(ObjectState.DROPPED);
          figure.setAnimation(Sequence.DROPPED);
        }
      }
      other = next;
    }
  }

  /**
   * Command 64: a field of storm clouds in an 8 x 8 area. Returns whether the storm came up and is to be paid. In the
   * original it is free when the effect table gets full on the way; always corrected (bug list point 15).
   */
  boolean castStorm(int owner, int x, int y) {
    final int count = context.nextRandom("B048") % processTables.getStormCount() + processTables.getStormCount() / 4;
    boolean ok = false;
    for (int index = 0; index < count + 1; index++) {
      final int slot = context.findFreeSlot();
      if (slot < 0) {
        return ok;
      }
      final Effect effect = context.getEffectInSlot(slot);
      final int random = context.nextRandom("B073");
      final int packedPosition = Position.addOffset(x, y, Position.chooseScatterOffset(random));
      ok = true;
      if (Position.isOffMap(packedPosition)) {
        continue;
      }
      effect.setCellX(Position.getColumn(packedPosition));
      effect.setFineX(Position.CELL_MIDDLE);
      effect.setCellY(Position.getRow(packedPosition));
      effect.setFineY(Position.CELL_MIDDLE);
      effect.setOwner(owner);
      effect.setTimer(0);
      effect.setStrength(processTables.getStormBase() + context.getExperience(owner, Element.AIR));
      effect.setKind(ObjectKind.STORM_CLOUD);
      effect.setAnimation(Sequence.STORM + 4 * (random / 4 % 4));
      effect.start(ProcessType.STORM, new Storm(0));
      context.link(effect, Position.getCell(packedPosition));
    }
    return ok;
  }

  void moveStorm(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    if (effect.decrementStrength() <= 0) {
      effect.setType(ProcessType.STORM_END);
      context.releaseRecord(effect);
      return;
    }
    walkerTables.stepAnimation(effect, true);
    final Storm storm = effect.getDetail(Storm.class);
    if (storm.getImpact() != 0) {
      final int nextStep = storm.getImpact() + 4;
      storm.setImpact(context.getSequenceWord(nextStep) >= 0 ? nextStep : 0);
    }
    final int cell = effect.getCellY() * 64 + effect.getCellX();
    if (effect.decrementTimer() >= 0) {
      fire.burnCell(cell); // still striking
      return;
    }
    effect.setTimer(0);
    if (context.nextRandom("98E8") % processTables.getStormChance() != 0) {
      return;
    }
    effect.setTimer(
        context.nextRandom("98F9") % processTables.getStormDuration() + processTables.getStormDuration() / 2);
    storm.setImpact(0);
    fire.scorchCell(cell);
    if (fire.burnCell(cell) != 0) {
      return;
    }
    storm.setImpact(
        TileFlag.WATER.isIn(processTables.getTileClass()[context.getTileAt(cell)])
            ? Sequence.WATER_SPLASH
            : Sequence.BOMB_IMPACT);
    fire.burnCell(cell);
  }

  /**
   * Command 76.
   */
  boolean castWind(int owner, int commandX, int y) {
    final Direction direction =
        Direction.of(processTables.getWindDirections()[CommandTarget.getDirection(commandX)] / 2);
    final int slot = context.findFreeSlot();
    if (slot < 0) {
      return false;
    }
    final Effect effect = context.getEffectInSlot(slot);
    final int[] keep = processTables.getWindKeep(); // (x and y for every direction)
    effect.setOwner(owner);
    effect.setCellX(keep[2 * direction.getIndex()] != 0 ? CommandTarget.getColumn(commandX) : 0);
    effect.setCellY(keep[2 * direction.getIndex() + 1] != 0 ? y : 0);
    effect.setFineX(0);
    effect.setFineY(0);
    effect.start(ProcessType.WIND, new Wind(direction, processTables.getWindSpeed()));
    effect.setStrength(processTables.getWindLife());
    return true;
  }

  /**
   * Every tick the wind pushes every record on its side of the map. Cells are swept in a fixed order; a record pushed
   * into a cell that is swept later is pushed again; over the edge it is lost and the rest of that cell skipped (bug
   * list points 13, 14).
   */
  void blowWind(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    Sound.request(Sound.WIND);
    if (effect.decrementStrength() <= 0) {
      effect.setOwner(0);
      for (final Figure house : gameState.getFigures()) { // houses back to their cell center
        if (house.getOwner() != 0 && house.isKind(ObjectKind.SETTLEMENT)) {
          house.setFineX(Position.CELL_MIDDLE);
          house.setFineY(Position.CELL_MIDDLE);
        }
      }
      return;
    }
    final Wind wind = effect.getDetail(Wind.class);
    final int dx = wind.direction().getDx() * wind.speed();
    final int dy = wind.direction().getDy() * wind.speed();
    final int windX = effect.getCellX();
    final int windY = effect.getCellY();
    switch (wind.direction()) {
      case UP -> { // (windX + 1, windY) backwards to cell 1
        for (int cell = windY * 64 + windX + 1; cell > 0; cell--) {
          blowCell(cell, dx, dy);
        }
      }
      case RIGHT -> {
        for (int column = windX; column < 64; column++) {
          blowColumn(column, dx, dy);
        }
      }
      case DOWN -> { // (windX, windY) to the end
        for (int cell = windY * 64 + windX; cell < 4096; cell++) {
          blowCell(cell, dx, dy);
        }
      }
      case LEFT -> {
        for (int column = windX; column >= 0; column--) {
          blowColumn(column, dx, dy);
        }
      }
    }
  }

  private void blowColumn(int column, int dx, int dy) {
    for (int row = 0; row < 64; row++) {
      blowCell(row * 64 + column, dx, dy);
    }
  }

  private void blowCell(int cell, int dx, int dy) {
    context.cellAt(cell).removeSettlementPart();
    GameObject other = objects.getFirstInCell(cell);
    for (int visited = 0; other.isExisting() && visited < 600; visited++) {
      final int nextX = other.getExactX() + dx;
      final int nextY = other.getExactY() + dy;
      if (Position.isFineOffMap(nextX) || Position.isFineOffMap(nextY)) {
        if (!gameState.getMagnets().isCovering(other.getAddress())) {
          context.killOrReleaseRecord(other, false);
        }
        break;
      }
      context.moveRecord(other, nextX, nextY);
      other = other.getNextInCell();
    }
  }
}
