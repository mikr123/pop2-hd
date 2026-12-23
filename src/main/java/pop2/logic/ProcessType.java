package pop2.logic;

/**
 * What kind of effect a running effect process is, and thus which method advances it in every tick (byte +0x16 of its
 * record).
 */
enum ProcessType {

  /**
   * A code without a handler.
   */
  UNKNOWN(-1),
  /**
   * A place that has not been used yet.
   */
  NONE(0),
  FIRE_RISE(0x02),
  FIRE_MOVE(0x04),
  FIRE_END(0x06),
  WHIRLWIND_RISE(0x08),
  WHIRLWIND_MOVE(0x0A),
  WHIRLWIND_END(0x0C),
  WHIRLPOOL(0x0E),
  /**
   * A second type the original also hands to the whirlpool.
   */
  WHIRLPOOL_2(0x10),
  FUNGUS_WAIT(0x12),
  FUNGUS(0x14),
  CLOUD(0x16),
  BOLT(0x18),
  CLOUD_FADE(0x1A),
  BOMB_WAIT(0x1C),
  BOMB_FLY(0x1E),
  BOMB_LAND(0x20),
  QUAKE_SPREAD(0x22),
  QUAKE_HOLD(0x24),
  QUAKE_HEAL(0x26),
  /**
   * A wave record that the current tick has already moved: it becomes a WAVE again.
   */
  WAVE_NEXT_TICK(0x28),
  WAVE(0x2A),
  STORM(0x2C),
  STORM_END(0x2E),
  VOLCANO_GROW(0x30),
  VOLCANO_ERUPT(0x32),
  LAVA(0x34),
  BASALT(0x38),
  WIND(0x3C),
  RAY(0x3E),
  RAY_BURN(0x40),
  RAY_END(0x42);

  /**
   * The code in the record.
   */
  private final int code;

  ProcessType(int code) {
    this.code = code;
  }

  /**
   * The type with this code; UNKNOWN for any other.
   */
  static ProcessType of(int code) {
    for (final ProcessType type : values()) {
      if (type.code == code) {
        return type;
      }
    }
    return UNKNOWN;
  }

  int getCode() {
    return code;
  }
}
