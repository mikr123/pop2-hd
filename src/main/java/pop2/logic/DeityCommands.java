package pop2.logic;

/**
 * The commands that concern the people of a deity as a whole: plague (78), Armageddon (72), moving the papal magnet
 * (8), behaviour (14 - 20), making the leader a hero (36 - 70) and mana (120).
 */
final class DeityCommands {

  private final EffectContext context;
  private final GameState gameState;
  private final ProcessTables processTables;
  private final ObjectTable objects;
  private final Mortality mortality;
  private final SettlementActions settlements;
  private final MagnetActions magnets;

  DeityCommands(EffectContext context) {
    this.context = context;
    gameState = context.getGameState();
    processTables = context.getProcessTables();
    objects = context.getObjects();
    mortality = context.getMortality();
    settlements = context.getSettlements();
    magnets = context.getMagnets();
  }

  /**
   * Command 78: people and houses of other deities on the cell catch the plague.
   */
  boolean castPlague(int owner, int x, int y) {
    final int cell = EffectContext.getWrappedCell(x, y);
    GameObject other = objects.getFirstInCell(cell);
    for (int visited = 0; other.isExisting() && visited < 400; visited++) {
      if (other instanceof Figure figure && figure.isWalkerOrSettlement() && figure.getOwner() != owner) {
        figure.addFlag(ObjectFlag.OVERLAY);
        figure.setOverlaySequence(Sequence.PLAGUE);
      }
      other = other.getNextInCell();
    }
    return true;
  }

  /**
   * Command 72, once per game: people and houses become heroes; paid again later (bug list point 25).
   */
  boolean castArmageddon(int owner, int x, int y) {
    final GameProgress progress = context.getGameState().getProgress();
    if (progress.isArmageddon()) {
      return !Fixes.isActive(25); // (fix 25: nothing happens, nothing is paid)
    }
    for (final Figure object : context.getGameState().getFigures()) {
      if (object.getOwner() == 0 || !processTables.isArmageddonState(object.getState())) {
        continue;
      }
      if (object.isFlag(ObjectFlag.OVERLAY)) {
        context.killOrReleaseRecord(object, false);
        continue;
      }
      final HeroType hero = HeroType.of((context.nextRandom("BA1B") % 4) * 2); // (Perseus to Odysseus)
      makeHero(object, hero, object.getOwner());
    }
    progress.beginArmageddon();
    return true;
  }

  /**
   * Command 8: move the papal magnet -- only when the deity has a leader.
   */
  boolean placeMagnet(int owner, int x, int y) {
    final Player player = context.getPlayerOf(owner);
    if (!player.getLeader().isExisting() || mortality == null) {
      return false;
    }
    magnets.moveTo(owner, x, y);
    return true;
  }

  boolean setBehaviour(int owner, Behaviour mode) {
    context.getPlayerOf(owner).setBehaviour(mode);
    return true;
  }

  /**
   * Commands 36/58/60/66/68/70: the deity's leader becomes a hero of the given kind.
   */
  boolean createHero(int owner, HeroType hero) {
    final Figure leader = context.getPlayerOf(owner).getLeader();
    if (!leader.isExisting()) {
      return false;
    }
    return makeHero(leader, hero, owner);
  }

  /**
   * Turn an object into a hero: speed + experience / 8 of its element. Odysseus, the fastest hero, gets his base speed
   * twice (intended); Helen reads the air experience (bug list point 26, fix 26).
   */
  private boolean makeHero(Figure object, HeroType hero, int owner) {
    if (mortality != null) {
      magnets.loseLeader(object);
    }
    if (object.isKind(ObjectKind.SETTLEMENT) && mortality != null) {
      settlements.releaseLand(object, Tile.GRASS);
    }
    final Player player = context.getPlayerOf(owner);
    object.setState(ObjectState.HERO_SEEK);
    object.setKind(ObjectKind.WALKER);
    object.setGraphicsClass(0);
    object.setAnimation(0);
    object.becomeHero(hero);
    object.setGraphicsClass(processTables.getHeroClass()[hero.getNumber()]);
    // bug list point 26: for Helen the original reads the air experience (Odysseus' byte +0x55) instead of her own
    // water experience; her branch (01BA:C1FE) is a copy of Odysseus' branch with the read left unchanged. Fix 26
    // reads her own.
    final Element speedElement =
        hero == HeroType.HELEN && !Fixes.isActive(26) ? Element.AIR : hero.getExperienceElement();
    int experienceLevel = player.getExperience(speedElement) / 8;
    if (hero == HeroType.HERACLES) { // doubles his people
      object.setPeople(object.getPeople() * 2);
    }
    final Walker walker = object.getWalker();
    // intended, like Heracles' doubled people above: Odysseus is the fastest hero. His branch in the original
    // (01BA:C1CE) adds the speed and then jumps back onto the common addition (C210), so it counts twice.
    if (hero == HeroType.ODYSSEUS) {
      experienceLevel = Math.min(Bits.BYTE_MAX, experienceLevel + walker.getSpeed());
    }
    walker.setSpeed(Math.min(Bits.BYTE_MAX, experienceLevel + walker.getSpeed()));
    Sound.play(Sound.HERO);
    return true;
  }

  /**
   * Command 120: the number x + 256 * y is added to the deity's mana (special code OBLIVIOUS).
   */
  boolean addMana(int owner, int x, int y) {
    final Player player = gameState.getPlayer(owner <= 2 ? owner : 0);
    player.setMana(player.getMana() + x + 256L * y);
    return true;
  }
}
