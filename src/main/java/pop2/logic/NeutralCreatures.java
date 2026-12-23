package pop2.logic;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * The neutral creatures: object kind NEUTRAL, owner 3, state NEUTRAL. Six types ({@link NeutralType}) walk in a
 * straight line until they leave the map and change what they pass. They come from the scenario commands 90 - 100, from
 * MAGGIE, and from crowding: a walker that moves into object slot 200 or 280. Their start values are read from the
 * original's creation routine in POP2.EXE.
 */
public final class NeutralCreatures implements NeutralActions {

  /**
   * A walker in one of these places of the list of figures shows that it is crowded.
   */
  private static final int CROWDED_PLACE_1 = 200;

  private static final int CROWDED_PLACE_2 = 280;

  /**
   * The owner of the creatures and of the effects they cause.
   */
  private static final int NEUTRAL_OWNER = 3;

  /**
   * (01BA:6F79) After a creature appeared from crowding, the next one waits at least this many ticks.
   */
  private static final int CROWDING_INTERVAL = 100;

  /**
   * The x86 instructions read from the original's creation routine: mov word / byte with a 16-bit displacement.
   */
  private static final int MOV_WORD = 0xC7;

  private static final int MOV_BYTE = 0xC6;

  private static final int MOD_RM_DISP16 = 0x85;

  /**
   * A creature causes its effect in one of so many ticks.
   */
  private static final int EFFECT_CHANCE = 32;

  /**
   * Which value of the template an instruction of the original writes: the place in its record of a figure.
   */
  private static final int FINE_X_PLACE = 7;

  private static final int FINE_Y_PLACE = 9;
  private static final int ANIMATION_PLACE = 10;
  private static final int VELOCITY_X_PLACE = 14;
  private static final int VELOCITY_Y_PLACE = 16;
  private static final int SPEED_PLACE = 18;

  private final GameTables gameTables;
  private final WalkerTables walkerTables;
  private final GameState gameState;
  private final ObjectTable objects;
  private final GameRandom gameRandom;

  /**
   * What a new creature of a type starts with: its picture, its place in the cell and how it moves.
   */
  private record Template(int animation, int fineX, int fineY, int velocityX, int velocityY, int speed) {
  }

  /**
   * The templates by type (read on first use).
   */
  private final Map<NeutralType, Template> templates = new EnumMap<>(NeutralType.class);

  /**
   * The land (the digger lowers it) and the effects (whirlwinds, trees, fire columns); null until connected.
   */
  private World world;

  private Processes processes;

  /**
   * Dying.
   */
  private Mortality mortality;

  NeutralCreatures(
      GameTables gameTables,
      WalkerTables walkerTables,
      GameState gameState,
      ObjectTable objects,
      GameRandom gameRandom) {
    this.gameTables = gameTables;
    this.walkerTables = walkerTables;
    this.gameState = gameState;
    this.objects = objects;
    this.gameRandom = gameRandom;
  }

  /**
   * The roles of the other parts this part uses (they need each other, so they are given after all are built).
   */
  void useActions(Mortality mortalityPart) {
    mortality = mortalityPart;
  }

  void setLandAndEffects(World newWorld, Processes newProcesses) {
    world = newWorld;
    processes = newProcesses;
  }

  private Cell cellAt(int cell) {
    return gameState.getLandMap().getCell(cell);
  }

