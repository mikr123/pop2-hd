package pop2.logic;

/**
 * What grows and lies on the land: trees, rocks, the batholith, flowers, swamps and baptismal fonts. Creates them
 * (commands 46, 48, 80, 54, 52, 86) and lets the trees and rocks grow, age and vanish in every tick.
 */
final class Landscape {

  /**
   * The batholith's rock: one of 8 numbers, made even (the rock forms 0, 2, 4, 6).
   */
  private static final int ROCK_FORM_CHOICES = 8;

  private final EffectContext context;
  private final World world;
  private final ProcessTables processTables;
  private final ObjectTable objects;
  private final DisasterActions disasters;
  private final FireEffects fire;

  Landscape(EffectContext context, FireEffects fire) {
    this.context = context;
    world = context.getWorld();
    processTables = context.getProcessTables();
    objects = context.getObjects();
    disasters = context.getDisasters();
    this.fire = fire;
  }

  /**
   * Command 48 / 50: near (x, y) either raise the land by one or put a rock down.
   */
  boolean castBatholith(int owner, int x, int y) {
    final int random = context.nextRandom("F9DB");
    x = Bits.unsignedByte(x + random % 8 - 4);
    y = Bits.unsignedByte(y + random / 256 % 8 - 4);
    if (Bits.signed8(x) < 0 || x >= Position.MAP_CELLS || Bits.signed8(y) < 0 || y >= Position.MAP_CELLS) {
      return false;
    }
    if (context.nextRandom("FA00") % processTables.getBatholithRaise() >= processTables.getBatholithRaise() / 2) {
      world.raisePoint(x, y);
      return true;
    }
    final int rockForm = Bits.evenByte(context.nextRandom("FA30") % ROCK_FORM_CHOICES); // (forms 0, 2, 4, 6)
    placeRock(y * 64 + x, rockForm);
    return true;
  }

  boolean placeRock(int cell, int form) {
    final int tile = context.getTileAt(cell);
    if (tile == Tile.WATER
        || TileFlag.ROAD.isIn(processTables.getTileClass()[tile])
        || objects.getFirstInCell(cell).isExisting()) {
      return false;
    }
    final GameObject rock = context.findFreeScenery();
    if (rock == null) {
      return false;
    }
    rock.setOwner(3);
    rock.setKind(ObjectKind.ROCK);
    rock.setSubtype(processTables.getRockSize());
    rock.setAnimation(processTables.getRockAnimations()[form / 2]);
    if (context.nextRandom("F8DA") % ProcessTables.ROCK_RARE == 0) {
      rock.setAnimation(processTables.getRockAnimations()[0]);
    }
    rock.setCellX(cell % 64);
    rock.setFineX(Position.CELL_MIDDLE);
    rock.setCellY(cell / 64);
    rock.setFineY(Position.CELL_MIDDLE);
    context.link(rock, cell);
    return true;
  }

  /**
   * A random cell of the plant pattern (49 offsets) around a packed cell; -1 off the map.
   */
  int getScatterCell(int base, int random) {
    final int packedPosition =
        Bits.unsignedWord(
            processTables.getScatter()[Bits.evenWord(random % (2 * processTables.getScatter().length)) / 2] + base);
    return Position.isOffMap(packedPosition) ? -1 : Position.getCell(packedPosition);
  }

