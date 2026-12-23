package pop2.logic;

import static pop2.logic.ExeTable.Unit.BYTE;
import static pop2.logic.ExeTable.Unit.SIGNED_BYTE;
import static pop2.logic.ExeTable.Unit.SIGNED_WORD;
import static pop2.logic.ExeTable.Unit.WORD;

/**
 * Values and tables the game logic reads from the code segment 01BA of POP2.EXE (immediates and tables between the
 * code), as offsets in that segment; read with GameTables.value, entry, entries and records.
 */
public enum CodeTable implements ExeTable {

  /**
   * The death creature's ring offsets read from the code segment after the first victim (bug list point 49).
   */
  DEATH_RING_BUG(0x19F0, WORD, END_MARKED),

  /**
   * The level builder's random walks: x range, x start, y range, y start.
   */
  LANDSCAPE_WALKS(0x2A9E, WORD, END_MARKED, 4),

  /**
   * Speed on roads.
   */
  ROAD_SPEED(0x2ACE, WORD),

  /**
   * Computer deity: ticks between changes of the behaviour.
   */
  AI_MODE_EVERY(0x2AD2, WORD),

  /**
   * Walkers whirled up (state 0x14): sequence by deity 1 / everybody else and graphics class.
   */
  WHIRLED_SEQUENCES(0x2AD6, WORD, 2, 8),

  /**
   * Walkers that lost a fight (state 0x18), as WHIRLED_SEQUENCES.
   */
  FIGHT_LOST_SEQUENCES(0x2AF6, WORD, 2, 8),

  /**
   * Walkers that won a fight (state 0x42), as WHIRLED_SEQUENCES.
   */
  FIGHT_WON_SEQUENCES(0x2B16, WORD, 2, 8),

  /**
   * Walkers a whirlwind dropped (state 0x1A), as WHIRLED_SEQUENCES.
   */
  DROPPED_SEQUENCES(0x2B36, WORD, 2, 8),

  /**
   * Walkers recovering (state 0x22), as WHIRLED_SEQUENCES.
   */
  RECOVER_SEQUENCES(0x2B56, WORD, 2, 8),

  /**
   * Walkers dying without people (state 0x2C), as WHIRLED_SEQUENCES.
   */
  STARVED_SEQUENCES(0x2B76, WORD, 2, 8),

  /**
   * Walkers in a whirlpool (state 0x2E), as WHIRLED_SEQUENCES.
   */
  WHIRLPOOL_SEQUENCES(0x2B96, WORD, 2, 8),

  /**
   * Walkers sinking in a swamp or the fungus (state 0x38), as WHIRLED_SEQUENCES.
   */
  SWAMP_SEQUENCES(0x2BB6, WORD, 2, 8),

  /**
   * Walkers falling into an earthquake crack (state 0x32), as WHIRLED_SEQUENCES.
   */
  CRACK_SEQUENCES(0x2BD6, WORD, 2, 8),

  /**
   * Waiting walkers (state 0x0A), as WHIRLED_SEQUENCES.
   */
  WAIT_SEQUENCES(0x2BF6, WORD, 2, 8),

  /**
   * Drowning walkers (state 0x16), as WHIRLED_SEQUENCES.
   */
  DROWN_SEQUENCES(0x2C16, WORD, 2, 8),

  /**
   * Graphic classes of the heroes, by type.
   */
  HERO_CLASS(0x2C56, WORD, Table.HERO_TYPES),

  /**
   * Waiting animation of a hero, by his type x 2 (+0x28).
   */
  HERO_WAIT_SEQUENCE(0x2C62, WORD, Table.HERO_TYPES),

  /**
   * Animation of a hero in lava, by his type x 2 (+0x28; 0: none).
   */
  HERO_LAVA_SEQUENCE(0x2C6E, WORD, Table.HERO_TYPES),

  /**
   * Death animation of a hero, also burning, by his type x 2 (+0x28; 0: none).
   */
  HERO_DEATH_SEQUENCE(0x2C7A, WORD, Table.HERO_TYPES),

  /**
   * Recovering animation of a hero, by his type x 2 (+0x28).
   */
  HERO_RECOVER_SEQUENCE(0x2C86, WORD, Table.HERO_TYPES),

  /**
   * Animation of a hero in a swamp, by his type x 2 (+0x28; 0: none).
   */
  HERO_SWAMP_SEQUENCE(0x2C92, WORD, Table.HERO_TYPES),

