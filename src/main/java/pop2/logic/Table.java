package pop2.logic;

import static pop2.logic.ExeTable.Unit.BYTE;
import static pop2.logic.ExeTable.Unit.SIGNED_BYTE;
import static pop2.logic.ExeTable.Unit.SIGNED_WORD;
import static pop2.logic.ExeTable.Unit.WORD;

/**
 * The game's tables in POP2.EXE, as offsets from the table block GameTables.tableBase (the block starts with the MANA
 * row 1, 2, 3 ... 17, 40, 100; DATA\LAND{n}.DAT is loaded over its first LAND_FILE_SIZE bytes per world type). Each
 * entry gives offset, unit and, for a table, the number of records and the entries per record (see ExeTable); read them
 * with GameTables.value, entry, entries and records.
 */
public enum Table implements ExeTable {

  /**
   * Mana a settlement pays per payout, by size.
   */
  MANA(0x000, WORD, Table.SIZES),

  /**
   * The bytes DATA\LAND{n}.DAT loads over the start of the block (the land data of a world type: MANA to
   * LAVA_HEIGHT_COLOUR).
   */
  LAND_DATA(0x000, BYTE, Table.LAND_FILE_SIZE),

  /**
   * People a settlement grows by per payout, by size.
   */
  GROWTH(0x26, WORD, Table.SIZES),

  /**
   * Most people a settlement holds before a walker leaves, by size; the computer deity also reads it with
   * AI_KNOCK_INDEX as the lowest population of a target.
   */
  THRESHOLD(0x4C, WORD, Table.SIZES),

  /**
   * Divisor of the people that leave as a walker, by size.
   */
  RELEASE_DIVISOR(0x72, WORD, Table.SIZES),

  /**
   * Mana for taking a settlement, by its size.
   */
  BATTLE_REWARD(0x98, WORD, Table.SIZES),

  /**
   * Ticks between two payouts, by size.
   */
  PAY_PERIOD(0xBE, WORD, Table.SIZES),

  /**
   * Mana for beating a walker: base, leader, hero.
   */
  WALKER_REWARD(0xE4, WORD, 3),

  /**
   * Colour of a tile on the overview map, by tile.
   */
  MAP_COLOUR(0x1E0, BYTE, Table.TILES),

  /**
   * Colours of the heights on the CARTOG map, by height.
   */
  HEIGHT_COLOUR(0x2E8, BYTE, Table.HEIGHTS),

  /**
   * Colours of the heights of lava on the CARTOG map, by height.
   */
  LAVA_HEIGHT_COLOUR(0x2F1, BYTE, Table.HEIGHTS),

  /**
   * Class bits of each tile.
   */
  TILE_CLASS(0x300, WORD, Table.TILES),

  /**
   * Flags of each tile.
   */
  TILE_FLAGS(0x500, BYTE, Table.TILES),

  /**
   * Cells a settlement of each size releases walkers onto.
   */
  RELEASE_CELLS(0x600, BYTE, Table.SIZES),

  /**
   * Settlement size by the number of farmland cells.
   */
  SIZE_BY_COUNT(0x614, BYTE, Table.FARMLAND_COUNTS),

  /**
   * The walls and outbuildings around a settlement of each size (Cell.getSettlementPart).
   */
  SETTLEMENT_PARTS(0x630, BYTE, Table.SIZES, Table.PARTS_PER_SIZE),

  /**
   * The 8 cells around a settlement on which they stand (packed offsets).
   */
  SETTLEMENT_PART_CELLS(0x70E, WORD, END_MARKED),

  /**
   * Cells scanned for farmland (packed offsets).
   */
  SCAN(0x720, WORD, Table.SCAN_CELLS),

  /**
   * The farmland buffer (the game writes it).
   */
  FARM_BUFFER(0x784, WORD, 64),

  /**
   * Size of a rock (low byte).
   */
  ROCK_SIZE(0x7EA, WORD),

  /**
   * Rocks per group when a level is built.
   */
  ROCKS_PER_GROUP(0x7EC, WORD),

