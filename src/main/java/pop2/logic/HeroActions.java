package pop2.logic;

/**
 * What the other parts of the object simulation may ask of the heroes: look for an enemy, chase him, charm (Helen),
 * split (Adonis). Implemented by {@link Heroes}.
 *
 * <p>An interface, so that the parts of the simulation can call each other without a circle of dependencies.
 */
interface HeroActions {

  /**
   * State HERO_SEEK: the hero chooses his next target.
   */
  StateResult seek(Figure hero);

  /**
   * State HERO_CHASE: pay the upkeep, then chase the target.
   */
  StateResult payAndChase(Figure hero);

  /**
   * Helen charms someone instead of fighting.
   */
  void charm(Figure helen, Figure victim);

  /**
   * An object leaves the game or joins another: the links between heroes and their targets end.
   */
  void releaseLinks(Figure object);

  /**
   * Adonis after a won fight splits while he has more than 20 people.
   */
  void splitAdonis(Figure adonis);
}
