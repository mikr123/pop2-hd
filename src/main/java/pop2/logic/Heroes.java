package pop2.logic;

import static pop2.logic.Bits.signed8;
import static pop2.logic.StateResult.AGAIN;
import static pop2.logic.StateResult.YES;

/**
 * The heroes (flag HERO, type {@link HeroType}): they seek the nearest enemy, chase it and fight it; Adonis splits,
 * Helen charms instead of fighting and leads her charmed followers.
 */
final class Heroes implements HeroActions {

  /**
   * (01BA:C576) Adonis splits while he has more than this many people.
   */
  private static final int ADONIS_SPLIT_PEOPLE = 20;

  /**
   * A chase looks for a new target at most this many times in one tick.
   */
  private static final int CHASE_ATTEMPTS = 300;

  /**
   * A hero without a target waits this many steps before he seeks again.
   */
  private static final int SEEK_WAIT_STEPS = 20;

  /**
   * A chain of charmed followers is never followed further than this.
   */
  private static final int CHAIN_LIMIT = 400;

  private final GameTables gameTables;
  private final GameState gameState;
  private final ObjectTable objects;

  /**
   * The fights.
   */
  private FightActions fights;

  /**
   * The settlements: founding a house, giving land back, the tick of a house.
   */
  private SettlementActions settlements;

  /**
   * The walkers: deciding, upkeep, the step around obstacles, joining.
   */
  private WalkerActions walkers;

  Heroes(GameTables gameTables, GameState gameState, ObjectTable objects) {
    this.gameTables = gameTables;
    this.gameState = gameState;
    this.objects = objects;
  }

  /**
   * The roles of the other parts this part uses (they need each other, so they are given after all are built).
   */
  void useActions(FightActions fightsPart, SettlementActions settlementsPart, WalkerActions walkersPart) {
    fights = fightsPart;
    settlements = settlementsPart;
    walkers = walkersPart;
  }

  /**
   * (01BA:C225) The nearest enemy (|dx| + |dy|, ties: later record) that is not charmed and not yet anyone's target;
   * failing that, the last one found. The hero starts chasing it; false when there is no enemy.
   */
  boolean chooseTarget(Figure hero) {
    final int x = hero.getCellX();
    final int y = hero.getCellY();
    final int owner = hero.getOwner();
    int best = Bits.BYTE_MAX;
    Figure free = GameObject.none(gameState);
    Figure anyone = GameObject.none(gameState);
    for (final Figure candidate : gameState.getFigures()) {
      final int otherOwner = candidate.getSignedOwner();
      if (otherOwner <= 0 || otherOwner == owner) {
        continue;
      }
      final int targetHeroes = candidate.getSignedPeopleHighWord();
      if (targetHeroes < 0 || (targetHeroes == 0 && candidate.getPeopleLowWord() == 0)) {
        continue;
      }
      int dx = Bits.unsignedByte(candidate.getCellX() - x);
      dx = signed8(dx) > 0 ? dx : Bits.unsignedByte(-dx);
      int dy = Bits.unsignedByte(candidate.getCellY() - y);
      dy = signed8(dy) > 0 ? dy : Bits.unsignedByte(-dy);
      final int distance = Math.min(Bits.BYTE_MAX, dx + dy);
      if (distance > best || candidate.equals(hero)) {
        continue;
      }
      anyone = candidate;
      if (candidate.isFlag(ObjectFlag.CHARMED) || candidate.getHunter().isExisting()) {
        continue;
      }
      best = distance;
      free = candidate;
    }
    final Figure target = free.isExisting() ? free : anyone;
    if (!target.isExisting()) {
      return false;
    }
    hero.setHeroTarget(target);
    target.setHunter(hero);
    hero.setState(ObjectState.HERO_CHASE);
    return true;
  }

  /**
   * State HERO_SEEK.
   */
  @Override
  public StateResult seek(Figure hero) {
    chooseTarget(hero);
    return YES;
  }

  /**
   * State HERO_CHASE (01BA:C2D7): pay the upkeep, then chase.
   */
  @Override
  public StateResult payAndChase(Figure hero) {
    if (!walkers.payUpkeep(hero)) {
      return AGAIN;
    }
    return chase(hero);
  }

  /**
   * One step towards the target, a fight when it is reached; without a living enemy target a new one, else wait.
   */
  private StateResult chase(Figure hero) {
    for (int attempt = 0; attempt < CHASE_ATTEMPTS; attempt++) {
      final Figure target = hero.getHeroTarget();
      boolean alive = false;
      if (target.isExisting()) {
        final int targetHeroes = target.getSignedPeopleHighWord();
        alive =
            (targetHeroes > 0 || (targetHeroes == 0 && target.getPeopleLowWord() != 0)) && target.getSignedOwner() > 0;
      }
      if (alive && target.getOwner() != hero.getOwner()) {
        final int steps = walkers.aimAroundObstacles(hero, target.getCellX(), target.getCellY());
        hero.setStepsLeft(steps);
        if (steps == 0) {
          fights.start(hero, target);
        } else {
          hero.getWalker().setNextState(ObjectState.HERO_CHASE);
          hero.setState(ObjectState.WALK);
        }
        return AGAIN;
      }
      if (chooseTarget(hero)) {
        continue;
      }
      hero.setStepsLeft(SEEK_WAIT_STEPS);
      hero.getWalker().setNextState(ObjectState.HERO_SEEK);
      hero.setState(ObjectState.WAIT);
      hero.setAnimation(Sequence.WAIT);
      return AGAIN;
    }
    return AGAIN;
  }