  /**
   * Rock groups when a level is built.
   */
  ROCK_GROUPS(0x7EE, WORD),

  /**
   * Animations of rocks (4 words).
   */
  ROCK_ANIMATIONS(0x7F0, WORD, 4),

  /**
   * Offsets for scattering trees and rocks (up to BATHOLITH_RAISE).
   */
  SCATTER(0x7F8, WORD, 49),

  /**
   * Raise steps of the batholith.
   */
  BATHOLITH_RAISE(0x85A, WORD),

  /**
   * Ticks until a burnt tree recovers.
   */
  TREE_RECOVER(0x85C, WORD),

  /**
   * Ticks until a tree rots.
   */
  TREE_ROT(0x85E, WORD),

  /**
   * Trees per planting.
   */
  TREE_COUNT(0x860, WORD),

  /**
   * Forests when a level is built.
   */
  FORESTS(0x862, WORD),

  /**
   * Animations of trees (up to PLANT_BASE).
   */
  TREE_ANIMATIONS(0x864, WORD, 4),

  /**
   * Base of a planting.
   */
  PLANT_BASE(0x86C, WORD),

  /**
   * Life of a tidal wave.
   */
  WAVE_LIFE(0x86E, WORD),

  /**
   * Speed of a tidal wave.
   */
  WAVE_SPEED(0x870, WORD),

  /**
   * Start offsets of a tidal wave.
   */
  WAVE_STARTS(0x872, WORD, END_MARKED),

  /**
   * Animations of a tidal wave.
   */
  WAVE_ANIMATIONS(0x87C, WORD, 4),

  /**
   * Directions of a tidal wave.
   */
  WAVE_DIRECTIONS(0x884, WORD, 8),

  /**
   * Sides of a tidal wave.
   */
  WAVE_SIDES(0x894, WORD, 8),

  /**
   * Moves of a whirlpool.
   */
  WHIRLPOOL_MOVES(0x8B4, WORD, 8),

  /**
   * Fire column: 8 neighbour offsets, twice (the same bytes as WHIRLPOOL_MOVES).
   */
  FIRE_NEAR(0x8B4, SIGNED_WORD, 16),

  /**
   * Fire column: dx, dy per direction, 8 directions twice.
   */
  FIRE_VELOCITY(0x8D4, SIGNED_WORD, 16, 2),

  /**
   * The next crack of an earthquake, by direction.
   */
  QUAKE_NEXT(0x914, SIGNED_BYTE, 16, 8),

  /**
   * Healing of the cracks.
   */
  QUAKE_HEAL(0x994, BYTE, 64),

  /**
   * Cells of a whirlpool (packed offsets of a 2 x 2 block).
   */
  WHIRLPOOL_CELLS(0x9AD, WORD, END_MARKED),

  /**
   * Corners of a whirlpool (4 corner offsets per block cell, then more).
   */
  WHIRLPOOL_CORNERS(0x9B7, WORD, 40),

  /**
   * Where a whirlwind drops what it carries.
   */
  WHIRLWIND_DROP(0x9D7, WORD, 8),

  /**
   * Number of lightning spots.
   */
  BOLT_COUNT(0x9E7, WORD),

  /**
   * Lightning spots (x, y).
   */
  BOLT_SPOTS(0x9E9, SIGNED_BYTE, 16, 2),

  /**
   * The point mark: offsets x, y of the four corners of a cell, by the low nibble of its tile.
   */
  CORNER_MARKS(0xE0D, SIGNED_WORD, 16, 8),

  /**
   * Shapes of wall pieces (shape, tile in the low byte).
   */
  WALL_SHAPES(0xFA9, WORD, 16, 2),

  /**
   * Neighbours of a wall piece.
   */
  WALL_NEIGHBOURS(0xFE9, WORD, 4),

  /**
   * Discount of the effect costs by experience.
   */
  EFFECT_DISCOUNT(0xFF3, BYTE, 8),

