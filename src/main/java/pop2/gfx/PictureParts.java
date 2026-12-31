package pop2.gfx;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import pop2.gfx.ViewRender.Draw;
import pop2.logic.Figure;
import pop2.logic.GameObject;
import pop2.logic.ObjectFlag;
import pop2.logic.ObjectState;

/**
 * Puts pictures together from their sprites: every part is centred at its distance from an anchor. Knows what belongs
 * to a figure: a settlement's flag, the marks of leader and hero, the extra picture of flag 0x10. Used for the close-up
 * and for the figure in the Colosseum.
 */
final class PictureParts {

  /**
   * The bits of the marks above a deity's figures: a settlement with a flag, a walker.
   */
  static final int MARK_SETTLEMENT = 0x01;

  static final int MARK_WALKER = 0x02;

  /**
   * Placeholder part in building frames = flag.
   */
  static final int FLAG_SPRITE = 89;

  /**
   * The pictures of the marks: the sun of deity 1, the Medusa head of deity 2, the question mark of the query tool.
   */
  private static final int SUN = 93;

  private static final int MEDUSA_HEAD = 94;
  private static final int QUERY_MARK = 128;

  /**
   * How far the flag of an empty settlement hangs below that of a full one (logic units), and the capacity taken for a
   * settlement without one.
   */
  private static final int FLAG_POLE = 24;

  private static final int SMALLEST_CAPACITY = 4;

  private final GameData gameData;
  private final PixelOffset logicOrigin;
  private final int flagPhase;
  private final GameObject queried;
  private final List<Draw> draws = new ArrayList<>();

  /**
   * logicOrigin: where the zero point of the logic units lies on the picture; flagPhase: which of its two pictures a
   * waving flag shows (0 or 1); queried: the figure with the question mark, or null.
   */
  PictureParts(GameData gameData, PixelOffset logicOrigin, int flagPhase, GameObject queried) {
    this.gameData = gameData;
    this.logicOrigin = logicOrigin;
    this.flagPhase = flagPhase;
    this.queried = queried;
  }

  /**
   * Where a sprite came to lie: its top left corner in logic units and half its height. Needed to place what belongs to
   * it.
   */
  record PlacedPart(int logicX, int logicY, int halfHeight) {
  }

  /**
   * What was put together so far, in drawing order; the list may be changed.
   */
  List<Draw> getDraws() {
    return draws;
  }

  /**
   * A walker, hero, creature or settlement drawn with a sequence step.
   */
  void addFigure(Figure figure, int sequence, LogicPoint anchor) {
    final ObjectState state = figure.getState();
    final boolean building = ViewRender.isBuildingState(state);
    if (figure.isFlag(ObjectFlag.OVERLAY) && (building || ViewRender.isWalkState(state))) {
      addParts(figure.getOverlaySequence(), anchor);
    }
    if (building) {
      addSettlement(figure, sequence, anchor);
    } else {
      addMarks(figure, anchor.x(), addParts(sequence, anchor));
    }
  }

  /**
   * The parts of a settlement with its flag; the marks are placed relative to the flag.
   */
  private void addSettlement(Figure settlement, int sequence, LogicPoint anchor) {
    PlacedPart last = null;
    for (final FramePart part : gameData.getFrameParts(sequence)) {
      if (part.sprite() == FLAG_SPRITE) {
        addMarks(settlement, anchor.x() + part.dx(), last);
        addPart(raiseFlag(settlement, part), anchor);
      } else {
        final PlacedPart placed = addPart(part, anchor);
        last = placed != null ? placed : last;
      }
    }
  }

  /**
   * The flag of a settlement instead of its placeholder: in the colour of the owner, waving, and higher the fuller the
   * settlement is.
   */
  private FramePart raiseFlag(Figure settlement, FramePart placeholder) {
    final int missing = FLAG_POLE - getFlagHeight(settlement);
    final int owner = Math.max(settlement.getOwner(), 1);
    return new FramePart(placeholder.dx(), placeholder.dy() + missing, FLAG_SPRITE + flagPhase + 2 * (owner - 1));
  }

  private int getFlagHeight(Figure settlement) {
    final int size = settlement.getSubtype();
    final int known = size < gameData.getBuildingCapacity().length ? gameData.getBuildingCapacity()[size] : 0;
    final int capacity = known == 0 ? SMALLEST_CAPACITY : known;
    final long people = Math.min(settlement.getPeople(), capacity * 65536L - 1);
    return (int) Math.min(FLAG_POLE, people / capacity);
  }

  /**
   * How full a settlement is by the height of its flag (0 to 1).
   */
  double getFullness(Figure settlement) {
    return (double) getFlagHeight(settlement) / FLAG_POLE;
  }

  /**
   * What the overlay and the marks tell of a walker or settlement.
   */
  Set<LandScene.Mark> findMarks(Figure figure) {
    final Set<LandScene.Mark> marks = EnumSet.noneOf(LandScene.Mark.class);
    if ((figure.getFlags() & (MARK_SETTLEMENT | MARK_WALKER)) != 0) {
      marks.add(LandScene.Mark.LEADER);
    }
    if (figure == queried) {
      marks.add(LandScene.Mark.QUERIED);
    }
    if (figure.isFlag(ObjectFlag.OVERLAY)) {
      marks.add(LandScene.Mark.PLAGUED);
    }
    return marks;
  }

  /**
   * The marks of leader and hero and the query mark above a part of the figure (null: no part, no marks).
   */
  private void addMarks(Figure figure, int markX, PlacedPart below) {
    if (below == null) {
      return;
    }
    for (final int bit : new int[] {MARK_SETTLEMENT, MARK_WALKER}) {
      if ((figure.getFlags() & bit) != 0) {
        addMark(figure.getOwner() == 2 ? MEDUSA_HEAD : SUN, markX - 4, below.logicY() - 8);
      }
    }
    if (figure == queried) {
      addMark(QUERY_MARK, markX, below.logicY() - 12);
    }
  }

  private void addMark(int sprite, int logicX, int logicY) {
    if (gameData.getSprites().get(sprite) != null) {
      addSprite(sprite, logicX, logicY);
    }
  }

  /**
   * All parts of a sequence step; returns the last one placed, or null.
   */
  PlacedPart addParts(int sequence, LogicPoint anchor) {
    PlacedPart last = null;
    for (final FramePart part : gameData.getFrameParts(sequence)) {
      final PlacedPart placed = addPart(part, anchor);
      last = placed != null ? placed : last;
    }
    return last;
  }

  /**
   * One part, centred at its distance from the anchor (x - w/4, y - h/2); null if it cannot be drawn.
   */
  PlacedPart addPart(FramePart part, LogicPoint anchor) {
    if (!gameData.isDrawable(part.sprite())) {
      return null;
    }
    final Picture picture = gameData.getSprites().get(part.sprite());
    final int halfHeight = picture.getHeight() / 2;
    final PlacedPart placed =
        new PlacedPart(
            anchor.x() + part.dx() - picture.getWidth() / 4, anchor.y() + part.dy() - halfHeight, halfHeight);
    addSprite(part.sprite(), placed.logicX(), placed.logicY());
    return placed;
  }

  /**
   * A sprite with its top left corner at a place in logic units.
   */
  void addSprite(int sprite, int logicX, int logicY) {
    draws.add(new Draw(sprite, logicOrigin.dx() + 2 * logicX, logicOrigin.dy() + 2 * logicY));
  }
}
