package pop2.logic;

import static pop2.logic.Bits.sign;
import static pop2.logic.Bits.signed8;
import static pop2.logic.StateResult.AGAIN;
import static pop2.logic.StateResult.NEXT;
import static pop2.logic.StateResult.NO;
import static pop2.logic.StateResult.YES;

/**
 * The walkers: deciding where to go (settle, join, fight, go to the magnet), walking step by step around obstacles,
 * entering a house or a cell, the upkeep, and the short states after an animation (dying, corpses, waiting).
 */
final class Walkers implements WalkerActions {

  /**
   * (bug list point 29, without the fix) The limits for breaking an enemy wall are read from the sequence data at these
   * offsets instead of from the code segment (two words each, low word first).
   */
  private static final int MISREAD_WALL_HOLD = 0xB8E;

  private static final int MISREAD_WALL_BREACH = 0xB92;

  /**
   * (bug list point 48) The water test indexes the tile classes with a byte doubled: only its low 7 bits count.
   */
  private static final int WATER_INDEX_RANGE = 128;

  private final GameTables gameTables;
  private final WalkerTables walkerTables;
  private final GameState gameState;
  private final ObjectTable objects;
  private final GameRandom gameRandom;

  /**
   * Set while a walker's next step follows a road (it then walks faster).
   */
  private boolean road;

  /**
   * The fights.
   */
  private FightActions fights;

  /**
   * The heroes.
   */
  private HeroActions heroes;

  /**
   * The papal magnets.
   */
  private MagnetActions magnet;

  /**
   * The settlements: founding a house, giving land back, the tick of a house.
   */
  private SettlementActions settlements;

  /**
   * The original compares the footprints where they lie in their byte, above the three bits of the level: 8, 16, 24 ...
   */
  private static final int FOOTPRINT_STEP = 8;

  /**
   * Dying.
   */
  private Mortality mortality;

  Walkers(
      GameTables gameTables,
      WalkerTables walkerTables,
      GameState gameState,
      ObjectTable objects,
      GameRandom gameRandom) {
    this.gameTables = gameTables;
    this.walkerTables = walkerTables;
    this.gameState = gameState;
    this.objects = objects;
    this.gameRandom = gameRandom;
  }

  /**
   * The land: during Armageddon a walker blocked by water raises it; null until set.
   */
  private World world;

  /**
   * The roles of the other parts this part uses (they need each other, so they are given after all are built).
   */
  void useActions(
      FightActions fightsPart,
      HeroActions heroesPart,
      MagnetActions magnetPart,
      SettlementActions settlementsPart,
      Mortality mortalityPart) {
    fights = fightsPart;
    heroes = heroesPart;
    magnet = magnetPart;
    settlements = settlementsPart;
    mortality = mortalityPart;
  }

  void setWorld(World land) {
    world = land;
  }

  private Cell cellAt(int cell) {
    return gameState.getLandMap().getCell(cell);
  }

  /**
   * The original addresses a cell with a 16-bit offset into its data segment: a figure outside the map reads whatever
   * lies there, wrapped at 64 KB (bug list point 74).
   */
  private int getTile(int cell) {
    return cellAt(cell).getTile();
  }

  /**
   * Set velocity and number of steps towards (tx16, ty16).
   */
  int aimAt(Figure object, int targetFineX, int targetFineY) {
    final Walker walker = object.getWalker();
    final int speed = walker.getSpeed();
    final int divisor = speed != 0 ? speed : 16;
    int steps;
    if (targetFineX / Position.FINE_PER_CELL == object.getCellX()
        && targetFineY / Position.FINE_PER_CELL == object.getCellY()) {
      final int dx = Bits.unsignedByte(targetFineX) - object.getFineX();
      final int dy = Bits.unsignedByte(targetFineY) - object.getFineY();
      walker.setVelocity(sign(dx) * speed, sign(dy) * speed);
      steps = Math.abs(dx) / divisor; // the original divides |dx| in both cases
    } else {
      walker.setVelocity(
          sign(targetFineX / Position.FINE_PER_CELL - object.getCellX()) * speed,
          sign(targetFineY / Position.FINE_PER_CELL - object.getCellY()) * speed);
      steps = Position.FINE_PER_CELL / divisor;
    }
    object.setStepsLeft(steps);
    return steps;
  }