  /**
   * Effect slot x 2 of each command (-1: none), by command; the original indexes it with the command x 2.
   */
  COMMAND_SLOT(0x1045, WORD, 41),

  /**
   * Costs of the effect slots (36 slots and what follows).
   */
  EFFECT_COST(0x1097, WORD, 40),

  /**
   * Computer deity: ticks between levelling land.
   */
  AI_LEVEL_EVERY(0x10E1, SIGNED_WORD),

  /**
   * Computer deity: the ring of cell offsets it searches.
   */
  AI_RING(0x10E3, WORD, END_MARKED),

  /**
   * Computer deity: ticks between attacks.
   */
  AI_KNOCK_EVERY(0x116B, SIGNED_WORD),

  /**
   * Computer deity: byte offset into THRESHOLD for attacks.
   */
  AI_KNOCK_INDEX(0x116D, SIGNED_WORD),

  /**
   * Computer deity: the same in the magnet mode (added).
   */
  AI_KNOCK_INDEX_MAGNET(0x116F, SIGNED_WORD),

  /**
   * Computer deity: directions to look for water.
   */
  AI_WATER_DIRECTIONS(0x1171, WORD, 4),

  /**
   * First detour direction x 4 by the step: dx + 1, dy + 1.
   */
  DETOUR_START(0x1179, BYTE, 3, 3),

  /**
   * Detour steps (dx, dy) around an obstacle.
   */
  DETOUR_RING(0x1183, SIGNED_WORD, 16, 2),

  /**
   * Opposite road directions (4 bytes).
   */
  ROAD_OPPOSITE(0x1227, BYTE, 4),

  /**
   * Neighbours of a road piece.
   */
  ROAD_NEIGHBOURS(0x122B, WORD, 4),

  /**
   * Road tiles (16 bytes).
   */
  ROAD_TILE(0x1233, BYTE, 16),

  /**
   * Road tiles after a change (16 bytes).
   */
  ROAD_RETILE(0x1243, BYTE, 16),

  /**
   * Road masks (20 bytes).
   */
  ROAD_MASK(0x1253, BYTE, 20),

  /**
   * Road slopes (8 bytes).
   */
  ROAD_SLOPES(0x1267, BYTE, 8),

  /**
   * Road tiles on slopes (4 bytes).
   */
  ROAD_SLOPE_TILES(0x126B, BYTE, 4),

  /**
   * Clouds of a storm.
   */
  STORM_COUNT(0x126F, WORD),

  /**
   * Base of a storm.
   */
  STORM_BASE(0x1271, WORD),

  /**
   * Chance of a storm cloud.
   */
  STORM_CHANCE(0x1273, WORD),

  /**
   * Duration of a storm.
   */
  STORM_DURATION(0x1275, WORD),

  /**
   * Computer deity: the normal strategies (command, aim); a deity's list gets those whose effect it has.
   */
  AI_STRATEGIES(0x127B, WORD, 24, 2),

  /**
   * Computer deity: the strategies of the leader (command, aim).
   */
  AI_LEADER_STRATEGIES(0x12DB, WORD, 8, 2),

  /**
   * The level record of a custom game (as a record of CONQUEST.DAT).
   */
  CUSTOM_TEMPLATE(0x13F5, BYTE, 250),

  /**
   * Search-list entries - 1 by a walker's range byte (+0x18, even: 0 to 18): 7 / 23 / 47.
   */
  SEARCH_COUNT(0x14EF, WORD, 10),

  /**
   * A walker's search list (packed offsets).
   */
  SEARCH_LIST(0x1515, WORD, 48),

  /**
   * Neighbour offsets (packed).
   */
  NEIGHBOUR_LIST(0x1575, WORD, 16),

  /**
   * Weights of roads (the original also reads each word one byte later).
   */
  ROAD_WEIGHT(0x1595, WORD, 16),

  /**
   * Base life of a whirlpool.
   */
  WHIRLPOOL_BASE(0x15B5, WORD),

  /**
   * Ticks between two moves of a whirlpool.
   */
  WHIRLPOOL_INTERVAL(0x15B7, WORD),