  /**
   * Animation of a hero in the fungus (tiles 0x92 - 0x96), by his type x 2 (+0x28; 0: none).
   */
  HERO_FUNGUS_SEQUENCE(0x2C9E, WORD, Table.HERO_TYPES),

  /**
   * Animation of a hero in an earthquake crack, by his type x 2 (+0x28; 0: none).
   */
  HERO_CRACK_SEQUENCE(0x2CAA, WORD, Table.HERO_TYPES),

  /**
   * Animation of a hero drowning in water, by his type x 2 (+0x28; 0: none).
   */
  HERO_DROWN_SEQUENCE(0x2CB6, WORD, Table.HERO_TYPES),

  /**
   * Animation of a hero in a whirlwind, by his type x 2 (+0x28).
   */
  HERO_WHIRLWIND_SEQUENCE(0x2CC2, WORD, Table.HERO_TYPES),

  /**
   * Animation of a hero in a baptismal font, by his type x 2 (+0x28; 0: none).
   */
  HERO_FONT_SEQUENCE(0x2CCE, WORD, Table.HERO_TYPES),

  /**
   * Colours of the dots on the overview map, by owner and kind + odd tick (negative: no dot).
   */
  MAP_DOT_COLOURS(0x2CD6, SIGNED_WORD, 3, 8),

  /**
   * Animation of a hero struck by lightning, by his type x 2 (+0x28).
   */
  HERO_STRUCK_SEQUENCE(0x2CDA, WORD, Table.HERO_TYPES),

  /**
   * Ticks walkers wait at the papal magnet.
   */
  MAGNET_WAIT(0x2D36, WORD),

  /**
   * Animations of a burning house, by size.
   */
  HOUSE_BURN_SEQUENCE(0x2D84, WORD, Table.SIZES),

  /**
   * Weapon symbol in the Colosseum by the weapons byte (+0x19; sequence - 0x140).
   */
  WEAPON_SEQUENCE(0x2DAA, WORD, 19),

  /**
   * Divisor of a fight.
   */
  FIGHT_DIVISOR(0x2DD0, WORD),

  /**
   * The four neighbour offsets.
   */
  NEIGHBOURS(0x2DD2, WORD, END_MARKED),

  /**
   * EMSICONS picture x 6 of each effect slot.
   */
  ICON_OF_SLOT(0x2DDC, WORD, Table.EFFECT_SLOTS),

  /**
   * Flag poles of the Colosseum: x, y.
   */
  FLAG_POLES(0x2E50, WORD, 8, 2),

  /**
   * Base of the fire column (also of the whirlwind).
   */
  FIRE_BASE(0x2E80, WORD),

  /**
   * Speed of the fire column.
   */
  FIRE_SPEED(0x2E82, WORD),

  /**
   * Speed of the whirlwind (low byte).
   */
  WHIRLWIND_SPEED(0x2E86, WORD),

  /**
   * In a lava crater a walker loses population >> n + n people per tick.
   */
  LAVA_LOSS(0x2E88, WORD),

  /**
   * Life of the thunder cloud.
   */
  CLOUD_LIFE(0x2E8A, WORD),

  /**
   * Shift of a lightning strike.
   */
  STRIKE_SHIFT(0x2E8C, WORD),

  /**
   * City wall: low word of the population below which a walker bounces off (+ 128 x earth experience).
   */
  WALL_HOLD(0x2E8E, WORD),

  /**
   * City wall: low word of the population above which a walker breaks it.
   */
  WALL_BREACH(0x2E92, WORD),

  /**
   * City wall: high word of both limits.
   */
  WALL_LIMITS_HIGH(0x2E94, WORD),

  /**
   * Animation of the rubble of a broken wall piece, by its byte +1.
   */
  WALL_RUBBLE_SEQUENCE(0x2E96, WORD, 4),

  /**
   * Base of volcanic bombs.
   */
  BOMB_BASE(0x2EA0, WORD),

  /**
   * Base of the earthquake.
   */
  QUAKE_BASE(0x2EA2, WORD),

  /**
   * Ticks between two cracks of the earthquake.
   */
  QUAKE_INTERVAL(0x2EA4, WORD),

  /**
   * Reload of the earthquake.
   */
  QUAKE_RELOAD(0x2EA6, BYTE),

  /**
   * Ticks until the cracks heal.
   */
  QUAKE_HEAL_TICKS(0x2EA8, WORD),

  /**
   * Life of the wind.
   */
  WIND_LIFE(0x2EAA, WORD),