  /**
   * src (a walker) moves into dst.
   */
  @Override
  public void join(Figure source, Figure target) {
    if (source.isFlag(ObjectFlag.HERO)) {
      target.becomeHero(source.getHeroType());
      target.setGraphicsClass(source.getGraphicsClass());
    }
    heroes.releaseLinks(source);
    final int flags = source.getFlags();
    target.addFlags(flags);
    if (ObjectFlag.OVERLAY.isIn(flags)) {
      target.setOverlaySequence(source.getOverlaySequence());
    }
    if (ObjectFlag.LEADER.isIn(flags)) {
      source.getOwnerPlayer().setLeader(target);
    }
    if (source.getSignedStrength() > target.getSignedStrength()) {
      target.setStrength(source.getStrength());
    }
    target.setPeople(target.getPeople() + source.getPeople());
    if (gameState.getScreen().getShownFigure().equals(source)) {
      gameState.getScreen().setShownFigure(target);
    }
    source.setOwner(0);
    source.setPeople(0);
    objects.unlink(source);
  }

  /**
   * Pay the owner's upkeep from the walker's people; false = died.
   */
  @Override
  public boolean payUpkeep(Figure object) {
    final Player player = object.getOwnerPlayer();
    if (gameState.getSpecialCodes().isOn(SpecialCode.BIGLEGGY)
        && player.equals(gameState.getPlayerOfOwner(gameState.getScreen().getHumanDeity()))) {
      return true; // option: the human deity's walkers need no upkeep
    }
    object.setPeople(object.getPeople() - player.getUpkeep());
    if (object.getSignedPeople() <= 0) {
      mortality.die(object, true);
      object.setAnimation(Sequence.STARVING);
      object.setState(ObjectState.STARVED);
      if (object.isFlag(ObjectFlag.HERO)) {
        object.setAnimation(Sequence.HERO_DEATH);
        object.setState(ObjectState.HERO_DEATH);
      }
      return false;
    }
    return true;
  }