  /**
   * Command 46: plant trees around (x, y); returns the number planted.
   */
  int castTrees(int owner, int x, int y) {
    final int random = context.nextRandom("F4E3");
    final int index = Bits.evenByte(random % (2 * processTables.getTreeAnimations().length));
    int trees = random % processTables.getTreeCount();
    if (owner >= 1 && owner <= 2) {
      trees += context.getExperience(owner, Element.VEGETATION) / 16;
    }
    int count = 0;
    for (int tree = 0; tree < trees + 1; tree++) {
      final int cell = getScatterCell(Position.pack(x, y), context.nextRandom("F531"));
      if (cell < 0) {
        continue;
      }
      final int tile = context.getTileAt(cell);
      if (tile == Tile.WATER
          || TileFlag.ROAD.isIn(processTables.getTileClass()[tile])
          || objects.getFirstInCell(cell).isExisting()) {
        continue;
      }
      final GameObject rock = context.findFreeScenery();
      if (rock == null) {
        break;
      }
      rock.setOwner(3);
      rock.setKind(ObjectKind.TREE);
      rock.setSubtype(processTables.getTreeRot());
      rock.setAnimation(processTables.getTreeAnimations()[index / 2]);
      if (context.nextRandom("F5B3") % ProcessTables.ROCK_RARE == 0) {
        rock.setAnimation(processTables.getTreeAnimations()[0]);
      }
      rock.setCellX(cell % 64);
      rock.setFineX(Position.CELL_MIDDLE);
      rock.setCellY(cell / 64);
      rock.setFineY(Position.CELL_MIDDLE);
      count++;
      context.link(rock, cell);
    }
    return count;
  }

  /**
   * Command 86 (also the tree-planting creature): a tree grows to its next form, or a new one.
   */
  boolean plantTree(int owner, int x, int y) {
    final int cell = y % Position.MAP_CELLS * Position.MAP_CELLS + x % Position.MAP_CELLS;
    for (GameObject other = objects.getFirstInCell(cell); other.isExisting(); other = other.getNextInCell()) {
      if (other.isKind(ObjectKind.TREE)) {
        final int index = EffectContext.indexOf(processTables.getTreeAnimations(), other.getAnimation());
        if (index >= 0) {
          other.setAnimation(processTables.getTreeAnimations()[(index + 1) % processTables.getTreeAnimations().length]);
          return true;
        }
      }
    }
    final GameObject rock = context.findFreeScenery();
    if (rock == null) {
      return false;
    }
    rock.setOwner(3);
    rock.setKind(ObjectKind.TREE);
    rock.setSubtype(processTables.getTreeRot());
    rock.setAnimation(processTables.getTreeAnimations()[0]);
    rock.setCellX(x);
    rock.setFineX(Position.CELL_MIDDLE);
    rock.setCellY(y);
    rock.setFineY(Position.CELL_MIDDLE);
    context.link(rock, cell);
    return true;
  }

  private void plantTiles(int x, int y, int count, String tag, java.util.function.IntPredicate test, int tile) {
    for (int index = 0; index < count + 1; index++) {
      final int cell = getScatterCell(Position.pack(x, y), context.nextRandom(tag));
      if (cell >= 0 && test.test(cell)) {
        context.setTile(cell, tile);
      }
    }
  }

  /**
   * Command 80: flowers on flat land around (x, y).
   */
  boolean castFlowers(int owner, int x, int y) {
    final int count =
        context.nextRandom("AE8D") % processTables.getPlantBase()
            + processTables.getPlantBase() / 2
            + context.getExperience(owner, Element.VEGETATION) / 32;
    plantTiles(
        x,
        y,
        count,
        "AE9D",
        cell -> TileShape.isRaisedFlat(processTables.getTileFlags()[context.getTileAt(cell)]),
        Tile.FLOWERS);
    return true;
  }

  /**
   * Command 54: swamp tiles on free land (the count ignores base and experience, bug list point 19).
   */
  boolean castSwamp(int owner, int x, int y) {
    final int count = context.nextRandom("AFD8") % processTables.getPlantBase();
    plantTiles(
        x,
        y,
        count,
        "AFEB",
        cell ->
            !objects.getFirstInCell(cell).isExisting()
                && TileFlag.isAnyIn(
                    processTables.getTileClass()[context.getTileAt(cell)],
                    TileFlag.FLAT,
                    TileFlag.FARMLAND_1,
                    TileFlag.FARMLAND_2,
                    TileFlag.SCORCHED),
        Tile.SWAMP);
    return true;
  }

