package pop2.logic;

/**
 * What the tools of the paint mode do to the map: put a walker or a rock on it, or take an object away (commands 82,
 * 84, 88, 102). Which tool is chosen is a matter of the interface (PaintTool).
 */
final class PaintCommands {

  private final EffectContext context;
  private final ProcessTables processTables;
  private final ObjectTable objects;
  private final Mortality mortality;

  PaintCommands(EffectContext context) {
    this.context = context;
    processTables = context.getProcessTables();
    objects = context.getObjects();
    mortality = context.getMortality();
  }

  /**
   * Commands 82 and 84: a new walker of the deity on the cell. (The last record of the object table is not used here.)
   */
  boolean placeWalker(int deity, int x, int y) {
    final Figure walker = objects.findFreeFigure();
    if (walker == null || walker.getSlot() == context.getGameState().getFigures().getCount() - 1) {
      return false;
    }
    walker.becomeWalker(deity, EffectContext.getWrappedColumn(x), y);
    objects.link(walker);
    return true;
  }

  /**
   * Command 88: a rock takes its next form, or a new rock (no ground check).
   */
  boolean placeRock(int owner, int x, int y) {
    final int cell = EffectContext.getWrappedCell(x, y);
    for (GameObject other = objects.getFirstInCell(cell); other.isExisting(); other = other.getNextInCell()) {
      if (other.isKind(ObjectKind.ROCK)) {
        final int index = EffectContext.indexOf(processTables.getRockAnimations(), other.getAnimation());
        if (index >= 0) {
          other.setAnimation(processTables.getRockAnimations()[(index + 1) % 4]);
          return true;
        }
      }
    }
    final GameObject rock = context.findFreeScenery();
    if (rock == null) {
      return false;
    }
    rock.setOwner(3);
    rock.setKind(ObjectKind.ROCK);
    rock.setSubtype(processTables.getRockSize());
    rock.setCellX(x);
    rock.setFineX(Position.CELL_MIDDLE);
    rock.setCellY(y);
    rock.setFineY(Position.CELL_MIDDLE);
    rock.setAnimation(processTables.getRockAnimations()[0]);
    context.link(rock, cell);
    return true;
  }

  /**
   * Command 102: the first object of the cell goes, without cleanup (bug list point 63).
   */
  boolean removeObject(int owner, int x, int y) {
    final int cell = EffectContext.getWrappedCell(x, y);
    final GameObject other = objects.getFirstInCell(cell);
    if (!other.isExisting()) {
      return false;
    }
    if (other instanceof Figure figure) {
      mortality.die(figure, false);
    } else {
      other.setOwner(0);
      objects.unlink(other);
    }
    return true;
  }
}