  @Override
  public StateResult decide(Figure object) {
    final Player player = object.getOwnerPlayer();
    if (!payUpkeep(object)) {
      return AGAIN;
    }
    if (object.isFlag(ObjectFlag.HERO)) {
      return heroes.seek(object);
    }
    if (player.isBehaviour(Behaviour.GO_TO_MAGNET)) {
      return magnet.goToMagnet(object, Fixes.isActive(2)); // (pays the upkeep a second time; fix 2: not)
    }
    int wanted = 0;
    if (player.isBehaviour(Behaviour.JOIN)) {
      wanted = object.getOwner();
    } else if (player.isBehaviour(Behaviour.FIGHT)) {
      wanted = object.getOwner() == 1 ? 2 : 1;
    }
    final int x = object.getCellX();
    final int y = object.getCellY();
    final Walker walker = object.getWalker();
    final int searchCells = walkerTables.getSearchCount(walker.getSearchRange());
    int targetX = -1;
    int targetY = -1;
    for (int index = 0; index <= searchCells; index++) {
      final int cellX = x + walkerTables.getSearchDx()[index];
      final int cellY = y + walkerTables.getSearchDy()[index];
      if (cellX < 0 || cellX >= 64 || cellY < 0 || cellY >= 64) {
        continue;
      }
      final int cell = cellY * 64 + cellX;
      boolean hit = false;
      boolean blocked = false;
      int visited = 0;
      for (GameObject other = objects.getFirstInCell(cell);
          other.isExisting() && visited < 400;
          other = other.getNextInCell()) {
        visited++;
        if (other.isKind(ObjectKind.ROCK)) {
          blocked = true;
          break;
        }
        if (other.getOwner() == wanted) {
          if (wanted == object.getOwner()) {
            if (other.isKind(ObjectKind.WALKER)) {
              hit = true;
              break;
            }
          } else if (!other.isKind(ObjectKind.WALKER)) {
            hit = true;
            break;
          }
        }
      }
      if (blocked) {
        continue;
      }
      if (hit) {
        targetX = cellX;
        targetY = cellY;
        break;
      }
      if (TileFlag.FLAT.isIn(gameTables.getTileClass()[getTile(cell)])) {
        targetX = cellX;
        targetY = cellY;
        if (wanted == 0) {
          break;
        }
      }
    }
    if (targetX == 0 && targetY == 0) {
      // (01BA:6860) the original keeps the target as the word
      // y * 256 + 4 x and tests it for 0: cell (0, 0) counts as "no target"
      // (bug list point 71)
      targetX = -1;
    }
    if (targetX < 0) {
      final CellPoint wanderTarget = chooseWanderCell(object);
      if (wanderTarget == null) {
        return YES;
      }
      if (road) { // on a road: aim with extra speed
        final int speed = walker.getSpeed();
        walker.setSpeed(Math.min(Bits.BYTE_MAX, speed + walkerTables.getRoadSpeed()));
        aimAt(object, wanderTarget.x() * Position.FINE_PER_CELL, wanderTarget.y() * Position.FINE_PER_CELL);
        walker.setSpeed(walker.getSpeed() - walkerTables.getRoadSpeed());
        object.setState(ObjectState.WALK);
        walker.setNextState(ObjectState.DECIDE);
        return walk(object);
      }
      targetX = wanderTarget.x();
      targetY = wanderTarget.y();
    }
    aimAt(object, targetX * Position.FINE_PER_CELL, targetY * Position.FINE_PER_CELL);
    object.setState(ObjectState.WALK);
    walker.setNextState(ObjectState.DECIDE);
    return walk(object);
  }

  /**
   * The neighbour cell a walker without a target goes to: the first road that is not straight back, else the one with
   * the fewest footprints; null if every neighbour is water, a rock or off the map.
   */
  private CellPoint chooseWanderCell(Figure object) {
    final int random = gameRandom.next();
    final int start = Position.chooseNeighbour(random);
    CellPoint best = null;
    int bestC = Bits.BYTE_MAX;
    final int x = object.getCellX();
    final int y = object.getCellY();
    road = false;
    final int backX = Bits.unsignedByte(-sign(object.getWalker().getSignedVelocityX()));
    final int backY = Bits.unsignedByte(-sign(object.getWalker().getSignedVelocityY()));
    for (int attempt = 0; attempt < 8; attempt++) {
      final int reverse = 7 - attempt;
      final int cellX = x + walkerTables.getNeighbourDx()[start + attempt];
      final int cellY = y + walkerTables.getNeighbourDy()[start + attempt];
      if (cellX < 0 || cellX >= 64 || cellY < 0 || cellY >= 64) {
        continue;
      }
      final int cell = cellY * 64 + cellX;
      final int tileClass = gameTables.getTileClass()[getTile(cell)];
      if (TileFlag.WATER.isIn(tileClass)) {
        continue;
      }
      if (TileFlag.ROAD.isIn(tileClass)
          && walkerTables.getRoadWeight0()[start + attempt] != 0
          && (walkerTables.getRoadWeight1()[start + attempt] != backX
              || walkerTables.getRoadWeight0()[start + attempt] != backY)) {
        // first road cell that is not straight back. (
        // 01BA:69BF) a road on cell (0, 0) is taken but gets no extra
        // speed (bug list point 71)
        road = cellX != 0 || cellY != 0;
        return new CellPoint(cellX, cellY);
      }
      if (objects.isKindOnCell(cell, ObjectKind.ROCK)) {
        continue;
      }
      final int foot = FOOTPRINT_STEP * cellAt(cell).getFootprints(); // (compared with the bit mask below)
      if (foot == bestC) {
        // tie: a random bit decides. Quirk of the original: when the bit
        // says no, the remembered "best" value is overwritten with the
        // bit mask (1 << k), which changes later comparisons (bug list point 1)
        final int mask = reverse != 0 ? 1 << reverse : 0;
        if ((random & mask) != 0) {
          best = new CellPoint(cellX, cellY);
        } else {
          bestC = mask;
        }
      } else if (foot < bestC) {
        bestC = foot;
        best = new CellPoint(cellX, cellY);
      }
    }
    return best;
  }