  /**
   * Command 52: baptismal fonts on free land around (x, y).
   */
  boolean castFonts(int owner, int x, int y) {
    final int base =
        processTables.getPlantBase() + context.getExperience(owner, Element.WATER) / 32; // water experience
    final int count = context.nextRandom("ADFF") % base + base / 2;
    plantTiles(
        x,
        y,
        count,
        "AE0D",
        cell ->
            !objects.getFirstInCell(cell).isExisting()
                && TileFlag.isAnyIn(
                    processTables.getTileClass()[context.getTileAt(cell)],
                    TileFlag.FLAT,
                    TileFlag.FARMLAND_1,
                    TileFlag.FARMLAND_2,
                    TileFlag.SCORCHED,
                    TileFlag.ROAD),
        Tile.FONT);
    return true;
  }

  /**
   * Trees and rocks: on water / swamp they count down and vanish after TREE_ROT steps; back on land they recover (bug
   * list point 55). Burning trees play their animation, set the neighbors on fire, then smoulder.
   */
  void tickScenery() {
    final int frame = context.getGameState().getProgress().getShortTick();
    for (final GameObject rock : context.getGameState().getScenery()) {
      if (rock.getOwner() == 0) {
        continue;
      }
      final int value = rock.getSignedSubtype();
      if (rock.isKind(ObjectKind.BURNING_TREE)) { // burning tree
        if (value == 0) {
          final int nextStep = rock.getAnimation() + 4;
          if (context.getSequenceWord(nextStep) < 0) {
            rock.setSubtype(Bits.BYTE_MAX); // (-1: the embers)
            rock.setAnimation(Sequence.TREE_EMBERS);
            burnTree(rock);
          } else {
            rock.setAnimation(nextStep);
          }
          continue;
        }
        if (value > 0) {
          rock.setSubtype(-value);
          rock.setAnimation(Sequence.TREE_ASH);
        }
        final int sinkStep = Bits.unsignedByte(-value + 1);
        if (sinkStep == processTables.getTreeRot() || (Fixes.isActive(55) && sinkStep >= processTables.getTreeRot())) {
          context.releaseRecord(rock);
        } else {
          rock.setSubtype(-sinkStep);
        }
        continue;
      }
      final int cell = EffectContext.getWrappedCell(rock.getCellX(), rock.getCellY());
      final boolean onWaterOrCrack =
          TileFlag.isAnyIn(processTables.getTileClass()[context.getTileAt(cell)], TileFlag.WATER, TileFlag.CRACK);
      if (value < 0) {
        final int sinkStep = Bits.unsignedByte(-value + 1);
        // (bug list point 55) only exactly TREE_ROT counts
        if (sinkStep == processTables.getTreeRot() || (Fixes.isActive(55) && sinkStep >= processTables.getTreeRot())) {
          context.releaseRecord(rock);
          continue;
        }
        rock.setSubtype(-sinkStep);
        if (!onWaterOrCrack) {
          rock.setSubtype(sinkStep);
        }
        continue;
      }
      if (value > 0 && (frame & processTables.getTreeRecover()) == 0) {
        rock.setSubtype(value - 1);
      }
      if (onWaterOrCrack) {
        rock.setSubtype(-(rock.getSubtype() + 1));
      }
    }
  }

  /**
   * A tree burnt down: people (not heroes), houses and trees on the 4 neighbor cells catch fire.
   */
  private void burnTree(GameObject tree) {
    final int base = Position.pack(tree.getCellX(), tree.getCellY());
    for (final int neighbour : processTables.getFourNeighbours()) {
      final int packedPosition = Bits.unsignedWord(base + neighbour);
      if (Position.isOffMap(packedPosition)) {
        continue;
      }
      GameObject other = objects.getFirstInCell(Position.getCell(packedPosition));
      for (int visited = 0; other.isExisting() && visited < 400; visited++) {
        if (other instanceof Figure figure) {
          if (figure.isKind(ObjectKind.WALKER) && !figure.isFlag(ObjectFlag.HERO)) {
            fire.burnPerson(figure);
          }
          if (figure.isKind(ObjectKind.SETTLEMENT)) {
            disasters.burnHouse(figure);
          }
        }
        if (other.isKind(ObjectKind.TREE)) {
          other.setKind(ObjectKind.BURNING_TREE);
          other.setAnimation(Sequence.BURNING_TREE);
        }
        other = other.getNextInCell();
      }
    }
  }
}
