package pop2.logic;

/**
 * What only a hero has: which hero he is and whom he chases. A figure has it as long as it has the flag HERO.
 */
final class Hero {

  private HeroType type;

  /**
   * Whom he chases, or the figure that stands for "none".
   */
  private Figure target;

  Hero(HeroType type, Figure target) {
    this.type = type;
    this.target = target;
  }

  HeroType getType() {
    return type;
  }

  void setType(HeroType type) {
    this.type = type;
  }

  Figure getTarget() {
    return target;
  }

  void setTarget(Figure figure) {
    target = figure;
  }
}
