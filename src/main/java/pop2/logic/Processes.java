package pop2.logic;

import java.util.Map;
import java.util.function.ToIntFunction;

/**
 * The effect processes: most divine effects create entries in a process table (150 x 32 bytes at 0x3CF0) that the game
 * advances once per tick. This class carries a command out (runCommand) and advances each record by its process type
 * (tick); the effects themselves live in groups (FireEffects, WaterEffects, Earthquake, VolcanoEffects, WeatherEffects,
 * Construction, Landscape, PaintCommands, DeityCommands) that share an EffectContext.
 *
 * <p>Record fields (relative to 0x3CF0 + 32 i): +0x00 kind, +0x06/+0x07 x cell/fine, +0x08/+0x09 y, +0x0A animation,
 * +0x0C owner (0 = free), +0x0E/+0x10 velocity, +0x12 interval reload, +0x14 interval, +0x16 state, +0x18 strength,
 * +0x1A parameter. The earthquake addresses the same fields relative to 0x3CF6 (PROC).
 */
public final class Processes {

  /**
   * The number of effect process records.
   */
  private final ProcessTables processTables;

  /**
   * (debugging aid) Process types and other cases without a handler, with their count (the same map as in the effect
   * context).
   */
  private final Map<Object, Integer> unhandledDebugCounts;

  private final EffectContext context;
  private final WaterEffects water;
  private final VolcanoEffects volcano;
  private final WeatherEffects weather;
  private final FireEffects fire;
  private final Construction construction;
  private final Landscape landscape;
  private final Fungus fungus;
  private final PaintCommands painting;
  private final DeityCommands deityCommands;
  private final Earthquake earthquake;

  public Processes(
      ProcessTables processTables,
      GameState gameState,
      World world,
      ToIntFunction<String> randomSource,
      WalkerTables walkerTables,
      EffectTargets targets) {
    this.processTables = processTables;
    context = new EffectContext(processTables, gameState, world, randomSource, walkerTables, targets);
    unhandledDebugCounts = context.getUnhandledDebugCounts();
    fire = new FireEffects(context);
    water = new WaterEffects(context);
    earthquake = new Earthquake(context);
    volcano = new VolcanoEffects(context, fire);
    weather = new WeatherEffects(context, fire, water);
    construction = new Construction(context);
    landscape = new Landscape(context, fire);
    fungus = new Fungus(context);
    painting = new PaintCommands(context);
    deityCommands = new DeityCommands(context);
  }

  /**
   * Trees, rocks and the other scenery (also for building a level).
   */
  Landscape getLandscape() {
    return landscape;
  }

  /**
   * (Game.scenarioTick) The register a scenario command leaves for the whirlwind: its y.
   */
  void setScenarioRegister(int value) {
    weather.setScenarioRegister(value);
  }

  /**
   * Each tick: the city walls.
   */
  void tickWalls() {
    construction.tickWalls();
  }

  /**
   * Each tick: trees and rocks (sinking, burning).
   */
  void tickScenery() {
    landscape.tickScenery();
  }

  /**
   * One tick of the process table: each record in use goes to the handler of its process type.
   */
  public void tick() {
    for (int index = 0; index < context.getGameState().getEffects().getCount(); index++) {
      final Effect effect = context.getEffectInSlot(index);
      if (effect.getOwner() == 0) {
        continue;
      }
      switch (effect.getType()) {
        case QUAKE_SPREAD -> earthquake.spreadQuake(index);
        case QUAKE_HOLD -> earthquake.holdQuake(index);
        case QUAKE_HEAL -> earthquake.healCell(index);
        case WHIRLPOOL, WHIRLPOOL_2 -> water.moveWhirlpool(index);
        case FIRE_RISE -> fire.riseFireColumn(index);
        case FIRE_MOVE -> fire.moveFireColumn(index);
        case FIRE_END, BOMB_LAND, CLOUD_FADE, RAY_END -> fire.endFireColumn(index);
        case VOLCANO_GROW -> volcano.growVolcano(index);
        case VOLCANO_ERUPT -> volcano.spitVolcanicBombs(index);
        case LAVA -> volcano.flowLava(index);
        case BASALT -> volcano.solidifyBasalt(index);
        case BOMB_WAIT -> volcano.waitBomb(index);
        case BOMB_FLY -> volcano.flyBomb(index);
        case CLOUD -> weather.moveCloud(index);
        case BOLT -> weather.flickerBolt(index);
        case WHIRLWIND_RISE -> weather.riseWhirlwind(index);
        case WHIRLWIND_MOVE -> weather.moveWhirlwind(index);
        case WHIRLWIND_END -> weather.endWhirlwind(index);
        case STORM -> weather.moveStorm(index);
        case STORM_END -> context.releaseRecord(effect);
        case WIND -> weather.blowWind(index);
        case FUNGUS_WAIT -> fungus.waitForStart(index);
        case FUNGUS -> fungus.grow(index);
        case WAVE -> water.moveWave(index);
        case WAVE_NEXT_TICK -> effect.setType(ProcessType.WAVE);
        case RAY -> fire.moveRay(index);
        case RAY_BURN -> fire.burnRay(index);
        default -> unhandledDebugCounts.merge(effect.getType(), 1, Integer::sum);
      }
    }
  }

