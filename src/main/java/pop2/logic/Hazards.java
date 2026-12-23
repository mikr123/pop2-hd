package pop2.logic;

import static pop2.logic.Bits.sign;
import static pop2.logic.StateResult.NEXT;
import static pop2.logic.StateResult.NO;
import static pop2.logic.StateResult.YES;

import java.util.List;
import java.util.Map;

/**
 * The terrain hazards and the plague, checked for every object before its state handler: water drowns, whirlpools
 * swallow, cracks, swamps and fungus kill, baptismal fonts convert, lava craters burn; heroes die with the animation of
 * their type.
 */
final class Hazards {

  /**
   * The owner of the neutral creatures: no hazard touches them.
   */
  private static final int NEUTRAL_OWNER = 3;

  /**
   * (debugging aid of the program) At most this many figures outside the map are noted per tick for the problem report.
   */
  private static final int MAX_OFF_MAP_DEBUG_NOTES = 100;

  private final GameTables gameTables;
  private final WalkerTables walkerTables;
  private final GameState gameState;
  private final ObjectTable objects;

  /**
   * (debugging aids) Figures found outside the map, and object kinds without a hazard rule (both shown by the program).
   */
  private final List<OffMapDebugNote> offMapDebugNotes;

  private final Map<Object, Integer> unhandledDebugCounts;

  /**
   * The papal magnets.
   */
  private MagnetActions magnet;

  /**
   * The settlements: founding a house, giving land back, the tick of a house.
   */
  private SettlementActions settlements;

  /**
   * Dying.
   */
  private Mortality mortality;

  Hazards(
      GameTables gameTables,
      WalkerTables walkerTables,
      GameState gameState,
      ObjectTable objects,
      List<OffMapDebugNote> offMapDebugNotes,
      Map<Object, Integer> unhandledDebugCounts) {
    this.gameTables = gameTables;
    this.walkerTables = walkerTables;
    this.gameState = gameState;
    this.objects = objects;
    this.offMapDebugNotes = offMapDebugNotes;
    this.unhandledDebugCounts = unhandledDebugCounts;
  }

  /**
   * The roles of the other parts this part uses (they need each other, so they are given after all are built).
   */
  void useActions(MagnetActions magnetPart, SettlementActions settlementsPart, Mortality mortalityPart) {
    magnet = magnetPart;
    settlements = settlementsPart;
    mortality = mortalityPart;
  }

  private Cell cellAt(int cell) {
    return gameState.getLandMap().getCell(cell);
  }

  /**
   * The original addresses a cell with a 16-bit offset into its data segment: a figure outside the map reads whatever
   * lies there, wrapped at 64 KB (bug list point 74).
   */
  private int getTile(int cell) {
    return cellAt(cell).getTile();
  }

  private void setTile(int cell, int value) {
    cellAt(cell).setTile(value);
  }

  /**
   * Before the state handler: plague, then the tile under the object. Water drowns, whirlpools swallow, cracks and
   * swamps kill, baptismal fonts convert, lava craters burn; houses give their land back first.
   */
  void checkHazards(Figure object) {
    if (object.getOwner() == NEUTRAL_OWNER) {
      return;
    }
    if (object.isFlag(ObjectFlag.OVERLAY)) { // plague
      stepPlague(object);
      if (!object.isState(ObjectState.PLAGUE_DEATH)) {
        final long population = Bits.unsigned32(object.getPeople() - gameTables.getValue(Table.PLAGUE_DRAIN));
        object.setPeople(population);
        if (population == 0) { // (unsigned test: only exactly 0)
          object.setState(ObjectState.PLAGUE_DEATH);
          object.setAnimation(object.getOwner() == 1 ? Sequence.DYING_1 : Sequence.DYING_2);
          mortality.die(object, true);
        }
      }
    }
    final int cell = object.getCellY() * 64 + Bits.unsignedByte(object.getCellX() * 4) / 4;
    final boolean outsideMap = object.getCellY() >= Position.MAP_CELLS || object.getCellX() >= Position.MAP_CELLS;
    if (outsideMap && offMapDebugNotes.size() < MAX_OFF_MAP_DEBUG_NOTES) {
      // (debugging aid) a figure outside the map: noted; the program writes the state before the first
      // such tick to POPSAVE (problem report OFF_MAP)
      offMapDebugNotes.add(new OffMapDebugNote(object.getAddress(), object.toBytes()));
    }
    final int tileClass = gameTables.getTileClass()[getTile(cell)];
    if (!TileFlag.isAnyIn(
        tileClass,
        TileFlag.WATER,
        TileFlag.FUNGUS,
        TileFlag.CRACK,
        TileFlag.FONT,
        TileFlag.SWAMP,
        TileFlag.LAVA_CRATER,
        TileFlag.WHIRLPOOL)) {
      return;
    }
    final ObjectKind kind = object.getKind();
    if (kind == ObjectKind.SETTLEMENT) {
      settlements.releaseLand(object, Tile.GRASS);
      checkWalkerHazards(object, tileClass, cell);
    } else if (kind == ObjectKind.WALKER) {
      checkWalkerHazards(object, tileClass, cell);
    } else if (kind == ObjectKind.BURNING_PERSON || kind == ObjectKind.CORPSE) {
      magnet.loseLeader(object);
      object.setOwner(0);
      object.setPeople(0);
      objects.unlink(object);
    } else if (kind != ObjectKind.WHIRLED_PERSON
        && kind != ObjectKind.DROWNING_PERSON
        && kind != ObjectKind.CRACK_VICTIM
        && kind != ObjectKind.CONVERTED
        && kind != ObjectKind.SWAMP_VICTIM) {
      unhandledDebugCounts.merge("hazard kind " + kind, 1, Integer::sum);
    }
  }