  /**
   * (01BA:81EA) Helen meets someone: instead of a fight she charms it; it follows her in her chain.
   */
  @Override
  public void charm(Figure helen, Figure victim) {
    victim.addFlag(ObjectFlag.CHARMED);
    if (victim.isKind(ObjectKind.SETTLEMENT)) {
      settlements.releaseLand(victim, Tile.GRASS);
    }
    final Figure head = helen.getCharmChain();
    if (head.isExisting()) {
      head.setCharmChain(victim);
    }
    helen.setCharmChain(victim);
    victim.setCharmer(helen);
    Sound.play(Sound.CHARMED);
    victim.setCharmChain(helen);
    victim.setState(ObjectState.CHARMED);
    victim.setKind(ObjectKind.WALKER);
    victim.setAnimation(0);
    helen.setState(ObjectState.HERO_SEEK);
    victim.clearHunter();
    helen.clearHeroTarget();
  }

  /**
   * State CHARMED (01BA:7887): a walker charmed by Helen follows its leader in the chain; when the chain is broken it
   * is free again.
   */
  StateResult followCharmer(Figure walker) {
    if (!walkers.payUpkeep(walker)) {
      return AGAIN;
    }
    final int owner = walker.getOwner();
    final Figure leader = walker.getCharmChain();
    boolean follow = false;
    if (leader.isFlag(ObjectFlag.HERO)) {
      follow = leader.getOwner() != 0 && leader.getOwner() != owner;
    } else if (leader.getOwner() == owner
        && leader.isState(ObjectState.WALK)
        && leader.getWalker().getNextState() == ObjectState.CHARMED
        && leader.isFlag(ObjectFlag.CHARMED)) {
      follow = true;
    } else {
      final Figure charmer = walker.getCharmer();
      if (charmer.getSignedOwner() > 0 && charmer.getOwner() != owner && charmer.isFlag(ObjectFlag.HERO)) {
        final Figure charmerLeader = charmer.getCharmChain();
        if (charmerLeader.isExisting()
            && charmerLeader.getSignedOwner() > 0
            && charmerLeader.isFlag(ObjectFlag.CHARMED)) {
          charmerLeader.setCharmChain(walker);
        }
        walker.setCharmChain(charmer);
        charmer.setCharmChain(walker);
        follow = true;
      }
    }
    if (!follow) {
      walker.removeFlags(ObjectFlag.CHARMED);
      walker.setState(ObjectState.DECIDE);
      return AGAIN;
    }
    final int steps = walkers.aimAroundObstacles(walker, leader.getCellX(), leader.getCellY());
    walker.setStepsLeft(steps);
    walker.getWalker().setNextState(ObjectState.CHARMED);
    walker.setState(ObjectState.WALK);
    return YES;
  }

  /**
   * (01BA:C505) An object leaves the game or joins another: a hero forgets its target (the target's back link is only
   * cleared when it equals a stale register -- practically never); Helen releases her charmed followers (walking her
   * chain, which misses the first one); a hero hunting the object forgets it.
   */
  @Override
  public void releaseLinks(Figure object) {
    if (object.isFlag(ObjectFlag.HERO)) {
      object.clearHeroTarget();
      if (object.isHero(HeroType.HELEN)) {
        Figure follower = object.getCharmChain();
        for (int visited = 0; follower.isExisting() && visited < CHAIN_LIMIT; visited++) {
          final Figure next = follower.getCharmChain();
          follower.clearCharmChain();
          follower.removeFlags(ObjectFlag.CHARMED);
          follower.setState(ObjectState.DECIDE);
          follower = next;
        }
      }
    }
    final Figure hunter = object.getHunter();
    if (hunter.isExisting() && hunter.getHeroTarget().equals(object)) {
      hunter.clearHeroTarget();
    }
  }

  /**
   * (01BA:C576) Adonis after a won fight: while he has more than 20 people he halves them and a copy of him appears on
   * the same cell.
   */
  @Override
  public void splitAdonis(Figure adonis) {
    if (gameState.getProgress().isFigureListFull()) {
      return;
    }
    final int splits = gameTables.getValue(CodeTable.ADONIS_SPLITS);
    for (int split = 0; split < splits; split++) {
      final long population = adonis.getPeople();
      if (population <= ADONIS_SPLIT_PEOPLE) {
        return;
      }
      adonis.setPeople(population / 2);
      final Figure copy = objects.findFreeFigure();
      if (copy == null) {
        gameState.getProgress().setFigureListFull(true);
        return;
      }
      copy.copyFrom(adonis);
      copy.clearHeroTarget();
      copy.clearHunter();
      copy.setState(ObjectState.HERO_SEEK);
      copy.setAnimation(0);
      objects.link(copy);
    }
  }
}
