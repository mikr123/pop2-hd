package pop2.logic;

import pop2.logic.EffectDetail.Drift;

/**
 * The effects with fire: fire column (command 6) and fire burst (126). Also the burning and scorching itself, which the
 * volcano, the storm and burning scenery use as well.
 */
final class FireEffects {

  private final EffectContext context;
  private final GameState gameState;
  private final ProcessTables processTables;
  private final WalkerTables walkerTables;
  private final ObjectTable objects;
  private final DisasterActions disasters;

  FireEffects(EffectContext context) {
    this.context = context;
    gameState = context.getGameState();
    processTables = context.getProcessTables();
    walkerTables = context.getWalkerTables();
    objects = context.getObjects();
    disasters = context.getDisasters();
  }

  /**
   * Command 126: 8 rays of fire run outward from the deity's leader.
   */
  boolean castFireBurst(int owner, int x, int y) {
    final Figure leader = context.getPlayerOf(owner).getLeader();
    if (!leader.isExisting()) {
      return false;
    }
    if (!leader.isState(ObjectState.SETTLEMENT)) {
      leader.setState(ObjectState.WAIT);
      leader.setAnimation(Sequence.WAIT);
      leader.setStepsLeft(processTables.getBurstBase());
    }
    final int leaderX = leader.getCellX();
    final int leaderY = leader.getCellY();
    final long population = leader.getPeople();
    final int strength = (int) (Bits.unsignedWord(processTables.getBurstBase() + population / 64));
    for (final int[] direction : processTables.getBurstDirections()) {
      createRay(leaderX, leaderY, owner, strength, direction[0], direction[1]);
    }
    return true;
  }

  private void createRay(int x, int y, int owner, int strength, int directionX, int directionY) {
    final int slot = context.findFreeSlot();
    if (slot < 0) {
      return;
    }
    final Effect effect = context.getEffectInSlot(slot);
    effect.setVelocityX(directionX);
    effect.setVelocityY(directionY);
    final int nextX = Bits.unsignedByte(directionX + x);
    final int nextY = Bits.unsignedByte(directionY + y);
    effect.setCellX(nextX); // (written even when off the map)
    effect.setCellY(nextY);
    if (Position.isOffMap(Position.pack(nextX, nextY))) {
      return;
    }
    effect.setFineX(Position.CELL_MIDDLE);
    effect.setFineY(Position.CELL_MIDDLE);
    effect.setOwner(owner);
    effect.setStrength(strength);
    effect.setKind(ObjectKind.FIRE_RAY);
    effect.setAnimation(Sequence.FIRE);
    effect.start(ProcessType.RAY);
    context.link(effect, nextY * 64 + nextX);
  }

  private void stopRay(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    effect.setType(ProcessType.RAY_END);
    effect.setAnimation(Sequence.FIRE_END);
    endFireColumn(slot);
  }

  void moveRay(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    if (effect.decrementStrength() < 0) {
      stopRay(slot);
      return;
    }
    if (walkerTables.stepAnimation(effect, false)) {
      return;
    }
    effect.setAnimation(Sequence.FIRE_MOVE);
    effect.setType(ProcessType.RAY_BURN);
    final int state = effect.getStrength();
    effect.setStrength(4);
    createRay(
        effect.getCellX(),
        effect.getCellY(),
        effect.getOwner(),
        state,
        effect.getSignedVelocityX(),
        effect.getSignedVelocityY());
    burnRay(slot);
  }

  void burnRay(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    if (effect.decrementStrength() <= 0) {
      stopRay(slot);
      return;
    }
    walkerTables.stepAnimation(effect, true);
    final int cell = EffectContext.getWrappedCell(effect.getCellX(), effect.getCellY());
    if (TileFlag.WATER.isIn(processTables.getTileClass()[context.getTileAt(cell)])) {
      stopRay(slot);
      return;
    }
    scorchCell(cell);
    burnCell(cell);
  }

  boolean castFireColumn(int owner, int x, int y) {
    if (context.getGameState().getSpecialCodes().isOn(SpecialCode.PLUMPLEYS)) {
      // special code PLUMPLEYS: instead of a fire column the 8
      // rays of the fire burst start at the target
      if (Position.isOffMap(Position.pack(x, y))) {
        return false;
      }
      final int experience = owner <= 2 ? gameState.getPlayer(owner).getExperience(Element.FIRE) : 0;
      final int strength = (experience + processTables.getFireBase()) / 4;
      for (final int[] direction : processTables.getBurstDirections()) {
        createRay(x, y, owner, strength, direction[0], direction[1]);
      }
      return true;
    }
    final int spot = processTables.getFireSpots()[context.nextRandom("9FC2") % 18 / 2];
    final int packedPosition = Position.addOffset(x, y, spot);
    if (Position.isOffMap(packedPosition)) {
      return false;
    }
    final int slot = context.findFreeSlot();
    if (slot < 0) {
      return false;
    }
    final Effect effect = context.getEffectInSlot(slot);
    effect.setOwner(owner);
    effect.setCellX(Position.getColumn(packedPosition));
    effect.setFineX(Position.CELL_MIDDLE);
    effect.setCellY(Position.getRow(packedPosition));
    effect.setFineY(Position.CELL_MIDDLE);
    context.nextRandom("A012"); // drawn and not used
    effect.setTimer(1);
    effect.setKind(ObjectKind.FIRE_COLUMN);
    effect.setAnimation(Sequence.FIRE);
    effect.start(ProcessType.FIRE_RISE, new Drift(processTables.getFireSpeed()));
    final int experience = owner <= 2 ? gameState.getPlayer(owner).getExperience(Element.FIRE) : 0;
    effect.setStrength(processTables.getFireBase() + experience);
    context.link(effect, Position.getCell(packedPosition));
    return true;
  }