  /**
   * The overlay sequence (the plague, +0x30) one step on; at its end back to its start.
   */
  private void stepPlague(Figure object) {
    int nextStep = object.getOverlaySequence() + 4;
    final int entry = walkerTables.getSequenceWord(nextStep);
    if (entry < 0) {
      nextStep = Bits.unsignedWord(nextStep + entry);
    }
    object.setOverlaySequence(nextStep);
  }

  /**
   * Set the hero's animation from a table of the code segment by his type (+0x28, type x 2); 0: none.
   */
  private int getHeroAnimation(Figure object, CodeTable table) {
    return getHeroAnimation(object, gameTables.getEntryAtOffset(table, object.getHeroType().getCode()));
  }

  /**
   * The same from a table of the block.
   */
  private int getHeroAnimation(Figure object, Table table) {
    return getHeroAnimation(object, gameTables.getEntryAtOffset(table, object.getHeroType().getCode()));
  }

  private int getHeroAnimation(Figure object, int sequence) {
    if (sequence != 0) {
      object.setAnimation(sequence);
    }
    return sequence;
  }

  private void makeVictim(Figure object, ObjectKind kind, ObjectState state) {
    object.setKind(kind);
    object.setState(state);
    object.setFineX(Position.CELL_MIDDLE);
    object.setFineY(Position.CELL_MIDDLE);
  }

  private void checkWalkerHazards(Figure object, int tileClass, int cell) {
    final boolean hero = object.isFlag(ObjectFlag.HERO);
    final ObjectState state = object.getState();
    if (TileFlag.WHIRLPOOL.isIn(tileClass)) { // whirlpool
      if (state == ObjectState.WHIRLPOOL_DEATH) {
        return;
      }
      if (hero) {
        if (getHeroAnimation(object, Table.HERO_WHIRLPOOL_SEQUENCE) == 0) {
          return;
        }
      } else {
        object.setAnimation(Sequence.WHIRLPOOL_DEATH);
      }
      object.setState(ObjectState.WHIRLPOOL_DEATH);
    } else if (TileFlag.WATER.isIn(tileClass)) { // water: drowning
      if (hero) {
        if (getHeroAnimation(object, CodeTable.HERO_DROWN_SEQUENCE) == 0) {
          return;
        }
      } else {
        object.setAnimation(Sequence.DYING_1);
      }
      makeVictim(object, ObjectKind.DROWNING_PERSON, ObjectState.DROWNING);
    } else if (TileFlag.CRACK.isIn(tileClass)) { // earthquake crack
      if (state == ObjectState.AT_MAGNET) {
        return;
      }
      if (hero) {
        if (getHeroAnimation(object, CodeTable.HERO_CRACK_SEQUENCE) == 0) {
          return;
        }
      } else {
        object.setAnimation(Sequence.DYING_1);
      }
      Sound.play(Sound.CRACK_DEATH);
      makeVictim(object, ObjectKind.CRACK_VICTIM, ObjectState.CRACK_DEATH);
      mortality.die(object, true);
    } else if (TileFlag.FONT.isIn(tileClass)) { // baptismal font
      if (hero) {
        if (getHeroAnimation(object, CodeTable.HERO_FONT_SEQUENCE) == 0) {
          return;
        }
      } else {
        object.setAnimation(object.getOwner() == 1 ? Sequence.CONVERSION_1 : Sequence.CONVERSION_2);
      }
      Sound.play(Sound.CONVERTED);
      makeVictim(object, ObjectKind.CONVERTED, ObjectState.CONVERTED);
    } else if (TileFlag.SWAMP.isIn(tileClass)) { // swamp
      if (hero) {
        if (getHeroAnimation(object, CodeTable.HERO_SWAMP_SEQUENCE) == 0) {
          return;
        }
      } else {
        object.setAnimation(Sequence.DYING_1);
      }
      if (object.isOwnerRule(GameRule.SWAMPS_ARE_SHALLOW)) {
        setTile(cell, Tile.GRASS); // (16-bit offset, see tile)
      }
      Sound.play(Sound.SWAMP_DEATH);
      makeVictim(object, ObjectKind.SWAMP_VICTIM, ObjectState.SWAMP_DEATH);
      mortality.die(object, true);
    } else if (TileFlag.FUNGUS.isIn(tileClass)) { // tiles 0x92 - 0x96
      if (TileFlag.FLAT.isIn(tileClass)) {
        return;
      }
      if (hero) {
        if (getHeroAnimation(object, CodeTable.HERO_FUNGUS_SEQUENCE) == 0) {
          return;
        }
      } else {
        object.setAnimation(Sequence.DYING_1);
      }
      Sound.play(Sound.SWAMP_DEATH);
      makeVictim(object, ObjectKind.SWAMP_VICTIM, ObjectState.SWAMP_DEATH);
      mortality.die(object, true);
    } else if (TileFlag.LAVA_CRATER.isIn(tileClass)) { // lava crater
      if (state == ObjectState.LAVA || state == ObjectState.AT_MAGNET) {
        return;
      }
      if (hero) {
        if (getHeroAnimation(object, CodeTable.HERO_LAVA_SEQUENCE) == 0) {
          return;
        }
      } else {
        object.setAnimation(Sequence.LAVA_DEATH);
      }
      Sound.play(Sound.LAVA_DEATH);
      object.setState(ObjectState.LAVA);
    }
  }

