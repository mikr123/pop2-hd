package pop2.logic;

import pop2.logic.EffectDetail.Crack;

/**
 * The earthquake (command 40): cracks that spread across the land, hold and heal again (process types QUAKE_SPREAD,
 * QUAKE_HOLD, QUAKE_HEAL).
 */
final class Earthquake {

  /**
   * The number of earthquake crack tiles (0xAC - 0xC3).
   */
  private static final int CRACK_TILES = 24;

  private final EffectContext context;
  private final GameState gameState;
  private final World world;
  private final ProcessTables processTables;

  Earthquake(EffectContext context) {
    this.context = context;
    gameState = context.getGameState();
    world = context.getWorld();
    processTables = context.getProcessTables();
  }

  /**
   * Command 40; returns the slot used like the original's register (0 also when rejected).
   */
  int castEarthquake(int owner, int commandX, int y) {
    final int direction = processTables.getQuakeDirections()[CommandTarget.getDirection(commandX)];
    int strength = processTables.getQuakeBase();
    if (owner <= 2) {
      strength += gameState.getPlayer(owner).getExperience(Element.EARTH); // earth experience
    }
    final Integer crack = createCrack(CommandTarget.getColumn(commandX), y, owner, direction, strength);
    return crack == null ? 0 : crack;
  }

  /**
   * Returns the slot used (the number of slots: none free), null when rejected (off the map).
   */
  private Integer createCrack(int x, int y, int owner, int direction, int strength) {
    if (x > Position.MAP_CELLS || y > Position.MAP_CELLS) {
      return null; // rejected (the caller's own entry is reported)
    }
    final int found = context.findFreeSlot();
    if (found < 0) {
      return gameState.getEffects().getCount();
    }
    final Effect crack = context.getEffectInSlot(found);
    crack.setOwner(owner);
    crack.setCellX(x);
    crack.setFineX(0);
    crack.setCellY(y);
    crack.setFineY(0);
    crack.start(ProcessType.QUAKE_SPREAD, new Crack(direction, processTables.getQuakeReload()));
    crack.setCrackTile(direction / 2);
    crack.setTimer(processTables.getQuakeInterval());
    crack.setStrength(strength);
    final CrackStep step = stepCrack(found);
    if (step.outcome() == CrackOutcome.CRACKED) {
      context.countLandChange();
      context.setTile(step.cell(), Tile.CRACK + direction / 2);
    }
    return found;
  }

  /**
   * What happened when a crack worked on a cell; decides whether the crack goes on.
   */
  private enum CrackOutcome {

    /**
     * The cell is (or now shows) a crack.
     */
    CRACKED,
    /**
     * The cell is at sea level: the crack ends.
     */
    AT_SEA_LEVEL,
    /**
     * The cell is one step above the sea: not lowered.
     */
    ONE_ABOVE_SEA,
    /**
     * The corner was lowered.
     */
    LOWERED
  }

  /**
   * The result of one step of a crack: what happened, and on which cell.
   */
  private record CrackStep(CrackOutcome outcome, int cell) {
  }

  /**
   * One step of a crack on its cell.
   */
  private CrackStep stepCrack(int slot) {
    final Effect crack = context.getEffectInSlot(slot);
    final int x = crack.getCellX();
    final int y = crack.getCellY();
    final int cell = EffectContext.getWrappedCell(x, y);
    final int tile = context.getTileAt(cell);
    if (tile >= Tile.CRACK && tile < Tile.CRACK + CRACK_TILES) {
      return new CrackStep(CrackOutcome.CRACKED, cell);
    }
    final int flags = processTables.getTileFlags()[tile];
    if (TileShape.isRaisedFlat(flags)) {
      context.setTile(cell, crack.getCrackTile() + Tile.CRACK);
      return new CrackStep(CrackOutcome.CRACKED, cell);
    }
    final int level = context.cellAt(cell).getLevel() + TileShape.getOwnCornerRaise(flags);
    if (level == 0) {
      crack.setOwner(0);
      return new CrackStep(CrackOutcome.AT_SEA_LEVEL, cell);
    }
    if (level == 1) {
      return new CrackStep(CrackOutcome.ONE_ABOVE_SEA, cell);
    }
    world.lowerPoint(x, y);
    return new CrackStep(CrackOutcome.LOWERED, cell);
  }

  void spreadQuake(int slot) {
    final Effect crack = context.getEffectInSlot(slot);
    if (crack.decrementStrength() <= 0) {
      crack.setStrength(processTables.getQuakeHealTicks());
      crack.setType(ProcessType.QUAKE_HEAL);
      healCell(slot);
      return;
    }
    if (crack.decrementTimer() > 0) {
      return;
    }
    crack.setTimer(crack.getDetail(Crack.class).interval());
    final CrackOutcome outcome = stepCrack(slot).outcome();
    if (outcome != CrackOutcome.CRACKED && outcome != CrackOutcome.ONE_ABOVE_SEA) {
      return;
    }
    crack.setType(ProcessType.QUAKE_HOLD);
    final int[] row = processTables.getQuakeNext()[crack.getDetail(Crack.class).direction() % 16];
    final int newDirection = Bits.unsignedByte(row[context.nextRandom("958C") % 6]);
    final int nextX = Bits.unsignedByte(crack.getCellX() + row[6]);
    final int nextY = Bits.unsignedByte(crack.getCellY() + row[7]);
    final Integer newSlot = createCrack(nextX, nextY, crack.getOwner(), newDirection, crack.getStrength());
    final int slotUsed = newSlot == null ? slot : newSlot; // quirk: a rejected spawn extends the parent
    if (slotUsed == gameState.getEffects().getCount()) {
      // no slot was free: the original writes behind the effects and hits the animation of deity 1's magnet
      final GameObject magnet = gameState.getMagnets().get(1);
      magnet.setAnimation(magnet.getAnimation() + 1);
    } else if (slotUsed >= slot) { // processed later this tick: one tick extra
      final Effect extended = context.getEffectInSlot(slotUsed);
      extended.setStrength(extended.getStrength() + 1);
    }
  }

  void holdQuake(int slot) {
    final Effect crack = context.getEffectInSlot(slot);
    if (context.isInCloseUp(crack.getCellX(), crack.getCellY())) {
      Sound.request(Sound.QUAKE);
    }
    if (crack.decrementStrength() <= 0) {
      crack.setStrength(processTables.getQuakeHealTicks());
      crack.setType(ProcessType.QUAKE_HEAL);
      healCell(slot);
      return;
    }
    stepCrack(slot);
  }

  void healCell(int slot) {
    final Effect crack = context.getEffectInSlot(slot);
    if (context.isInCloseUp(crack.getCellX(), crack.getCellY())) {
      Sound.request(Sound.QUAKE_HEAL);
    }
    if (crack.decrementStrength() <= 0) {
      crack.setOwner(0);
      return;
    }
    if (crack.decrementTimer() > 0) {
      return;
    }
    crack.setTimer(crack.getDetail(Crack.class).interval());
    final CrackStep step = stepCrack(slot);
    if (step.outcome() != CrackOutcome.CRACKED) {
      return;
    }
    final int value = processTables.getQuakeHeal()[crack.getCrackTile() % 64];
    if (value != crack.getCrackTile()) {
      crack.setCrackTile(value);
      context.countLandChange();
      context.setTile(step.cell(), Tile.CRACK + value);
    }
  }
}
