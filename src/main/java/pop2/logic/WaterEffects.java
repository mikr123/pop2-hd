package pop2.logic;

import static pop2.logic.Bits.signed16;

import pop2.logic.EffectDetail.Wave;
import pop2.logic.EffectDetail.Whirlpool;

/**
 * The effects with water: whirlpool (command 24) and tidal wave (command 56). Starts them and advances them in every
 * tick.
 */
final class WaterEffects {

  private final EffectContext context;
  private final GameState gameState;
  private final World world;
  private final ProcessTables processTables;
  private final WalkerTables walkerTables;
  private final ObjectTable objects;

  WaterEffects(EffectContext context) {
    this.context = context;
    gameState = context.getGameState();
    world = context.getWorld();
    processTables = context.getProcessTables();
    walkerTables = context.getWalkerTables();
    objects = context.getObjects();
  }

  boolean castWhirlpool(int owner, int x, int y) {
    for (final int value : processTables.getWhirlpoolCells()) { // all four cells must be open water
      final int cell = Position.cellAtOffset(x, y, value);
      if (cell < 0 || context.getTileAt(cell) != Tile.WATER) {
        return false;
      }
    }
    final int slot = context.findFreeSlot();
    if (slot < 0) {
      return false;
    }
    final Effect effect = context.getEffectInSlot(slot);
    effect.setOwner(owner);
    effect.setCellX(x);
    effect.setFineX(0);
    effect.setCellY(y);
    effect.setFineY(0);
    effect.setKind(ObjectKind.WHIRLPOOL);
    effect.start(ProcessType.WHIRLPOOL, new Whirlpool(processTables.getWhirlpoolInterval()));
    final int strength =
        processTables.getWhirlpoolBase() + (owner <= 2 ? gameState.getPlayer(owner).getExperience(Element.WATER) : 0);
    effect.setStrength(strength);
    effect.setTimer(processTables.getWhirlpoolInterval());
    effect.setAnimation(Tile.WHIRLPOOL_BEFORE); // (the whirlpool's "animation" is the tile before its first phase)
    for (int index = 0; index < processTables.getWhirlpoolCells().length; index++) {
      final int cell = Position.cellAtOffset(x, y, processTables.getWhirlpoolCells()[index]);
      if (cell >= 0 && TileFlag.WATER.isIn(processTables.getTileClass()[context.getTileAt(cell)])) {
        context.setTile(cell, Tile.WHIRLPOOL + index);
      }
    }
    return true;
  }

  void moveWhirlpool(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    if (context.isInCloseUp(effect.getCellX(), effect.getCellY())) {
      Sound.request(Sound.WHIRLPOOL);
    }
    final int oldStep = effect.getAnimation();
    int newStep = oldStep + 4;
    if (newStep >= Tile.WHIRLPOOL_LAST) {
      newStep = Tile.WHIRLPOOL_BEFORE;
    }
    effect.setAnimation(newStep);
    int x = effect.getCellX();
    int y = effect.getCellY();
    for (int index = 0; index < processTables.getWhirlpoolCells().length; index++) { // take the old frame away
      final int cell = Position.cellAtOffset(x, y, processTables.getWhirlpoolCells()[index]);
      if (cell >= 0 && context.getTileAt(cell) == Bits.unsignedByte(oldStep + 1 + index)) {
        context.setTile(cell, 0);
      }
    }
    if (effect.decrementStrength() <= 0) {
      effect.setOwner(0);
      return;
    }
    if (effect.decrementTimer() <= 0) {
      effect.setTimer(effect.getDetail(Whirlpool.class).interval());
      final int move = processTables.getWhirlpoolMoves()[Position.chooseNeighbour(context.nextRandom("8FE6"))];
      final int packedPosition = Position.addOffset(x, y, move);
      // the "no lava" test forgets to scale the packed position to the
      // 4-byte cells (bug list point 52)
      final int lookOffset = Fixes.isActive(52) ? 4 * Position.getCell(packedPosition) : packedPosition;
      if (!Position.isOffMap(packedPosition)
          && context.getGameState().getByte(LandMap.START + 1 + lookOffset) != Tile.LAVA_ROCK) {
        effect.setCellX(Position.getColumn(packedPosition));
        effect.setCellY(Position.getRow(packedPosition));
        effect.setFineY(0);
      }
    }
    x = effect.getCellX();
    y = effect.getCellY();
    for (int index = 0; index < processTables.getWhirlpoolCells().length; index++) { // draw the new frame, swallow land
      final int cell = Position.cellAtOffset(x, y, processTables.getWhirlpoolCells()[index]);
      if (cell < 0) {
        continue;
      }
      final int frame = Bits.unsignedByte(newStep + 1 + index);
      if (TileFlag.WATER.isIn(processTables.getTileClass()[context.getTileAt(cell)])) {
        context.setTile(cell, frame);
        continue;
      }
      int count = 0;
      int step = 4 * index;
      while (count < 4) { // its 4 corner points go down
        final int packedPosition = Position.cellAtOffset(x, y, processTables.getWhirlpoolCorners()[step]);
        step++;
        if (packedPosition < 0) {
          continue; // (the original then reads further entries)
        }
        world.lowerPoint(packedPosition % 64, packedPosition / 64);
        count++;
      }
      if (TileFlag.WATER.isIn(processTables.getTileClass()[context.getTileAt(cell)])) {
        context.setTile(cell, frame);
      }
    }
  }