  /**
   * (01BA:6F79) A walker that moved into object slot 200 or 280 shows that the table is crowded: at most every 100
   * ticks a creature of a random type appears at a random place.
   */
  @Override
  public void appearIfCrowded(Figure walker) {
    if (walker.getSlot() != CROWDED_PLACE_1 && walker.getSlot() != CROWDED_PLACE_2) {
      return;
    }
    final long clock = gameState.getProgress().getTick();
    final long next = gameState.getProgress().getNextNeutralTick();
    final int clockHigh = Bits.signed16(Bits.getHighWord(clock));
    final int nextHigh = Bits.signed16(Bits.getHighWord(next));
    // (compared word by word, both signed -- as the original)
    final boolean due =
        clockHigh != nextHigh ? clockHigh > nextHigh : Bits.signed16((int) clock) >= Bits.signed16((int) next);
    if (due) {
      gameState.getProgress().setNextNeutralTick(clock + CROWDING_INTERVAL);
      final int x = gameRandom.next("6FB6") % Position.MAP_CELLS;
      final int value = gameRandom.next("6FBD");
      create(x, value % Position.MAP_CELLS, NeutralType.of(value % 12 / 2 * 2 + 2)); // (y decides the type too)
    }
  }

  /**
   * The template of a type, read from the instructions of the original's creation routine (jump table at code 0x8967).
   */
  private Template readTemplate(NeutralType type) {
    final byte[] exe = gameTables.getExe();
    final Map<Integer, Integer> values = new HashMap<>();
    int address = gameTables.getCodeBase() + gameTables.getEntryAtOffset(CodeTable.NEUTRAL_TEMPLATES, type.getCode());
    while (true) {
      final int opcode = Bits.unsignedByte(exe[address]);
      final int modRm = Bits.unsignedByte(exe[address + 1]);
      final int place = Bits.wordLittleEndian(exe, address + 2);
      if (opcode == MOV_WORD && modRm == MOD_RM_DISP16) { // mov word [di+place], imm16
        values.put(place, Bits.wordLittleEndian(exe, address + 4));
        address += 6;
      } else if (opcode == MOV_BYTE && modRm == MOD_RM_DISP16) { // mov byte [di+place], imm8
        values.put(place, Bits.unsignedByte(exe[address + 4]));
        address += 5;
      } else {
        break;
      }
    }
    return new Template(
        values.get(ANIMATION_PLACE),
        values.getOrDefault(FINE_X_PLACE, 0),
        values.getOrDefault(FINE_Y_PLACE, 0),
        values.getOrDefault(VELOCITY_X_PLACE, 0),
        values.getOrDefault(VELOCITY_Y_PLACE, 0),
        values.get(SPEED_PLACE));
  }

  /**
   * (01BA:88FC) A creature of this type at cell (x, y); the digger has a second part one cell south. False when the
   * object table is full.
   */
  @Override
  public boolean create(int x, int y, NeutralType type) {
    final Figure creature = objects.findFreeFigure();
    if (creature == null) {
      return false;
    }
    creature.setOwner(NEUTRAL_OWNER);
    creature.setState(ObjectState.NEUTRAL);
    creature.setPeople(0);
    creature.becomeCreature(type);
    creature.setCellX(x);
    creature.setCellY(y);
    final Template template = templates.computeIfAbsent(type, this::readTemplate);
    creature.setAnimation(template.animation());
    creature.setFineX(template.fineX());
    creature.setFineY(template.fineY());
    creature.getWalker().setVelocity(template.velocityX(), template.velocityY());
    creature.getWalker().setSpeed(template.speed());
    objects.link(creature);
    if (type == NeutralType.LOWERS_LAND
        && creature.getSignedCellY() < gameTables.getValue(CodeTable.NEUTRAL_HOUSE_ROW)) {
      final Figure secondPart = gameState.getFigures().findFreeFrom(creature.getSlot());
      if (secondPart != null) {
        secondPart.copyFrom(creature);
        secondPart.setAnimation(gameTables.getValue(CodeTable.NEUTRAL_HOUSE_SEQUENCE));
        secondPart.setCellY(secondPart.getCellY() + 1);
        objects.link(secondPart);
      }
    }
    return true;
  }