  /**
   * In the water: loses people every tick and dies when none are left. The original takes 32,768 to 65,535 people for
   * none, here and in the lava crater; always corrected (bug list point 17).
   */
  StateResult drown(Figure object) {
    walkerTables.stepAnimation(object, true);
    final Player player = object.getOwnerPlayer();
    if (!object.isOwnerRule(GameRule.WATER_IS_FATAL)) {
      final long population = Bits.unsigned32(object.getPeople() - player.getUpkeep());
      if (Bits.signed32(population) > 0) {
        object.setPeople(population);
        final int cell = object.getCellY() * Position.MAP_CELLS + object.getCellX();
        if (TileFlag.WATER.isIn(gameTables.getTileClass()[getTile(cell)])) {
          player.setDrowningWalker(object);
          return YES;
        }
        object.setKind(ObjectKind.WALKER); // back on land
        object.setState(ObjectState.DECIDE);
        object.setAnimation(0);
        return NEXT;
      }
    }
    object.setState(ObjectState.WHIRLPOOL_DEATH);
    object.setAnimation(Sequence.WHIRLPOOL_DEATH);
    if (object.isFlag(ObjectFlag.HERO)) {
      object.setAnimation(gameTables.getEntryAtOffset(Table.HERO_WHIRLPOOL_SEQUENCE, object.getHeroType().getCode()));
    }
    mortality.die(object, true);
    return NEXT;
  }

  /**
   * Baptismal font: after the animation the walker belongs to the other deity and steps on.
   */
  StateResult convert(Figure object) {
    final int nextStep = object.getAnimation() + 4;
    if (walkerTables.getSequenceWord(nextStep) >= 0) {
      object.setAnimation(nextStep);
      return NO;
    }
    magnet.loseLeader(object);
    object.setOwner(object.getOwner() == 1 ? 2 : 1);
    object.setKind(ObjectKind.WALKER);
    object.setState(ObjectState.DECIDE);
    object.setAnimation(0);
    int nextX = object.getCellX() + sign(object.getWalker().getSignedVelocityX());
    int nextY = object.getCellY() + sign(object.getWalker().getSignedVelocityY());
    if (nextX < 0 || nextX >= 64) {
      nextX = object.getCellX();
    }
    if (nextY < 0 || nextY >= 64) {
      nextY = object.getCellY();
    }
    objects.moveTo(object, Position.toExact(nextX, object.getFineX()), Position.toExact(nextY, object.getFineY()));
    return NEXT;
  }

  /**
   * Standing in a lava crater: lose pop / 16 + 4 people per tick.
   */
  StateResult burnInLava(Figure object) {
    walkerTables.stepAnimation(object, true);
    final int count = gameTables.getValue(CodeTable.LAVA_LOSS);
    long population = object.getPeople();
    final long share = population / (1 << count);
    final long loss = // (+n without carry into the high word)
        Bits.toDword(Bits.getHighWord(share), Bits.unsignedWord(Bits.unsignedWord(share) + count));
    population = Bits.unsigned32(population - loss);
    object.setPeople(population);
    if (Bits.signed32(population) <= 0) {
      mortality.die(object, false);
    }
    return YES;
  }
}