  void riseFireColumn(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    if (walkerTables.stepAnimation(effect, false)) {
      return;
    }
    effect.setAnimation(Sequence.FIRE_MOVE);
    effect.setType(ProcessType.FIRE_MOVE);
    moveFireColumn(slot);
  }

  void endFireColumn(int slot) {
    final GameObject fire = context.getEffectInSlot(slot);
    if (!walkerTables.stepAnimation(fire, false)) {
      context.releaseRecord(fire);
    }
  }

  void moveFireColumn(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    if (effect.decrementStrength() <= 0) {
      fadeFireColumn(slot);
      return;
    }
    walkerTables.stepAnimation(effect, true);
    final int x = effect.getCellX();
    final int y = effect.getCellY();
    final int here = y * 64 + x;
    if (TileFlag.WATER.isIn(processTables.getTileClass()[context.getTileAt(here)])) {
      fadeFireColumn(slot);
      return;
    }
    if (effect.decrementTimer() <= 0) {
      int level = context.cellAt(here).getLevel();
      final int random = context.nextRandom("8BBC");
      final int firstChoice = Position.chooseNeighbour(random);
      int choice = 0;
      int choiceIndex = 4 * firstChoice;
      int randomBits = random;
      for (int index = 0; index < 8; index++) {
        final int packedPosition = Position.addOffset(x, y, processTables.getFireNear()[firstChoice + index]);
        if (!Position.isOffMap(packedPosition)) {
          final int otherLevel = context.cellAt(Position.getCell(packedPosition)).getLevel();
          boolean take = false;
          if (otherLevel > level) {
            take = true;
          } else if (otherLevel == level) {
            take = randomBits % 2 != 0; // ties: next bit from the bottom
            randomBits /= 2;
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
      effect.setTimer((Bits.BYTE_MAX / (speed != 0 ? speed : 16)) * 2);
    }
    final int nextX = Bits.unsignedWord(effect.getExactX() + effect.getSignedVelocityX());
    final int nextY = Bits.unsignedWord(effect.getExactY() + effect.getSignedVelocityY());
    if (Position.isFineWordOffMap(nextX) || Position.isFineWordOffMap(nextY)) {
      context.releaseRecord(effect);
      return;
    }
    final int oldCell = y * 64 + x;
    final int newCell = (nextY / Position.FINE_PER_CELL) * 64 + nextX / Position.FINE_PER_CELL;
    context.moveToCell(effect, oldCell, newCell);
    effect.setCellX(nextX / Position.FINE_PER_CELL);
    effect.setFineX(nextX);
    effect.setCellY(nextY / Position.FINE_PER_CELL);
    effect.setFineY(nextY);
    if (newCell != oldCell) {
      context.link(effect, newCell);
      context.cellAt(newCell).addFootprint();
    }
    scorchCell(newCell);
    burnCell(newCell);
  }

  private void fadeFireColumn(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    effect.setType(ProcessType.FIRE_END);
    effect.setAnimation(Sequence.FIRE_END);
    endFireColumn(slot);
  }

  void scorchCell(int cell) {
    final int tile = context.getTileAt(cell);
    if (TileShape.isRaisedFlat(processTables.getTileFlags()[tile])
        && !TileFlag.LAVA_CRATER.isIn(processTables.getTileClass()[tile])) {
      context.setTile(cell, Tile.SCORCHED);
    }
  }

  int burnCell(int cell) {
    GameObject other = objects.getFirstInCell(cell);
    int count = 0;
    int burned = 0;
    while (other.isExisting() && count < 400) {
      count++;
      if (other.isKind(ObjectKind.TREE)) { // a tree catches fire
        other.setKind(ObjectKind.BURNING_TREE);
        other.setAnimation(Sequence.BURNING_TREE);
      } else if (other instanceof Figure figure && burnFigure(figure)) {
        burned++;
      }
      other = other.getNextInCell();
    }
    return burned;
  }

  /**
   * A walker or a house in the fire; false when nothing happens to it.
   */
  private boolean burnFigure(Figure figure) {
    if (figure.isKind(ObjectKind.SETTLEMENT)) {
      disasters.burnHouse(figure);
      return true;
    }
    if (!figure.isKind(ObjectKind.WALKER) || figure.isState(ObjectState.AT_MAGNET)) {
      return false;
    }
    if (!figure.isFlag(ObjectFlag.HERO)) {
      burnPerson(figure);
      return true;
    }
    // a hero: own animation by type; 0 = not hurt
    final int sequence = processTables.getEntryAtOffset(CodeTable.HERO_DEATH_SEQUENCE, figure.getHeroType().getCode());
    if (sequence == 0) {
      return false;
    }
    burnPerson(figure);
    figure.setAnimation(sequence);
    return true;
  }

  void burnPerson(Figure other) {
    other.setAnimation(Sequence.BURNING_PERSON);
    other.setKind(ObjectKind.BURNING_PERSON);
    other.setState(ObjectState.BURNING);
    other.setPeople(0);
  }
}
