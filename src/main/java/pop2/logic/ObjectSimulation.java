package pop2.logic;

import static pop2.logic.StateResult.AGAIN;
import static pop2.logic.StateResult.NEXT;
import static pop2.logic.StateResult.NO;
import static pop2.logic.StateResult.UNHANDLED;
import static pop2.logic.StateResult.YES;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * One tick of every record of the object table (walkers, houses, heroes, corpses, neutral creatures): first the terrain
 * hazards, then the handler of the object's state, which lies in the part responsible for it ({@link Walkers}, {@link
 * Settlements}, {@link Fights}, {@link PapalMagnet}, {@link Heroes}, {@link Hazards}, {@link Disasters}, {@link
 * NeutralCreatures}).
 */
public final class ObjectSimulation implements Mortality {

  /**
   * Figures found outside the map (at most 100 until taken): object and its record.
   */
  private final List<OffMapDebugNote> offMapDebugNotes = new ArrayList<>();

  private final WalkerTables walkerTables;

  /**
   * (debugging aid) States without a handler, with their count; shown by the checks and the script's stats, should stay
   * empty.
   */
  private final Map<Object, Integer> unhandledDebugCounts = new java.util.LinkedHashMap<>();

  /**
   * The deity that lost after the last tick (0 = none).
   */
  private int loser;

  private final GameTables gameTables;
  private final GameState gameState;

  /**
   * The game's random generator.
   */
  private final GameRandom gameRandom;

  /**
   * The object table and the chains of the cells.
   */
  private final ObjectTable objects;

  /**
   * The houses: their tick and their size.
   */
  private final Settlements settlements;

  /**
   * The neutral creatures.
   */
  private final NeutralCreatures neutrals;

  /**
   * The heroes.
   */
  private final Heroes heroes;

  /**
   * The terrain hazards and the plague.
   */
  private final Hazards hazards;

  /**
   * The victims of the effects (whirlwind, lightning, fire).
   */
  private final Disasters disasters;

  /**
   * The walkers: deciding, walking, upkeep.
   */
  private final Walkers walkers;

  /**
   * The fights.
   */
  private final Fights fights;

  /**
   * The papal magnets.
   */
  private final PapalMagnet magnet;

  public ObjectSimulation(GameTables tables, WalkerTables walkerTablesArg, GameState gameStateArg) {
    gameTables = tables;
    gameState = gameStateArg;
    walkerTables = walkerTablesArg;
    gameRandom = gameState.getRandom();
    objects = new ObjectTable(gameState);
    neutrals = new NeutralCreatures(gameTables, walkerTables, gameState, objects, gameRandom);
    settlements = new Settlements(gameTables, gameState, objects);
    heroes = new Heroes(gameTables, gameState, objects);
    hazards = new Hazards(gameTables, walkerTables, gameState, objects, offMapDebugNotes, unhandledDebugCounts);
    disasters = new Disasters(gameTables, walkerTables, gameState, objects);
    walkers = new Walkers(gameTables, walkerTables, gameState, objects, gameRandom);
    fights = new Fights(gameTables, walkerTables, gameState, objects, gameRandom);
    magnet = new PapalMagnet(walkerTables, gameState, objects);
    // the parts need each other: each knows the others only by the role it needs (an interface)
    neutrals.useActions(this);
    settlements.useActions(neutrals, walkers);
    heroes.useActions(fights, settlements, walkers);
    hazards.useActions(magnet, settlements, this);
    disasters.useActions(settlements, walkers, this);
    walkers.useActions(fights, heroes, magnet, settlements, this);
    fights.useActions(disasters, heroes, settlements, walkers, this);
    magnet.useActions(walkers);
  }

  /**
   * What the effects change in the object simulation (for Processes).
   */
  EffectTargets getEffectTargets() {
    return new EffectTargets(objects, this, settlements, disasters, magnet, neutrals);
  }

  /**
   * The land and the effects: heroes and neutral creatures change them.
   */
  void setLandAndEffects(World newWorld, Processes newProcesses) {
    walkers.setWorld(newWorld);
    neutrals.setLandAndEffects(newWorld, newProcesses);
  }

  // ---------------------------------------------------------------- the tick

  /**
   * An object dies: the deity loses popularity (more for its leader, and the magnet jumps), a house gives its land
   * back, heroes forget it. With keep false its record is freed at once.
   */
  @Override
  public void die(Figure object, boolean keep) {
    final Player player = object.getOwnerPlayer();
    player.setPopularity(player.getPopularity() - 2);
    if (object.isFlag(ObjectFlag.LEADER)) {
      player.setLeadersLost(player.getLeadersLost() + 1);
      player.setPopularity(player.getPopularity() - 10);
      magnet.loseLeader(object); // (BE8D: the magnet jumps to the leader)
    }
    if (object.isKind(ObjectKind.SETTLEMENT)) {
      settlements.releaseLand(object, Tile.GRASS);
    }
    heroes.releaseLinks(object);
    if (!keep) {
      object.setOwner(0);
      objects.unlink(object);
    }
    object.setPeople(0);
  }