  StateResult walk(Figure object) {
    final Walker walker = object.getWalker();
    final int nextStep = object.getAnimation() + 4;
    object.setAnimation(walkerTables.getSequenceWord(nextStep) < 0 ? 0 : nextStep);
    final int steps = object.getStepsLeft() - 1;
    object.setStepsLeft(steps);
    if (steps < 0) {
      object.setState(walker.getNextState());
      return NEXT;
    }
    final int fineX = Bits.unsignedWord(object.getExactX() + walker.getSignedVelocityX());
    final int fineY = Bits.unsignedWord(object.getExactY() + walker.getSignedVelocityY());
    if (fineX / Position.FINE_PER_CELL == object.getCellX() && fineY / Position.FINE_PER_CELL == object.getCellY()) {
      object.setFineX(fineX);
      object.setFineY(fineY);
      return YES;
    }
    final int cellX = fineX / Position.FINE_PER_CELL;
    final int cellY = fineY / Position.FINE_PER_CELL;
    boolean bounce = !(cellX < 64 && cellY < 64);
    if (!bounce) {
      final int cell = cellY * 64 + cellX;
      if (cellAt(cell).getLevel() == 0
          && TileShape.getOwnCornerRaise(walkerTables.getTileFlags()[getTile(cell)]) == 0) {
        // sea level ahead: the deity notes walker and cell; a computer
        // deity raises land there (player +0x32 / +0x34)
        final Player player = object.getOwnerPlayer();
        player.setStrandedWalker(object);
        player.setStrandedPosition(new CellPoint(cellX, cellY));
      }
      // water ahead? (01BA:6AB7-6AF7, bug list point 48): above sea level
      // the class of the level number (never water), at sea level that of
      // the tile -- doubled in a byte, so tiles 128-255 use tile - 128
      final int level = cellAt(cell).getLevel();
      final int waterIndex =
          Fixes.isActive(48) ? getTile(cell) : (level != 0 ? level : getTile(cell)) % WATER_INDEX_RANGE;
      if (TileFlag.WATER.isIn(gameTables.getTileClass()[waterIndex])) {
        bounce = true;
      } else {
        int visited = 0;
        for (GameObject other = objects.getFirstInCell(cell);
            other.isExisting() && visited < 400;
            other = other.getNextInCell()) {
          visited++;
          if (other.isKind(ObjectKind.WALL_PIECE)) {
            if (other.getOwner() == object.getOwner()) {
              break; // own wall: walk in
            }
            final int wallResult = meetEnemyWall(object, other);
            if (wallResult == 2) {
              return finishShortAnimation(object);
            }
            bounce = wallResult == 1;
            break;
          }
          if (other.isKind(ObjectKind.ROCK)) {
            bounce = true;
            break;
          }
        }
      }
    }
    if (bounce) {
      turnRight(object);
      return YES;
    }
    objects.moveTo(object, fineX, fineY);
    return enterCell(object);
  }