  /**
   * State NEUTRAL, every tick: animate, move one step, act by type; off the map the creature is gone.
   */
  void moveCreature(Figure creature) {
    int nextStep = creature.getAnimation() + 4;
    final int entry = walkerTables.getSequenceWord(nextStep);
    if (entry < 0) {
      nextStep += entry;
    }
    creature.setAnimation(Bits.unsignedWord(nextStep));
    final int nextX = creature.getExactX() + creature.getWalker().getSignedVelocityX();
    final int nextY = creature.getExactY() + creature.getWalker().getSignedVelocityY();
    if (Position.isFineOffMap(nextX) || Position.isFineOffMap(nextY)) {
      creature.setOwner(0);
      creature.setPeople(0);
      objects.unlink(creature);
      return;
    }
    objects.moveTo(creature, nextX, nextY);
    final int x = creature.getCellX();
    final int y = creature.getCellY();
    final int cell = y * Position.MAP_CELLS + x;
    final int tileValue = cellAt(cell).getTile();
    switch (creature.getNeutralType()) {
      case CRACKS_LAND -> {
        if (TileShape.isRaisedFlat(walkerTables.getTileFlags()[tileValue])) {
          cellAt(cell).setTile(gameTables.getValue(CodeTable.CRACKER_TILE));
        }
      }
      case LOWERS_LAND -> { // lowers the land (no checks, no costs)
        for (int pointX = x; pointX <= x + 1; pointX++) {
          if (pointX < Position.MAP_CELLS && world != null) {
            final int changed = world.lowerPoint(pointX, y);
            gameState.getProgress().setChangedCorners(changed);
          }
        }
      }
      case RAISES_WHIRLWINDS -> { // now and then a whirlwind
        if (gameRandom.next("7A24") % EFFECT_CHANCE == 0 && processes != null) {
          processes.runCommand(Command.WHIRLWIND, NEUTRAL_OWNER, x, y);
        }
      }
      case PLANTS_TREES -> {
        if (walkerTables.getTileFlags()[tileValue] != 0
            && !objects.isKindOnCell(cell, ObjectKind.TREE)
            && processes != null) {
          processes.runCommand(Command.PLANT_TREE, NEUTRAL_OWNER, x, y);
        }
      }
      case RAISES_FIRE -> { // now and then a fire column
        if (tileValue != Tile.WATER && gameRandom.next("7AA6") % EFFECT_CHANCE == 0 && processes != null) {
          processes.runCommand(Command.FIRE_COLUMN, NEUTRAL_OWNER, x, y);
        }
      }
      case SPREADS_DEATH -> spreadDeath(creature);
      default -> {}
    }
  }

  /**
   * The death creature: every house and walker in a ring of cells (Table.DEATH_RING) dies and becomes a ruin (state
   * NEUTRAL_RUIN); bug list points 36 and 49.
   */
  private void spreadDeath(Figure creature) {
    int position = Position.pack(creature.getCellX(), creature.getCellY());
    final int ruinAnimation = gameTables.getValue(CodeTable.RUIN_ANIMATION);
    boolean killed = false;
    for (int step = 0; ; step++) {
      // (bug list point 49) after the first victim the offsets
      // come from the code segment and are added to the ruin timer
      final int offset =
          killed ? gameTables.getEntry(CodeTable.DEATH_RING_BUG, step) : gameTables.getEntry(Table.DEATH_RING, step);
      if (offset == ExeTable.END_MARK) {
        break;
      }
      final int packedCell = Bits.unsignedWord(position + offset);
      if (Position.isOffMap(packedCell)) {
        continue;
      }
      GameObject other = cellAt(Position.getCell(packedCell)).getFirstObject();
      while (other.isExisting()) {
        if (other instanceof Figure figure
            && (figure.isKind(ObjectKind.SETTLEMENT) || figure.isKind(ObjectKind.WALKER))) {
          mortality.die(figure, true);
          figure.becomeRuinWithOldCounter();
          figure.setState(ObjectState.NEUTRAL_RUIN);
          figure.setAnimation(ruinAnimation);
          if (!Fixes.isActive(49)) {
            killed = true;
            position = gameTables.getValue(CodeTable.RUIN_TICKS);
          }
        }
        other = other.getNextInCell();
      }
    }
  }
}