  // ------------------------------------------------------------- the tick

  // -- state 2: decide

  /**
   * One game tick for all figures. The clock has gone on already (Game.tick).
   */
  public void tick() {
    gameState.getProgress().setFigureListFull(false);
    for (int owner = 1; owner <= 2; owner++) {
      final Player player = gameState.getPlayer(owner);
      if (player.getMana() > player.getHighestMana()) {
        player.setHighestMana(player.getMana());
      }
      if (player.getSignedPopulation() > player.getSignedLargestPopulation()) {
        player.setLargestPopulation(player.getPopulation());
      }
      player.clearReports();
    }
    for (final Figure object : gameState.getFigures()) {
      if (object.getOwner() == 0) {
        continue;
      }
      if (stepObject(object)) {
        final Player player = object.getOwnerPlayer();
        player.setPopulation(player.getPopulation() + object.getPeople());
      }
    }
    // after the objects: a deity without people has lost;
    // deity 1 is checked first
    loser = 0;
    for (int deity = 1; deity <= 2; deity++) {
      if (gameState.getPlayer(deity).getPopulation() == 0) {
        loser = deity;
        break;
      }
    }
  }

  /**
   * Run the state handler(s) of one object for one tick; true when its people count for the owner.
   */
  boolean stepObject(Figure object) {
    hazards.checkHazards(object); // (the state handler runs in any case)
    for (int attempt = 0; attempt < 8; attempt++) { // re-dispatch after state changes
      final ObjectState state = object.getState();
      final StateResult result = dispatchState(state, object);
      if (result == UNHANDLED) {
        unhandledDebugCounts.merge(state, 1, Integer::sum);
        return true;
      }
      if (result == NEXT) {
        continue;
      }
      if (result == AGAIN) { // (jump back to 66EE: hazard check, then dispatch)
        hazards.checkHazards(object);
        continue;
      }
      return result == YES;
    }
    return true;
  }

  private StateResult dispatchState(ObjectState state, Figure object) {
    return switch (state) {
      case DECIDE -> walkers.decide(object);
      case WALK -> walkers.walk(object);
      case SETTLEMENT -> settlements.tickHouse(object);
      case BURNING, STARVED, WHIRLPOOL_DEATH -> walkers.dieAfterAnimation(object);
      case WAIT -> walkers.waitThenDecide(object);
      case MEET -> fights.meet(object);
      case ATTACK -> fights.attack(object);
      case DEFEND -> fights.defend(object);
      case FIGHT_LOST, CHARRED, CRACK_DEATH, SWAMP_DEATH, PLAGUE_DEATH, HERO_DEATH -> walkers.decayCorpse(object);
      case DROPPED, BOUNCED, FIGHT_WON -> walkers.finishShortAnimation(object);
      case GO_TO_MAGNET -> magnet.goToMagnet(object, false);
      case AT_MAGNET -> magnet.stayAtMagnet(object);
      case BURNING_SETTLEMENT -> disasters.spreadFire(object);
      case RUIN, NEUTRAL_RUIN -> disasters.crumble(object);
      case STRUCK -> disasters.strikePerson(object);
      case STRUCK_SETTLEMENT -> disasters.strikeHouse(object);
      case RECOVER -> disasters.recover(object);
      case WHIRLED -> disasters.followWhirlwind(object);
      case DROWNING -> hazards.drown(object);
      case CONVERTED -> hazards.convert(object);
      case LAVA -> hazards.burnInLava(object);
      case HERO_SEEK -> heroes.seek(object);
      case HERO_CHASE -> heroes.payAndChase(object);
      case CHARMED -> heroes.followCharmer(object);
      case NEUTRAL -> {
        neutrals.moveCreature(object);
        yield NO;
      }
      default -> UNHANDLED;
    };
  }

  public List<OffMapDebugNote> getOffMapDebugNotes() {
    return offMapDebugNotes;
  }

  WalkerTables getWalkerTables() {
    return walkerTables;
  }

  public Map<Object, Integer> getUnhandledDebugCounts() {
    return unhandledDebugCounts;
  }

  int getLoser() {
    return loser;
  }

  void setLoser(int loser) {
    this.loser = loser;
  }

  Settlements getSettlements() {
    return settlements;
  }

  public GameTables getGameTables() {
    return gameTables;
  }

  GameRandom getGameRandom() {
    return gameRandom;
  }

  ObjectTable getObjects() {
    return objects;
  }
}