  /**
   * A walker steps towards a piece of an enemy city wall: more than 20,000 + 128 e people break it (2), fewer than
   * 3,000 + 128 e bounce off (1), in between walk in (0). e: earth experience (bug list point 46).
   */
  private int meetEnemyWall(Figure object, GameObject other) {
    final int earthExperience = (Fixes.isActive(46) ? other : object).getOwnerPlayer().getExperience(Element.EARTH);
    final long wallHigh = gameTables.getValue(CodeTable.WALL_LIMITS_HIGH);
    final long breach =
        Bits.toDword(wallHigh, gameTables.getValue(CodeTable.WALL_BREACH)) + (long) earthExperience * 128;
    final long hold = Bits.toDword(wallHigh, gameTables.getValue(CodeTable.WALL_HOLD)) + (long) earthExperience * 128;
    final long population = object.getPeople();
    if (population > breach) {
      object.setState(ObjectState.BOUNCED);
      object.setAnimation(object.getOwner() == 1 ? Sequence.WALL_BREACH_1 : Sequence.WALL_BREACH_2);
      other.setKind(ObjectKind.WALL_RUBBLE);
      other.setAnimation(gameTables.getEntryAtOffset(CodeTable.WALL_RUBBLE_SEQUENCE, other.getSubtype()));
      return 2;
    }
    return population < hold ? 1 : 0;
  }

  /**
   * Turn 45 degrees clockwise.
   */
  private void turnRight(Figure object) {
    final Walker walker = object.getWalker();
    final int speed = walker.getSpeed();
    final int velocityX = sign(walker.getSignedVelocityX());
    final int velocityY = sign(walker.getSignedVelocityY());
    int nextX;
    int nextY;
    switch ((velocityX + 1) * 3 + velocityY + 1) {
      case 0 -> {
        nextX = 0;
        nextY = -1;
      } // (-1, -1)
      case 1 -> {
        nextX = -1;
        nextY = -1;
      } // (-1, 0)
      case 2 -> {
        nextX = -1;
        nextY = 0;
      } // (-1, 1)
      case 3 -> {
        nextX = 1;
        nextY = -1;
      } // (0, -1)
      case 5 -> {
        nextX = -1;
        nextY = 1;
      } // (0, 1)
      case 6 -> {
        nextX = 1;
        nextY = 0;
      } // (1, -1)
      case 7 -> {
        nextX = 1;
        nextY = 1;
      } // (1, 0)
      case 8 -> {
        nextX = 0;
        nextY = 1;
      } // (1, 1)
      default -> {
        nextX = 0;
        nextY = 0;
      } // (0, 0)
    }
    walker.setVelocity(nextX * speed, nextY * speed);
  }

  /**
   * Interactions after stepping into a new cell.
   */
  private StateResult enterCell(Figure object) {
    if (object.isFlag(ObjectFlag.CHARMED)) {
      if (object.getCharmer().isExisting()) {
        return YES;
      }
      object.removeFlags(ObjectFlag.CHARMED);
    }
    final int cell = (object.getCellY() * Position.MAP_CELLS + object.getCellX());
    boolean wall = false;
    int priority = 0;
    Figure other = GameObject.none(gameState);
    for (final GameObject occupant : objects.getChain(cell)) {
      if (occupant == object || occupant.getSignedOwner() <= 0) {
        continue;
      }
      if (occupant.isKind(ObjectKind.WALL_PIECE)) {
        wall = true; // (no house on a cell with a wall piece)
      }
      if (occupant.getPeople() == 0) {
        continue;
      }
      if (!(occupant instanceof Figure figure)) {
        continue;
      }
      if (figure.isKind(ObjectKind.SETTLEMENT)) {
        if (figure.getOwner() == object.getOwner()) {
          if (!object.isFlag(ObjectFlag.HERO)) {
            join(object, figure);
            return NO;
          }
        } else if (priority < 4) {
          priority = 4;
          other = figure;
        }
      } else if (figure.isKind(ObjectKind.WALKER)) {
        if (figure.getOwner() != object.getOwner()) {
          if (priority < 2) {
            priority = 2;
            other = figure;
          }
        } else if (priority < 6) {
          priority = 6;
          other = figure;
        }
      }
    }
    if (priority == 4) {
      fights.start(object, other);
      return YES;
    }
    if (priority == 6
        && (object.isFlag(ObjectFlag.HERO) || other.isFlag(ObjectFlag.HERO) || other.isFlag(ObjectFlag.CHARMED))) {
      return YES;
    }
    if (priority == 2 || priority == 6) {
      if (object.isHero(HeroType.HELEN) || object.isFlag(ObjectFlag.CHARMED)) {
        return YES;
      }
      object.getWalker().setNextState(ObjectState.MEET);
      final int steps = aimAt(object, other.getExactX(), other.getExactY());
      if (other.isState(ObjectState.WALK)) {
        other.setStepsLeft(steps + 1);
        other.setState(ObjectState.WAIT);
        other.setAnimation(Sequence.WAIT);
        if (other.isFlag(ObjectFlag.HERO)) {
          other.setAnimation(gameTables.getEntryAtOffset(CodeTable.HERO_WAIT_SEQUENCE, other.getHeroType().getCode()));
        }
      }
      return YES;
    }
    // nothing to meet: settle on flat grass
    final Player player = object.getOwnerPlayer();
    if (player.isBehaviour(Behaviour.GO_TO_MAGNET) || object.isFlag(ObjectFlag.HERO) || wall) {
      return YES;
    }
    if (TileFlag.FLAT.isIn(gameTables.getTileClass()[getTile(cell)])) {
      settlements.found(object);
      player.setPopularity(player.getPopularity() + 1);
      return settlements.tickHouse(object);
    }
    return YES;
  }