  /**
   * Carries out the effect of a command; returns its result (0 = failed, else success / count).
   */
  public int runCommand(Command command, int owner, int x, int y) {
    return switch (command) {
      case FIRE_COLUMN -> toInt(fire.castFireColumn(owner, x, y));
      case WHIRLWIND -> toInt(weather.castWhirlwind(owner, x, y));
      case WHIRLPOOL -> toInt(water.castWhirlpool(owner, x, y));
      case CLOUD -> toInt(weather.castCloud(owner, x, y));
      case LIGHTNING -> toInt(weather.castLightning(owner, x, y));
      case EARTHQUAKE -> earthquake.castEarthquake(owner, x, y) != 0 ? 1 : 0;
      case BATHOLITH, BATHOLITH_2 -> toInt(landscape.castBatholith(owner, x, y));
      case VOLCANO -> toInt(volcano.castVolcano(owner, x, y));
      case STORM -> toInt(weather.castStorm(owner, x, y));
      case BASALT -> toInt(volcano.castBasalt(owner, x, y));
      case WIND -> toInt(weather.castWind(owner, x, y));
      case FUNGUS -> toInt(fungus.cast(owner, x, y));
      case TREES -> landscape.castTrees(owner, x, y);
      case FONTS -> toInt(landscape.castFonts(owner, x, y));
      case SWAMP -> toInt(landscape.castSwamp(owner, x, y));
      case FLOWERS -> toInt(landscape.castFlowers(owner, x, y));
      case FIRE_RAIN -> toInt(volcano.castFireRain(owner, x, y));
      case TIDAL_WAVE -> toInt(water.castTidalWave(owner, x, y));
      case CLOUD_END -> toInt(weather.stopCloud(owner, x, y));
      case WALL -> toInt(construction.buildWall(owner, x, y));
      case ROAD -> toInt(construction.buildRoad(owner, x, y));
      case ROAD_REMOVE -> toInt(construction.removeRoad(owner, x, y));
      case FIRE_BURST -> toInt(fire.castFireBurst(owner, x, y));
      case PLAGUE -> toInt(deityCommands.castPlague(owner, x, y));
      case ARMAGEDDON -> toInt(deityCommands.castArmageddon(owner, x, y));
      case PERSEUS -> toInt(deityCommands.createHero(owner, HeroType.PERSEUS));
      case ADONIS -> toInt(deityCommands.createHero(owner, HeroType.ADONIS));
      case HERACLES -> toInt(deityCommands.createHero(owner, HeroType.HERACLES));
      case ODYSSEUS -> toInt(deityCommands.createHero(owner, HeroType.ODYSSEUS));
      case ACHILLES -> toInt(deityCommands.createHero(owner, HeroType.ACHILLES));
      case HELEN -> toInt(deityCommands.createHero(owner, HeroType.HELEN));
      case PAPAL_MAGNET -> toInt(deityCommands.placeMagnet(owner, x, y));
      case SETTLE -> toInt(deityCommands.setBehaviour(owner, Behaviour.SETTLE));
      case GO_TO_MAGNET -> toInt(deityCommands.setBehaviour(owner, Behaviour.GO_TO_MAGNET));
      case JOIN -> toInt(deityCommands.setBehaviour(owner, Behaviour.JOIN));
      case FIGHT -> toInt(deityCommands.setBehaviour(owner, Behaviour.FIGHT));
      case PLANT_TREE -> toInt(landscape.plantTree(owner, x, y));
      case PAINT_BLUE_WALKER -> toInt(painting.placeWalker(1, x, y));
      case PAINT_RED_WALKER -> toInt(painting.placeWalker(2, x, y));
      case PAINT_ROCK -> toInt(painting.placeRock(owner, x, y));
      case PAINT_REMOVE -> toInt(painting.removeObject(owner, x, y));
      case NEUTRAL_CRACKS_LAND -> toInt(context.getNeutrals().create(x, y, NeutralType.CRACKS_LAND));
      case NEUTRAL_LOWERS_LAND -> toInt(context.getNeutrals().create(x, y, NeutralType.LOWERS_LAND));
      case NEUTRAL_RAISES_WHIRLWINDS -> toInt(context.getNeutrals().create(x, y, NeutralType.RAISES_WHIRLWINDS));
      case NEUTRAL_PLANTS_TREES -> toInt(context.getNeutrals().create(x, y, NeutralType.PLANTS_TREES));
      case NEUTRAL_RAISES_FIRE -> toInt(context.getNeutrals().create(x, y, NeutralType.RAISES_FIRE));
      case NEUTRAL_SPREADS_DEATH -> toInt(context.getNeutrals().create(x, y, NeutralType.SPREADS_DEATH));
      case ADD_MANA -> toInt(deityCommands.addMana(owner, x, y));
      default -> throw new IllegalArgumentException("command " + command);
    };
  }

  private static int toInt(boolean value) {
    return value ? 1 : 0;
  }

  ProcessTables getProcessTables() {
    return processTables;
  }

  Map<Object, Integer> getUnhandledDebugCounts() {
    return unhandledDebugCounts;
  }
}