  /**
   * Chance that a whirlwind makes a whirlpool.
   */
  WHIRLWIND_POOL_CHANCE(0x15B9, WORD),

  /**
   * Ticks before the fungus grows.
   */
  FUNGUS_WAIT(0x15BB, WORD),

  /**
   * Speed of the fungus (low byte).
   */
  FUNGUS_SPEED(0x15BD, WORD),

  /**
   * Steps of basalt.
   */
  BASALT_STEP(0x15BF, WORD, 4),

  /**
   * Delay of basalt.
   */
  BASALT_DELAY(0x15C7, WORD),

  /**
   * Base of basalt.
   */
  BASALT_BASE(0x15C9, WORD),

  /**
   * Directions of the fire burst (dx, dy).
   */
  BURST_DIRECTIONS(0x15CB, SIGNED_WORD, 8, 2),

  /**
   * Base of the fire burst.
   */
  BURST_BASE(0x15EB, WORD),

  /**
   * Mana gauges beside the effect icons of the normal layout (01BA:58D0): x, y, colour.
   */
  PANEL_GAUGES(0x15ED, SIGNED_WORD, END_MARKED, 3),

  /**
   * Mana gauges of the 36 effect slots in FULL SCREEN: x, y, colour.
   */
  FULL_SCREEN_GAUGES(0x16C7, SIGNED_WORD, Table.EFFECT_SLOTS, 3),

  /**
   * People a walker with the plague loses per tick.
   */
  PLAGUE_DRAIN(0x17DD, WORD),

  /**
   * Drowning animation of a hero in a whirlpool, by his type (the original indexes it with +0x28, the type x 2).
   */
  HERO_WHIRLPOOL_SEQUENCE(0x17DF, WORD, Table.HERO_TYPES),

  /**
   * Cells the death creature hits.
   */
  DEATH_RING(0x19F0, WORD, END_MARKED),

  /**
   * Computer deity: what counts as many houses.
   */
  AI_MANY_HOUSES(0x19F8, SIGNED_WORD);

  /**
   * Number of settlement sizes (tent to castle and the large houses): one entry per size in MANA to PAY_PERIOD,
   * RELEASE_CELLS, SETTLEMENT_PARTS and HOUSE_BURN_SEQUENCE.
   */
  public static final int SIZES = 19;

  /**
   * Number of tiles.
   */
  public static final int TILES = 256;

  /**
   * Heights 0 to 8 (land 0 to 7, + 1 for a tile above flat land).
   */
  private static final int HEIGHTS = 9;

  /**
   * Farmland counts 0 to 26.
   */
  private static final int FARMLAND_COUNTS = 27;

  /**
   * Walls and outbuildings per settlement size in SETTLEMENT_PARTS.
   */
  private static final int PARTS_PER_SIZE = 8;

  /**
   * Cells of the 7 x 7 square around a settlement.
   */
  private static final int SCAN_CELLS = 7 * 7;

  /**
   * Number of effect slots (6 elements x 6 effects).
   */
  public static final int EFFECT_SLOTS = 36;

  /**
   * Number of hero types.
   */
  static final int HERO_TYPES = 6;

  /**
   * Bytes of DATA\LAND{n}.DAT loaded over the start of the block.
   */
  private static final int LAND_FILE_SIZE = 0x2FA;

  /**
   * Its offset.
   */
  private final int offset;

  private final Unit unit;
  private final int count;
  private final int fields;

  Table(int offset, Unit unit) {
    this(offset, unit, 1, 1);
  }

  Table(int offset, Unit unit, int count) {
    this(offset, unit, count, 1);
  }

  Table(int offset, Unit unit, int count, int fields) {
    this.offset = offset;
    this.unit = unit;
    this.count = count;
    this.fields = fields;
  }

  @Override
  public int getOffset() {
    return offset;
  }

  @Override
  public Unit getUnit() {
    return unit;
  }

  @Override
  public int getCount() {
    return count;
  }

  @Override
  public int getFieldCount() {
    return fields;
  }
}