  /**
   * Speed of the wind (low byte).
   */
  WIND_SPEED(0x2EAC, WORD),

  /**
   * Ticks a ruin stays.
   */
  RUIN_TICKS(0x2EAE, WORD),

  /**
   * Spots of the fire column.
   */
  FIRE_SPOTS(0x2EB0, WORD, 9),

  /**
   * Directions of the earthquake (4 bytes).
   */
  QUAKE_DIRECTIONS(0x4EEA, BYTE, 4),

  /**
   * Effect slot x 2 the fire burst (command 126) is billed as.
   */
  BURST_SLOT(0x4FE9, WORD),

  /**
   * Sweep of the wind by the command direction.
   */
  WIND_DIRECTIONS(0x50D4, BYTE, 4),

  /**
   * Element of each effect slot.
   */
  EFFECT_GROUP(0x549A, BYTE, 40),

  /**
   * The tile the neutral cracker leaves on flat land.
   */
  CRACKER_TILE(0x79FA, BYTE),

  /**
   * Animation of a ruin.
   */
  RUIN_ANIMATION(0x7B1D, WORD),

  /**
   * Jump table of the creation branches of the neutral creatures, by kind (even: 0 to 12).
   */
  NEUTRAL_TEMPLATES(0x8967, WORD, 7),

  /**
   * A neutral creature of kind 4 below this row moves into a free record.
   */
  NEUTRAL_HOUSE_ROW(0x89C5, BYTE),

  /**
   * Its animation then.
   */
  NEUTRAL_HOUSE_SEQUENCE(0x89F6, WORD),

  /**
   * What the wind keeps: x, y per sweep.
   */
  WIND_KEEP(0xAF9F, BYTE, 4, 2),

  /**
   * Speed lava is pushed with.
   */
  LAVA_PUSH_SPEED(0xB8BD, WORD),

  /**
   * Pushes of lava (dx, dy).
   */
  LAVA_PUSH(0xB8BF, SIGNED_WORD, 4, 2),

  /**
   * Start points of lava (x, y).
   */
  LAVA_STARTS(0xB8CF, WORD, 8, 2),

  /**
   * Cracks of the volcano crater: offset, slope nibble (low byte), new tile (low byte).
   */
  CRATER_CRACKS(0xB8EF, WORD, END_MARKED, 3),

  /**
   * Number of lava streams.
   */
  LAVA_COUNT(0xB921, WORD),

  /**
   * Animations of lava.
   */
  LAVA_ANIMATION(0xB923, SIGNED_WORD, 16),

  /**
   * Lava on flat land.
   */
  LAVA_FLAT(0xB943, WORD, 4),

  /**
   * Columns of an eruption - 1.
   */
  ERUPT_COLUMNS(0xB94B, WORD),

  /**
   * Delay of lava.
   */
  LAVA_DELAY(0xB94D, WORD),

  /**
   * Lava ahead.
   */
  LAVA_AHEAD(0xB94F, WORD, 4),

  /**
   * Lava behind.
   */
  LAVA_BEHIND(0xB957, WORD, 4),

  /**
   * Growth stages of the volcano: radius, centre change 1, centre change 2, unused.
   */
  VOLCANO_STAGES(0xB95F, SIGNED_BYTE, 9, 4),

  /**
   * The vents of the volcano: the cell (dx, dy) and where its bombs start (dx, dy).
   */
  VOLCANO_VENTS(0xB983, SIGNED_BYTE, 4, 4),

  /**
   * Jump table of the process handlers, by process state (the state is the byte offset, an even number).
   */
  PROCESS_HANDLERS(0xB9BE, WORD, 36),

  /**
   * Address of the handler that ends a fire (in PROCESS_HANDLERS: the Armageddon states).
   */
  FIRE_END_HANDLER(0xBA06, WORD),

  /**
   * How often Adonis with more than 20 people splits.
   */
  ADONIS_SPLITS(0xC621, WORD),

  /**
   * Computer deity: behaviours.
   */
  AI_MODES(0xEAFA, BYTE, 4);

  /**
   * Its offset.
   */
  private final int offset;

  private final Unit unit;
  private final int count;
  private final int fields;

  CodeTable(int offset, Unit unit) {
    this(offset, unit, 1, 1);
  }

  CodeTable(int offset, Unit unit, int count) {
    this(offset, unit, count, 1);
  }

  CodeTable(int offset, Unit unit, int count, int fields) {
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