  StateResult dieAfterAnimation(Figure object) {
    if (!walkerTables.stepAnimation(object, false)) {
      mortality.die(object, false);
      return NO;
    }
    return YES;
  }

  StateResult decayCorpse(Figure object) {
    final int nextStep = object.getAnimation() + 4;
    if (walkerTables.getSequenceWord(nextStep) < 0) {
      object.setOwner(0);
      object.setPeople(0);
      objects.unlink(object);
    } else {
      object.setAnimation(nextStep);
    }
    return NO;
  }

  StateResult finishShortAnimation(Figure object) {
    final int nextStep = object.getAnimation() + 4;
    if (walkerTables.getSequenceWord(nextStep) < 0) {
      object.setKind(ObjectKind.WALKER);
      object.setState(ObjectState.DECIDE);
      object.setAnimation(0);
    } else {
      object.setAnimation(nextStep);
    }
    return YES;
  }

  StateResult waitThenDecide(Figure object) {
    walkerTables.stepAnimation(object, true);
    final int steps = object.getStepsLeft() - 1;
    object.setStepsLeft(steps);
    if (steps > 0) {
      return YES;
    }
    object.setAnimation(0);
    object.setState(ObjectState.DECIDE);
    return decide(object);
  }

  /**
   * Whether the object can step onto cell (x, y); an enemy wall it is strong enough for turns to rubble.
   */
  private Passability getPassability(Figure object, int x, int y) {
    if (x < 0 || x >= 64 || y < 0 || y >= 64) {
      return Passability.OFF_MAP;
    }
    final int cell = y * 64 + x;
    final int tileClass = gameTables.getTileClass()[getTile(cell)];
    if (TileFlag.WATER.isIn(tileClass)) {
      return Passability.WATER;
    }
    if (TileFlag.isAnyIn(
            tileClass, TileFlag.FUNGUS, TileFlag.CRACK, TileFlag.FONT, TileFlag.SWAMP, TileFlag.LAVA_CRATER)
        && object.isHero(HeroType.PERSEUS)) {
      return Passability.WATER;
    }
    int visited = 0;
    for (GameObject other = objects.getFirstInCell(cell);
        other.isExisting() && visited < 400;
        other = other.getNextInCell()) {
      visited++;
      if (other.isKind(ObjectKind.ROCK)) {
        return Passability.BLOCKED;
      }
      if (other.isKind(ObjectKind.WALL_PIECE) && other.getOwner() != object.getOwner()) {
        // enemy city wall: break it when strong enough, else blocked. The
        // two thresholds are read 0x2E8E / 0x2E92 behind the table segment,
        // i.e. from the animation sequences: far above any population
        // (bug list point 29)
        final long earth =
            (long) (Fixes.isActive(46) ? other : object).getOwnerPlayer().getExperience(Element.EARTH) * 128;
        long strength;
        long hold;
        if (Fixes.isActive(29)) {
          final long wallHigh = gameTables.getValue(CodeTable.WALL_LIMITS_HIGH);
          strength = earth + Bits.toDword(wallHigh, gameTables.getValue(CodeTable.WALL_BREACH));
          hold = earth + Bits.toDword(wallHigh, gameTables.getValue(CodeTable.WALL_HOLD));
        } else {
          strength = earth + getMisreadNumber(MISREAD_WALL_BREACH);
          hold = earth + getMisreadNumber(MISREAD_WALL_HOLD);
        }
        // (the original takes 32,768 to 65,535 people for fewer than none; always corrected, bug list point 78)
        if (object.getSignedPeople() >= strength) {
          if (object.isFlag(ObjectFlag.HERO)) {
            object.setState(ObjectState.BOUNCED);
            object.setAnimation(object.getOwner() == 1 ? Sequence.WALL_BREACH_1 : Sequence.WALL_BREACH_2);
          }
          other.setKind(ObjectKind.WALL_RUBBLE);
          other.setAnimation(
              Bits.unsignedWord(walkerTables.getSequenceWord(Sequence.WALL_RUBBLE_LIST + other.getSubtype())));
        } else if (object.getSignedPeople() <= hold) {
          return Passability.BLOCKED;
        }
      }
    }
    return Passability.FREE;
  }

