package pop2.logic;

/**
 * What people build besides houses: city walls (command 34) and roads (42, 44). Also looks after the walls in every
 * tick.
 */
final class Construction {

  /**
   * The road tiles from Tile.ROAD_FIRST on, one road mask each.
   */
  private static final int ROAD_TILES = 20;

  /**
   * Bits 0 and 2 of a road mask: the gate in a wall on this road stands crosswise.
   */
  private static final int CROSSWISE_ROAD_BITS = 5;

  /**
   * The four directions a road tile can lead to give 16 shapes.
   */
  private static final int ROAD_SHAPES = 16;

  private final EffectContext context;
  private final GameState gameState;
  private final ProcessTables processTables;
  private final ObjectTable objects;

  Construction(EffectContext context) {
    this.context = context;
    gameState = context.getGameState();
    processTables = context.getProcessTables();
    objects = context.getObjects();
  }

  private int getRoadMask(int tile) {
    final int index = Bits.unsignedByte(tile - Tile.ROAD_FIRST);
    return index < ROAD_TILES ? processTables.getRoadMask()[index] : 0;
  }

  private void placeGateOnRoad(GameObject other, int tile) {
    other.setAnimation(Sequence.WALL_GATE);
    other.setSubtype(8);
    if ((getRoadMask(tile) & CROSSWISE_ROAD_BITS) != 0) {
      other.setAnimation(Sequence.WALL_GATE_CROSSWISE);
      other.setSubtype(6);
    }
  }

  /**
   * Command 34: a piece of city wall (bug list point 22).
   */
  boolean buildWall(int owner, int x, int y) {
    final int cell = EffectContext.getWrappedCell(x, y);
    final int tile = context.getTileAt(cell);
    if (!TileFlag.isAnyIn(
        processTables.getTileClass()[tile],
        TileFlag.FLAT,
        owner == 1 ? TileFlag.FARMLAND_1 : TileFlag.FARMLAND_2,
        TileFlag.ROAD)) {
      return false;
    }
    if (objects.isKindOnCell(cell, ObjectKind.WALL_PIECE)) {
      return false;
    }
    final WallPiece wall = gameState.getWallPieces().findFree();
    if (wall == null) {
      return false;
    }
    final Player player = context.getPlayerOf(owner);
    wall.setNextPiece(player.getNewestWallPiece()); // (written before the checks below:
    player.setNewestWallPiece(wall); // a refused piece still changes the chain)
    int mask = 0; // (one binary digit for every neighbour)
    final GameObject[] neighbours = new GameObject[processTables.getWallNeighbours().length];
    for (int index = 0; index < processTables.getWallNeighbours().length; index++) {
      final int neighbourPosition = Position.addOffset(x, y, processTables.getWallNeighbours()[index]);
      GameObject found = GameObject.none(gameState);
      if (!Position.isOffMap(neighbourPosition)) {
        GameObject other = objects.getFirstInCell(Position.getCell(neighbourPosition));
        for (int visited = 0; other.isExisting() && visited < 400; visited++) {
          if (other.isKind(ObjectKind.WALL_PIECE)) {
            if (Position.pack(other.getCellX(), other.getCellY()) == neighbourPosition) {
              found = other;
            }
            break;
          }
          other = other.getNextInCell();
        }
      }
      mask = 2 * mask + (found.isExisting() ? 1 : 0);
      neighbours[index] = found;
    }
    if (mask == 0 && !wall.getNextPiece().isEndOfChain()) {
      return false;
    }
    final int animation = processTables.getWallShapes()[mask][0];
    final int size = processTables.getWallShapes()[mask][1];
    wall.setKind(ObjectKind.WALL_PIECE);
    wall.setSubtype(size);
    wall.setOwner(owner);
    wall.setAnimation(animation);
    wall.setCellX(x);
    wall.setFineX(Position.CELL_MIDDLE);
    wall.setCellY(y);
    wall.setFineY(Position.CELL_MIDDLE);
    context.countLandChange();
    context.link(wall, cell);
    if (wall.getSubtype() != 0) {
      for (final GameObject other : neighbours) {
        if (!other.isExisting()) {
          continue;
        }
        if ((other.getSubtype() == 2 && animation != Sequence.WALL_STRAIGHT_X)
            || (other.getSubtype() == 4 && animation != Sequence.WALL_STRAIGHT_Y)) {
          other.setAnimation(Sequence.WALL_TOWER); // straight neighbor becomes a tower
          other.setSubtype(8);
        }
      }
    }
    if (TileFlag.ROAD.isIn(processTables.getTileClass()[tile])) {
      placeGateOnRoad(wall, tile);
    }
    return true;
  }

