package pop2.logic;

import static pop2.logic.StateResult.NEXT;
import static pop2.logic.StateResult.NO;
import static pop2.logic.StateResult.YES;

/**
 * Fights between the deities' walkers and houses: meeting, attack and defence round by round, the reward for the winner
 * and the corpse of the loser; a hero always attacks.
 */
final class Fights implements FightActions {

  private final GameTables gameTables;
  private final WalkerTables walkerTables;
  private final GameState gameState;
  private final ObjectTable objects;
  private final GameRandom gameRandom;

  /**
   * The victims of the effects: burning houses.
   */
  private DisasterActions disasters;

  /**
   * The heroes.
   */
  private HeroActions heroes;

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

  Fights(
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
   * The roles of the other parts this part uses (they need each other, so they are given after all are built).
   */
  void useActions(
      DisasterActions disastersPart,
      HeroActions heroesPart,
      SettlementActions settlementsPart,
      WalkerActions walkersPart,
      Mortality mortalityPart) {
    disasters = disastersPart;
    heroes = heroesPart;
    settlements = settlementsPart;
    walkers = walkersPart;
    mortality = mortalityPart;
  }

  /**
   * Two parties meet (81EA). A hero is always the attacker; Helen (hero kind 10) charms instead.
   */
  @Override
  public void start(Figure attacker, Figure defender) {
    if (!attacker.isFlag(ObjectFlag.HERO) && defender.isFlag(ObjectFlag.HERO)) {
      final Figure hero = defender;
      defender = attacker;
      attacker = hero;
    }
    if (attacker.isFlag(ObjectFlag.HERO)) {
      if (attacker.getHeroTarget().isExisting()) {
        attacker.clearHeroTarget(); // (the target's back link is compared, not cleared)
      }
      if (attacker.isHero(HeroType.HELEN)) {
        heroes.charm(attacker, defender);
        return;
      }
    }
    attacker.setPartner(defender);
    defender.setPartner(attacker);
    defender.setState(ObjectState.DEFEND);
    attacker.setState(ObjectState.ATTACK);
    attacker.setAnimation(Sequence.FIGHT);
    if (!attacker.isKind(ObjectKind.SETTLEMENT)) {
      attacker.setFineX(Position.CELL_MIDDLE);
      attacker.setFineY(Position.CELL_MIDDLE);
    }
  }

  void endBattle(Figure winner, Figure loser) {
    long amount = walkerTables.getReward()[0];
    int experienceLevel = 1;
    if (loser.isFlag(ObjectFlag.LEADER)) {
      amount += walkerTables.getReward()[experienceLevel];
      experienceLevel++;
    }
    if (loser.isFlag(ObjectFlag.HERO)) {
      amount += walkerTables.getReward()[experienceLevel];
    }
    if (loser.isKind(ObjectKind.SETTLEMENT)) {
      amount += gameTables.getBattleReward()[loser.getSubtype()];
    }
    final Player winnerPlayer = winner.getOwnerPlayer();
    final Player loserPlayer = loser.getOwnerPlayer();
    winnerPlayer.setMana(winnerPlayer.getMana() + amount);
    winnerPlayer.setBattlesWon(winnerPlayer.getBattlesWon() + 1);
    long left = loserPlayer.getMana() - amount;
    if (left > 0) {
      left = Bits.signed32(left); // (a remainder from 0x80000000 up counts as negative, as in the original)
    }
    loserPlayer.setMana(Math.max(left, 0));
    if (winner.isFlag(ObjectFlag.HERO)) {
      if (loser.isKind(ObjectKind.SETTLEMENT)) {
        disasters.burnHouse(loser);
      } else {
        makeCorpse(loser);
      }
      if (winner.isHero(HeroType.ADONIS)) {
        heroes.splitAdonis(winner);
      }
      winner.setState(ObjectState.HERO_SEEK);
      winner.setAnimation(0);
      return;
    }
    if (loser.isKind(ObjectKind.SETTLEMENT)) {
      settlements.releaseLand(loser, Tile.GRASS);
      settlements.found(winner);
    } else if (winner.isKind(ObjectKind.SETTLEMENT)) {
      settlements.releaseLand(winner, Tile.GRASS);
      settlements.found(winner);
    } else {
      winner.setAnimation(winner.getOwner() == 1 ? Sequence.FIGHT_WON_1 : Sequence.FIGHT_WON_2);
      winner.setState(ObjectState.FIGHT_WON);
    }
    makeCorpse(loser);
  }

  void makeCorpse(Figure loser) {
    mortality.die(loser, true);
    loser.setAnimation(Sequence.CORPSE);
    loser.setKind(ObjectKind.CORPSE);
    loser.setState(ObjectState.FIGHT_LOST);
    if (loser.isFlag(ObjectFlag.HERO)) {
      loser.setState(ObjectState.HERO_DEATH);
      loser.setAnimation(Sequence.HERO_DEATH);
    }
  }

  StateResult meet(Figure object) {
    Figure friend = null; // (the last own and the last enemy figure on the cell)
    Figure foe = null;
    for (final GameObject other : objects.getChain((object.getCellY() * Position.MAP_CELLS + object.getCellX()))) {
      if (other instanceof Figure figure && figure.isWalkerOrSettlement() && figure != object) {
        if (figure.getOwner() == object.getOwner()) {
          friend = figure;
        } else {
          foe = figure;
        }
      }
      if (other.isFlag(ObjectFlag.CHARMED)) {
        return NO;
      }
    }
    if (friend != null) {
      walkers.join(object, friend);
      if (friend.isState(ObjectState.WAIT)) {
        friend.setAnimation(0);
        friend.setState(ObjectState.DECIDE);
      }
      return NO;
    }
    if (foe != null) {
      start(object, foe);
      return YES;
    }
    if (object.isFlag(ObjectFlag.HERO)) {
      // 70EB jumps into the handler of state 38, which pays
      // the upkeep before the chase
      return heroes.payAndChase(object);
    }
    return walkers.decide(object);
  }

  StateResult attack(Figure object) {
    walkerTables.stepAnimation(object, true);
    final Figure defender = object.getPartner();
    if (defender.getSignedOwner() <= 0) {
      object.setState(ObjectState.DECIDE);
      object.setAnimation(0);
      return YES;
    }
    final int random = gameRandom.next();
    final int divisor = walkerTables.getFightDivisor();
    // (01BA:7138) people / K with a 16-bit division: when the
    // high word is K or more, it is set to K - 1 and the low word kept. The
    // same is computed for the attacker and then overwritten (bug list point 4).
    final long defenderPopulation = defender.getPeople();
    long high = Bits.getHighWord(defenderPopulation);
    final long low = Bits.unsignedWord(defenderPopulation);
    if (high >= divisor) {
      high = divisor - 1;
    }
    long hit = Bits.toDword(high, low) / divisor * (random % 4 + 1);
    hit = Bits.unsignedWord(hit);
    final long aLoss = defender.getStrength() * hit + 10;
    final long dLoss = object.getStrength() * hit + 10;
    defender.setPeople(defender.getPeople() - dLoss);
    object.setPeople(object.getPeople() - aLoss);
    if (object.getSignedPeople() <= 0) {
      if (defender.getSignedPeople() <= 0) {
        mortality.die(object, false);
        mortality.die(defender, false);
        return NO;
      }
      endBattle(defender, object);
      return NO;
    }
    if (defender.getSignedPeople() <= 0) {
      endBattle(object, defender);
    }
    return YES;
  }

  StateResult defend(Figure object) {
    final Figure attacker = object.getPartner();
    if (attacker.isExisting()
        && attacker.getSignedOwner() > 0
        && attacker.isState(ObjectState.ATTACK)
        && attacker.getPartner().equals(object)) {
      return YES;
    }
    object.setAnimation(0);
    object.setState(ObjectState.DECIDE);
    return NEXT;
  }
}
