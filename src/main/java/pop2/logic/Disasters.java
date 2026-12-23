package pop2.logic;

import static pop2.logic.StateResult.NO;
import static pop2.logic.StateResult.YES;

/**
 * The victims of the effects: walkers carried by a whirlwind, struck by lightning and recovering, burning houses that
 * set their neighbours on fire, ruins.
 */
final class Disasters implements DisasterActions {

  private final GameTables gameTables;
  private final WalkerTables walkerTables;
  private final GameState gameState;
  private final ObjectTable objects;

  /**
   * The settlements: founding a house, giving land back, the tick of a house.
   */
  private SettlementActions settlements;

  /**
   * The walkers: deciding, upkeep, the step around obstacles, joining.
   */
  private WalkerActions walkers;

  /**
   * Dying.
   */
  private Mortality mortality;

  Disasters(GameTables gameTables, WalkerTables walkerTables, GameState gameState, ObjectTable objects) {
    this.gameTables = gameTables;
    this.walkerTables = walkerTables;
    this.gameState = gameState;
    this.objects = objects;
  }

  /**
   * The roles of the other parts this part uses (they need each other, so they are given after all are built).
   */
  void useActions(SettlementActions settlementsPart, WalkerActions walkersPart, Mortality mortalityPart) {
    settlements = settlementsPart;
    walkers = walkersPart;
    mortality = mortalityPart;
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

  @Override
  public void burnHouse(Figure house) {
    final ObjectState state = house.getState();
    if (state == ObjectState.RUIN || state == ObjectState.BURNING_SETTLEMENT) {
      return;
    }
    house.becomeRuin(0);
    settlements.releaseLand(house, Tile.SCORCHED);
    house.setState(ObjectState.BURNING_SETTLEMENT);
    house.setAnimation(walkerTables.getHouseBurnSequence()[house.getSubtype()]);
    house.setPeople(0);
    mortality.die(house, true);
  }

  StateResult spreadFire(Figure object) {
    object.becomeRuin(walkerTables.getRuinTicks());
    final int x = object.getCellX();
    final int y = object.getCellY();
    for (final int neighbour : walkerTables.getFourNeighbours()) { // the fire spreads to the 4 neighbors
      final int targetCell = Position.addOffset(x, y, neighbour);
      if (Position.isOffMap(targetCell)) {
        continue;
      }
      for (final GameObject other : objects.getChain(Position.getCell(targetCell))) {
        if (other instanceof Figure figure) {
          if (figure.isKind(ObjectKind.WALKER) && !figure.isFlag(ObjectFlag.HERO)) {
            figure.setKind(ObjectKind.BURNING_PERSON);
            figure.setState(ObjectState.BURNING);
            figure.setAnimation(Sequence.BURNING_PERSON);
            figure.setPeople(0);
          }
          if (figure.isKind(ObjectKind.SETTLEMENT)) {
            burnHouse(figure);
          }
        }
        if (other.isKind(ObjectKind.TREE)) {
          other.setKind(ObjectKind.BURNING_TREE);
          other.setAnimation(Sequence.BURNING_TREE);
        }
      }
    }
    object.setPeople(0);
    final int nextStep = object.getAnimation() + 4;
    if (walkerTables.getSequenceWord(nextStep) < 0) {
      object.setState(ObjectState.RUIN);
    } else {
      object.setAnimation(nextStep);
    }
    return crumble(object);
  }

  StateResult crumble(Figure object) {
    final int ticksLeft = object.countDownRuin();
    final int cell = object.getCellY() * Position.MAP_CELLS + object.getCellX();
    if (ticksLeft > 0 && TileShape.isRaisedFlat(walkerTables.getTileFlags()[getTile(cell)])) {
      return NO;
    }
    object.setOwner(0);
    object.setPeople(0);
    objects.unlink(object);
    return NO;
  }

  /**
   * Under the bolt a victim loses people every tick; true when it had any. The original takes 32,768 to 65,535 people
   * for none: they lose nothing and die when the bolt ends; always corrected (bug list point 70).
   */
  private boolean takeStruckLoss(Figure object) {
    if (object.getSignedPeople() <= 0) {
      return false;
    }
    final long population = object.getPeople();
    final long loss = Bits.unsigned32(population * (1 << walkerTables.getStrikeShift())) / 128 + 4;
    object.setPeople(population - loss);
    return true;
  }

  StateResult strikePerson(Figure object) {
    walkerTables.stepAnimation(object, true);
    final boolean dead = takeStruckLoss(object) && object.getSignedPeople() < 0; // (js after the subtraction)
    if (!dead) {
      if (object.getEffect().getSignedOwner() > 0) {
        return NO; // still under the bolt
      }
      if (object.getSignedPeople() > 0) {
        object.setState(ObjectState.RECOVER);
        if (object.isFlag(ObjectFlag.HERO)) {
          // (01BA:7731) a hero recovers with the animation of his type
          final int sequence =
              gameTables.getEntryAtOffset(CodeTable.HERO_RECOVER_SEQUENCE, object.getHeroType().getCode());
          if (sequence != 0) {
            object.setAnimation(sequence);
          }
        } else {
          object.setAnimation(Sequence.CHARRED);
        }
        return NO;
      }
    }
    object.setState(ObjectState.CHARRED);
    if (object.isFlag(ObjectFlag.HERO)) {
      // (01BA:76FA) a hero dies with the animation of his type;
      // without one he is left in state 0x20 and does not die
      final int sequence = gameTables.getEntryAtOffset(CodeTable.HERO_DEATH_SEQUENCE, object.getHeroType().getCode());
      if (sequence == 0) {
        return NO;
      }
      object.setAnimation(sequence);
    } else {
      object.setAnimation(Sequence.BURNING_PERSON);
    }
    mortality.die(object, true);
    return NO;
  }

  StateResult strikeHouse(Figure object) {
    walkerTables.stepAnimation(object, true);
    final boolean dead = takeStruckLoss(object) && object.getSignedPeople() < 0;
    if (!dead) {
      if (object.getEffect().getSignedOwner() > 0) {
        return NO;
      }
      if (object.getSignedPeople() > 0) {
        settlements.found(object);
        return NO;
      }
    }
    mortality.die(object, false);
    return NO;
  }

  /**
   * After a lightning strike: shake it off, then decide again.
   */
  StateResult recover(Figure object) {
    final int nextStep = object.getAnimation() + 4;
    if (walkerTables.getSequenceWord(nextStep) < 0) {
      object.setState(ObjectState.DECIDE);
      object.setAnimation(0);
      return walkers.decide(object);
    }
    object.setAnimation(nextStep);
    return NO;
  }

  /**
   * Carried by a whirlwind (+0x20 = its process record): follow it; when it is gone, fall down.
   */
  StateResult followWhirlwind(Figure object) {
    walkerTables.stepAnimation(object, true);
    final Effect whirlwind = object.getEffect();
    if (whirlwind.getOwner() != 0) {
      objects.moveTo(object, whirlwind.getExactX(), whirlwind.getExactY());
    } else {
      object.setState(ObjectState.DROPPED);
      object.setAnimation(Sequence.DROPPED);
    }
    return YES;
  }
}