  /**
   * A number of 32 bits that the original takes from the animation sequences by mistake.
   */
  private long getMisreadNumber(int place) {
    return Bits.toDword(
        Bits.unsignedWord(walkerTables.getSequenceWord(place + 2)),
        Bits.unsignedWord(walkerTables.getSequenceWord(place)));
  }

  /**
   * C36F: one step towards (tx, ty) (heroes, the papal magnet, charmed walkers). A hero blocked by water raises the
   * land in front of it during Armageddon; otherwise the deity notes where it is stuck (player +0x32/+0x34).
   */
  @Override
  public int aimAroundObstacles(Figure object, int targetX, int targetY) {
    final int x = object.getCellX();
    final int y = object.getCellY();
    final int stepX = signed8(targetX) > signed8(x) ? 1 : targetX == x ? 0 : -1;
    final int stepY = signed8(targetY) > signed8(y) ? 1 : targetY == y ? 0 : -1;
    if (stepX == 0 && stepY == 0) {
      return 0;
    }
    int dx = stepX;
    int dy = stepY;
    final Passability passability = getPassability(object, x + stepX, y + stepY);
    if (passability == Passability.WATER) {
      if (gameState.getProgress().isArmageddon() && world != null) {
        world.raisePoint(Bits.unsignedByte(x + stepX), Bits.unsignedByte(y + stepY));
      } else {
        final Player player = object.getOwnerPlayer();
        player.setStrandedWalker(object);
        player.setStrandedPosition(new CellPoint(Bits.unsignedByte(x + stepX), Bits.unsignedByte(y + stepY)));
      }
    }
    if (!passability.isFree()) {
      boolean found = false;
      final int detour = walkerTables.getDetourStart(stepX, stepY);
      for (int attempt = 0; attempt < 8; attempt++) {
        final int detourX = walkerTables.getDetourDx()[detour + attempt];
        final int detourY = walkerTables.getDetourDy()[detour + attempt];
        if (detourX == -stepX && detourY == -stepY) {
          continue;
        }
        if (getPassability(object, x + detourX, y + detourY).isFree()) {
          dx = detourX;
          dy = detourY;
          found = true;
          break;
        }
      }
      if (!found) {
        if (getPassability(object, x - stepX, y - stepY).isFree()) {
          dx = -stepX;
          dy = -stepY;
        } else {
          dx = 0;
          dy = 0;
        }
      }
    }
    final Walker walker = object.getWalker();
    final int speed = walker.getSpeed();
    walker.setVelocity(dx * speed, dy * speed);
    object.setFineX(Position.CELL_MIDDLE);
    object.setFineY(Position.CELL_MIDDLE);
    return Position.FINE_PER_CELL / (speed != 0 ? speed : 16);
  }
}