  /**
   * Command 42: a road piece; always counts as success (bug list point 23).
   */
  boolean buildRoad(int owner, int x, int y) {
    final int cell = EffectContext.getWrappedCell(x, y);
    final int tile = context.getTileAt(cell);
    final int tileClass = processTables.getTileClass()[tile];
    if (TileFlag.LAVA_CRATER.isIn(tileClass)) {
      return true;
    }
    int neighbourTile;
    if (TileFlag.isAnyIn(
        tileClass, TileFlag.FLAT, owner == 1 ? TileFlag.FARMLAND_1 : TileFlag.FARMLAND_2, TileFlag.SCORCHED)) {
      int roadBits = 0;
      for (int step = 0; step < 4; step++) {
        final int direction = 3 - step;
        final int packedPosition = Position.addOffset(x, y, processTables.getRoadNeighbours()[step]);
        if (!Position.isOffMap(packedPosition)
            && TileFlag.ROAD.isIn(processTables.getTileClass()[context.getTileAt(Position.getCell(packedPosition))])) {
          roadBits = withRoadTo(roadBits, direction);
        }
      }
      neighbourTile = processTables.getRoadTile()[roadBits];
    } else {
      int slopeIndex = -1;
      for (int step = 0; step < 4; step++) {
        if (processTables.getRoadSlopes()[step] == tile) {
          slopeIndex = step;
          break;
        }
      }
      if (slopeIndex < 0) {
        return true;
      }
      neighbourTile = processTables.getRoadSlopes()[4 + slopeIndex];
    }
    context.countLandChange();
    context.setTile(cell, neighbourTile);
    GameObject other = objects.getFirstInCell(cell);
    for (int visited = 0; other.isExisting() && visited < 400; visited++) {
      if (other.isKind(ObjectKind.WALL_PIECE)) {
        placeGateOnRoad(other, neighbourTile);
        break;
      }
      other = other.getNextInCell();
    }
    final int neighbourMask = getRoadMask(neighbourTile);
    for (int step = 0; step < 4; step++) {
      final int direction = 3 - step;
      if (!isRoadTo(neighbourMask, direction)) {
        continue;
      }
      final int packedPosition = Position.addOffset(x, y, processTables.getRoadNeighbours()[step]);
      if (Position.isOffMap(packedPosition)) {
        continue;
      }
      final int neighbourCell = Position.getCell(packedPosition);
      final int neighbourTileValue = context.getTileAt(neighbourCell);
      if (!TileFlag.ROAD.isIn(processTables.getTileClass()[neighbourTileValue])) {
        continue;
      }
      final int roadBits = withRoadTo(getRoadMask(neighbourTileValue), processTables.getRoadOpposite()[direction]);
      boolean slope = false;
      for (final int state : processTables.getRoadSlopeTiles()) {
        if (state == neighbourTileValue) {
          slope = true;
          break;
        }
      }
      if (slope) {
        continue;
      }
      context.setTile(neighbourCell, processTables.getRoadRetile()[roadBits % ROAD_SHAPES]);
    }
    return true;
  }

  /**
   * Does a road with these directions (one bit each) lead there?
   */
  private static boolean isRoadTo(int directions, int direction) {
    return (directions & 1 << direction) != 0;
  }

  private static int withRoadTo(int directions, int direction) {
    return directions | 1 << direction;
  }

  /**
   * Command 44: a road tile goes back to the land shape underneath. Free.
   */
  boolean removeRoad(int owner, int x, int y) {
    final int cell = EffectContext.getWrappedCell(x, y);
    final int tile = context.getTileAt(cell);
    if (TileFlag.ROAD.isIn(processTables.getTileClass()[tile])) {
      context.setTile(cell, processTables.getTileFlags()[tile]);
    }
    return true;
  }

  /**
   * City-wall pieces: a piece whose cell is no longer suitable disappears; else its animation plays once.
   */
  void tickWalls() {
    for (final WallPiece other : gameState.getWallPieces()) {
      if (other.getOwner() == 0) {
        continue;
      }
      final int cell = EffectContext.getWrappedCell(other.getCellX(), other.getCellY());
      if (!TileFlag.isAnyIn(
          processTables.getTileClass()[context.getTileAt(cell)],
          TileFlag.FLAT,
          TileFlag.FARMLAND_1,
          TileFlag.FARMLAND_2,
          TileFlag.FUNGUS,
          TileFlag.SCORCHED,
          TileFlag.ROAD)) {
        context.countLandChange();
        final Player player = context.getPlayerOf(other.getOwner());
        if (player.getNewestWallPiece() == other) {
          player.setNewestWallPiece(other.getNextPiece());
        }
        context.releaseRecord(other);
      } else {
        final int nextStep = other.getAnimation() + 4;
        if (context.getSequenceWord(nextStep) >= 0) {
          other.setAnimation(nextStep);
        }
      }
    }
  }
}