  /**
   * Command 56: on each of the 4 neighbor cells that is water a wave starts. Always paid.
   */
  boolean castTidalWave(int owner, int x, int y) {
    for (int index = 0; index < processTables.getWaveStarts().length; index++) {
      final int packedPosition = Position.addOffset(x, y, processTables.getWaveStarts()[index]);
      if (Position.isOffMap(packedPosition)
          || !TileFlag.WATER.isIn(processTables.getTileClass()[context.getTileAt(Position.getCell(packedPosition))])) {
        continue;
      }
      final int slot = context.findFreeSlot();
      if (slot < 0) {
        return true;
      }
      final Effect effect = context.getEffectInSlot(slot);
      effect.setOwner(owner);
      effect.setCellX(Position.getColumn(packedPosition));
      effect.setCellY(Position.getRow(packedPosition));
      effect.setFineX(0);
      effect.setFineY(0);
      effect.setKind(ObjectKind.TIDAL_WAVE);
      effect.setAnimation(processTables.getWaveAnimations()[index]);
      effect.start(ProcessType.WAVE, new Wave(Direction.of(index)));
      effect.setStrength(processTables.getWaveLife());
      final int speed =
          processTables.getWaveSpeed() + context.getExperience(owner, Element.WATER) / 16; // water experience
      final int dx = processTables.getWaveDirections()[2 * index];
      final int dy = processTables.getWaveDirections()[2 * index + 1];
      if (Bits.signed8(dx) < 0) {
        effect.setFineX(dx);
      }
      effect.setVelocityX(signed16(dx) * speed);
      if (Bits.signed8(dy) < 0) {
        effect.setFineY(dy);
      }
      effect.setVelocityY(signed16(dy) * speed);
      context.link(effect, Position.getCell(packedPosition));
    }
    return true;
  }

  /**
   * The wave runs on; land ahead stops it, the cell beside it is lowered. While it stays in its cell it copies itself
   * onto water to both sides (bug list point 20).
   */
  void moveWave(int slot) {
    final Effect effect = context.getEffectInSlot(slot);
    walkerTables.stepAnimation(effect, true);
    final int nextX = Bits.unsignedWord(effect.getExactX() + effect.getVelocityX());
    final int nextY = Bits.unsignedWord(effect.getExactY() + effect.getVelocityY());
    if (Position.isFineWordOffMap(nextX) || Position.isFineWordOffMap(nextY)) {
      context.releaseRecord(effect);
      return;
    }
    final boolean moved = context.moveRecord(effect, nextX, nextY);
    final Wave wave = effect.getDetail(Wave.class);
    final int direction = wave.direction().getIndex();
    final int here = Position.pack(effect.getCellX(), effect.getCellY());
    final int frontA = Bits.unsignedWord(processTables.getWaveDirections()[2 * direction] + here);
    if (!Position.isOffMap(frontA)) {
      final int cell = Position.getCell(frontA);
      if (context.getTileAt(cell) == Tile.LAVA_ROCK || context.cellAt(cell).getLevel() != 0) {
        context.releaseRecord(effect);
        return;
      }
    }
    final int frontB = Bits.unsignedWord(processTables.getWaveDirections()[2 * direction + 1] + here);
    if (!Position.isOffMap(frontB)) {
      int cell = Position.getCell(frontB);
      if (!TileFlag.WATER.isIn(processTables.getTileClass()[context.getTileAt(cell)])) {
        world.lowerPoint(Position.getColumn(frontB), Position.getRow(frontB));
        // (the original then tests the wave's own cell: the register it
        // reads still holds the wave's position)
        cell = Position.getCell(here);
        if (!TileFlag.WATER.isIn(processTables.getTileClass()[context.getTileAt(cell)])) {
          world.lowerPoint(Position.getColumn(here), Position.getRow(here));
        }
      }
    }
    if (moved) {
      return;
    }
    for (int side = 2 * direction; side < 2 * direction + 2 && side < processTables.getWaveSides().length; side++) {
      final int packedPosition = Bits.unsignedWord(processTables.getWaveSides()[side] + here);
      if (Position.isOffMap(packedPosition)) {
        continue;
      }
      final int cell = Position.getCell(packedPosition);
      if (!TileFlag.WATER.isIn(processTables.getTileClass()[context.getTileAt(cell)])) {
        continue;
      }
      if (objects.isKindOnCell(cell, ObjectKind.TIDAL_WAVE)) {
        continue;
      }
      final int newSlot = context.findFreeSlot();
      if (newSlot < 0) {
        continue;
      }
      final Effect copy = context.getEffectInSlot(newSlot);
      final int nextStep = effect.getAnimation() + 4;
      final int value = context.getSequenceWord(nextStep);
      copy.setAnimation(value < 0 ? nextStep + value : nextStep);
      copy.setOwner(effect.getOwner());
      copy.setKind(effect.getKind());
      copy.setCellX(Position.getColumn(packedPosition));
      copy.setCellY(Position.getRow(packedPosition));
      copy.setFineX(effect.getFineX());
      copy.setFineY(effect.getFineY());
      copy.start(effect.getType(), wave);
      copy.setVelocityX(effect.getVelocityX());
      copy.setVelocityY(effect.getVelocityY());
      copy.setStrength(effect.getStrength());
      context.link(copy, cell);
      if (newSlot > slot) {
        copy.setType(ProcessType.WAVE_NEXT_TICK); // (processed later this tick: wait one)
      }
    }
  }
}
