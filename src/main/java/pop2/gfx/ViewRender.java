package pop2.gfx;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import pop2.logic.Bits;
import pop2.logic.Cell;
import pop2.logic.CellPoint;
import pop2.logic.CodeTable;
import pop2.logic.Figure;
import pop2.logic.GameObject;
import pop2.logic.GameState;
import pop2.logic.ObjectFlag;
import pop2.logic.ObjectKind;
import pop2.logic.ObjectState;
import pop2.logic.Position;
import pop2.logic.TileShape;
import pop2.logic.Walker;

/**
 * Draws the close-up: the land as a slanted board and everything that stands on it, from the back to the front. Finds
 * for every object the right picture and the place where it belongs.
 *
 * <p>The close-up view (hi-res mode): landscape blocks plus objects.
 *
 * <p>Anchor of an object (logic units, hi-res = x 2):
 *
 * <ul>
 *   <li>x = 16 (i - j) + ((xf - yf) &gt;&gt; 4) + 192 + frame.dx - w / 4
 *   <li>y = 8 (i + j) + G - 8 level + frame.dy - h / 2 + K
 * </ul>
 *
 * <p>i, j: the cell relative to the view origin; xf, yf: the fine position; K = 72 for walkers, 80 for buildings and
 * features; G: the height of the ground inside the cell (groundOffset).
 */
public final class ViewRender {

  private ViewRender() {
  }

  /**
   * Logic units that start at the corner of the picture.
   */
  private static final PixelOffset NO_OFFSET = new PixelOffset(0, 0);

  /**
   * The walk sequence of a figure: one block of 5 entries (4 bytes) per direction.
   */
  private static final int DIRECTION_SEQUENCE_BYTES = 0x14;

  /**
   * The water and shore tiles below 0x10 lie at level 0; at a higher level the block 0x10 further is shown. The blocks
   * below 0x0F animate.
   */
  private static final int LOW_TILES = 0x10;

  private static final int RAISED_TILES_OFFSET = 0x10;
  private static final int WATER_ANIMATION_END = 0x0F;

  /**
   * EMSSPR picture of a Colosseum flag (descriptor 0x420).
   */
  public static final int COLOSSEUM_FLAG = 177;

  /**
   * One entry of the list of things to draw: which sprite, where on the screen, and how many of its rows are visible
   * (-1 = all; fewer for somebody who sinks).
   */
  public record Draw(int sprite, int x, int y, int visibleRows) {

    Draw(int sprite, int x, int y) {
      this(sprite, x, y, -1);
    }
  }

  /**
   * A figure on the picture that can be clicked with the query tool: the object, 'w' (walker) or 'h' (settlement), its
   * place in lo-res points and its height.
   */
  public record Anchor(Figure object, char kind, int x, int y, int height) {
  }

  /**
   * The pickable figures of one picture, in drawing order; carry = the original's frame variable for settlements (the
   * height of the last part that is not the flag, carried on from one settlement to the next).
   */
  public static final class Anchors {

    private int carry;
    private final List<Anchor> found = new ArrayList<>();

    public List<Anchor> getFound() {
      return found;
    }

    int getCarry() {
      return carry;
    }

    void setCarry(int carry) {
      this.carry = carry;
    }
  }

  // -- geometry --------------------------------------------------------------------
  /**
   * 0..7 = 45-degree sectors clockwise from north, from the movement vector at +14 / +16.
   */
  private static int getDirection(int velocityX, int velocityY) {
    if (velocityX == 0 && velocityY == 0) {
      return 0;
    }
    double angle = Math.atan2(velocityX, -velocityY) * (180.0 / Math.PI);
    angle = angle % 360.0;
    if (angle < 0) {
      angle += 360.0; // (never negative)
    }
    return (int) Math.floor(angle / 45.0) % 8;
  }

  private static final int[] DIAGONAL_TLBR = {1, 4, 11, 14};

  private static boolean isSplitTopLeftBottomRight(int shape) {
    for (final int diagonalShape : DIAGONAL_TLBR) {
      if (diagonalShape == shape) {
        return true;
      }
    }
    return false;
  }

  /**
   * G term: screen-y offset (logic units) of the ground at a fine position inside a cell.
   */
  public static int getGroundOffset(GameData gameData, Cell cell, int fineX, int fineY) {
    final int shape = TileShape.getCorners(gameData.getShape()[cell.getTile()]);
    final int topLeft = TileShape.getRaise(shape, TileShape.OWN_CORNER);
    final int topRight = TileShape.getRaise(shape, TileShape.RIGHT_CORNER);
    final int bottomRight = TileShape.getRaise(shape, TileShape.OPPOSITE_CORNER);
    final int bottomLeft = TileShape.getRaise(shape, TileShape.LOWER_CORNER);
    final double fractionX = fineX / 256.0;
    final double fractionY = fineY / 256.0;
    double elevation;
    if (shape == 5 || shape == 10) {
      int heightA;
      int heightB;
      double cornerAx;
      double cornerAy;
      double cornerBx;
      double cornerBy;
      if (fractionY <= fractionX && fractionX + fractionY <= 1) {
        heightA = topLeft;
        heightB = topRight;
        cornerAx = 0;
        cornerAy = 0;
        cornerBx = 1;
        cornerBy = 0;
      } else if (fractionY <= fractionX) {
        heightA = topRight;
        heightB = bottomRight;
        cornerAx = 1;
        cornerAy = 0;
        cornerBx = 1;
        cornerBy = 1;
      } else if (fractionX + fractionY > 1) {
        heightA = bottomRight;
        heightB = bottomLeft;
        cornerAx = 1;
        cornerAy = 1;
        cornerBx = 0;
        cornerBy = 1;
      } else {
        heightA = bottomLeft;
        heightB = topLeft;
        cornerAx = 0;
        cornerAy = 1;
        cornerBx = 0;
        cornerBy = 0;
      }
      final double determinant = (cornerBy - .5) * (cornerAx - .5) + (.5 - cornerBx) * (cornerAy - .5);
      final double weightA = ((cornerBy - .5) * (fractionX - .5) + (.5 - cornerBx) * (fractionY - .5)) / determinant;
      final double weightB = ((.5 - cornerAy) * (fractionX - .5) + (cornerAx - .5) * (fractionY - .5)) / determinant;
      elevation = heightA * weightA + heightB * weightB + 0.5 * (1 - weightA - weightB);
    } else if (isSplitTopLeftBottomRight(shape)) {
      if (fractionX >= fractionY) {
        elevation = topLeft + (topRight - topLeft) * fractionX + (bottomRight - topRight) * fractionY;
      } else {
        elevation = topLeft + (bottomRight - bottomLeft) * fractionX + (bottomLeft - topLeft) * fractionY;
      }
    } else {
      if (fractionX + fractionY < 1) {
        elevation = topLeft + (topRight - topLeft) * fractionX + (bottomLeft - topLeft) * fractionY;
      } else {
        elevation =
            bottomRight + (bottomLeft - bottomRight) * (1 - fractionX) + (topRight - bottomRight) * (1 - fractionY);
      }
    }
    return (int) Math.floor((fineX + fineY) / 32.0 - 8 * elevation);
  }

  // -- records ---------------------------------------------------------------------
  /**
   * Kinds drawn with their animation sequence (word +0x0A): extra y offset; -1 = not such a kind.
   */
  private static int getSequenceOffsetY(ObjectKind kind) {
    return switch (kind) {
      case PAPAL_MAGNET, BURNING_TREE, WHIRLWIND, FIRE_COLUMN, VOLCANO_BOMB, BASALT, NEUTRAL, FIRE_RAY -> 0;
      case TREE, ROCK, WALL_PIECE, WALL_RUBBLE, LAVA -> 8;
      case TIDAL_WAVE -> 12;
      default -> -1;
    };
  }

  /**
   * Kinds the original does not draw at all (earthquake cracks, fungus, volcano growth, ...).
   */
  static boolean isHiddenKind(ObjectKind kind) {
    return switch (kind) {
      case WHIRLPOOL, FUNGUS, UNDRAWN_2E, UNDRAWN_30, UNDRAWN_34 -> true;
      default -> false;
    };
  }

  static boolean isWalkState(ObjectState state) {
    return state == ObjectState.DECIDE
        || state == ObjectState.WALK
        || state == ObjectState.MEET
        || state == ObjectState.GO_TO_MAGNET
        || state == ObjectState.HERO_SEEK
        || state == ObjectState.HERO_CHASE
        || state == ObjectState.CHARMED;
  }

  private static boolean isPlainState(ObjectState state) {
    return switch (state) {
      case BURNING,
          ATTACK,
          STRUCK,
          CHARRED,
          BOUNCED,
          CONVERTED,
          AT_MAGNET,
          LAVA,
          PLAGUE_DEATH,
          HERO_DEATH,
          NEUTRAL_RUIN ->
          true;
      default -> false;
    };
  }

  static boolean isBuildingState(ObjectState state) {
    return state == ObjectState.SETTLEMENT || state == ObjectState.STRUCK_SETTLEMENT;
  }

  /**
   * States whose sequence comes from a per-class table in the code segment (null: none).
   */
  private static CodeTable getSequenceTable(ObjectState state) {
    return switch (state) {
      case WAIT -> CodeTable.WAIT_SEQUENCES;
      case WHIRLED -> CodeTable.WHIRLED_SEQUENCES;
      case DROWNING -> CodeTable.DROWN_SEQUENCES;
      case FIGHT_LOST -> CodeTable.FIGHT_LOST_SEQUENCES;
      case DROPPED -> CodeTable.DROPPED_SEQUENCES;
      case RECOVER -> CodeTable.RECOVER_SEQUENCES;
      case STARVED -> CodeTable.STARVED_SEQUENCES;
      case WHIRLPOOL_DEATH -> CodeTable.WHIRLPOOL_SEQUENCES;
      case CRACK_DEATH -> CodeTable.CRACK_SEQUENCES;
      case SWAMP_DEATH -> CodeTable.SWAMP_SEQUENCES;
      case FIGHT_WON -> CodeTable.FIGHT_WON_SEQUENCES;
      default -> null;
    };
  }

  /**
   * Is this a place in the animation sequences (each step has 4 bytes; 0: no picture)?
   */
  static boolean isSequenceStep(int place) {
    return place != 0 && place % 4 == 0;
  }

  /**
   * The sequence the object is drawn with, or null.
   */
  static ObjectSequence getObjectSequence(GameData gameData, GameObject object) {
    final ObjectKind kind = object.getKind();
    int dy = getSequenceOffsetY(kind);
    if (dy >= 0 && (!(object instanceof Figure) || kind == ObjectKind.NEUTRAL)) {
      if (kind == ObjectKind.BURNING_TREE && object.getSubtype() != 0) {
        dy = 8;
      }
      final int sequence = object.getAnimation();
      return isSequenceStep(sequence) ? new ObjectSequence(sequence, 72 + dy) : null;
    }
    if (object instanceof Figure figure && figure.isFigure()) {
      return getFigureSequence(gameData, figure);
    }
    return null;
  }

  /**
   * The sequence of a walker, settlement or hero by its state, or null.
   */
  public static ObjectSequence getFigureSequence(GameData gameData, Figure object) {
    final ObjectState state = object.getState();
    final int sequenceStep = object.getAnimation();
    final int subType = object.getSubtype();
    if (isBuildingState(state)) {
      return subType < gameData.getBuildingSequences().length
          ? new ObjectSequence(gameData.getBuildingSequences()[subType], 80)
          : null;
    }
    if (isWalkState(state)) {
      final Walker walker = object.getWalker();
      final int direction = getDirection(walker.getSignedVelocityX(), walker.getSignedVelocityY());
      int base;
      if (object.isFlag(ObjectFlag.HERO)) {
        base = gameData.getHeroSequences()[object.getHeroType().getNumber()];
      } else {
        base = gameData.getWalkerSequences()[object.getOwner() == 1 ? 1 : 2][object.getGraphicsClassLowByte() / 2 % 8];
      }
      return new ObjectSequence(Bits.unsignedWord(base + direction * DIRECTION_SEQUENCE_BYTES + sequenceStep), 72);
    }
    final CodeTable sequences = getSequenceTable(state);
    if (sequences != null && !object.isFlag(ObjectFlag.HERO)) {
      final int half = object.getOwner() == 1 ? 0 : 1; // deity 1 / everybody else
      final int graphicsClass = object.getGraphicsClassLowByte() / 2 % 8;
      final int base = gameData.getEntry(sequences, half, graphicsClass);
      return new ObjectSequence(Bits.unsignedWord(base + sequenceStep), 72);
    }
    if (isPlainState(state) || sequences != null) {
      return new ObjectSequence(sequenceStep, 72);
    }
    if (state == ObjectState.BURNING_SETTLEMENT || state == ObjectState.RUIN) {
      return new ObjectSequence(sequenceStep, 80);
    }
    return null; // (states 0, 0x10, 0x44: not drawn)
  }

  /**
   * The program's extensions of CellObjects: glow receives the glowing parts, glowHome is the deity whose settlements
   * glow softly (0: none), shift the screen offsets of moving records, flagPhase the flags' picture (null: tick &amp;
   * 1), feet receives for each picture where it stands (null: not needed), defenders who has no picture as that of the
   * attacker shows both, engine shows the land in 3D (null: none).
   */
  public record Extras(
      List<Glow> glow,
      int glowHome,
      java.util.Map<GameObject, PixelOffset> shift,
      Integer flagPhase,
      List<LandScene.Foot> feet,
      List<LandScene.Foot> defenders,
      LandEngine engine) {

    boolean isShownByEngine(Supplier<LandScene.Body> body) {
      return engine != null && engine.isModelled(body.get());
    }
  }

  /**
   * A part of the picture that is to glow (see Bloom): its entry in the drawing list and its kind ("fire", "lava",
   * "bolt", "home").
   */
  public record Glow(Draw draw, String kind) {
  }

  /**
   * The number of the block that shows a cell (water moves with waterStep, in waves across the view).
   */
  public static int getDisplayBlock(Cell cell, CellPlace place, int waterStep) {
    int block = cell.getTile();
    if (block < LOW_TILES && cell.getLevel() != 0) {
      block += RAISED_TILES_OFFSET;
    }
    if (block < WATER_ANIMATION_END) {
      int waterPhase = Math.floorMod(waterStep + place.getViewX() + place.getViewY(), 8); // (left of the map: negative)
      if (waterPhase != 0) {
        waterPhase++;
      }
      block += waterPhase * 16;
    }
    return block;
  }

  /**
   * One draw entry onto a picture (a sinking one: only its top part).
   */
  public static void drawPart(Picture target, Picture picture, Draw draw) {
    if (draw.visibleRows() >= 0) {
      target.blit(picture, draw.x(), draw.y(), 0, 0, picture.getWidth(), draw.visibleRows());
    } else {
      target.blit(picture, draw.x(), draw.y());
    }
  }

  /**
   * One figure at a given place (lo-res logic units), as the Colosseum shows the queried object: its frame chain, a
   * settlement's flag, the extra sequence of flag 0x10. Draws in 640 x 400 coordinates.
   */
  public static List<Draw> figureDraws(GameData gameData, Figure figure, LogicPoint place, int tick) {
    final PictureParts parts = new PictureParts(gameData, NO_OFFSET, tick % 2, null);
    final ObjectSequence sequence = getObjectSequence(gameData, figure);
    if (sequence != null) {
      final LogicPoint anchor = new LogicPoint(place.x(), place.y() + sequence.anchorOffset() - 72);
      if (figure.isFigure()) {
        parts.addFigure(figure, sequence.address(), anchor);
      } else {
        parts.addParts(sequence.address(), anchor);
      }
    }
    return parts.getDraws();
  }

  /**
   * A sequence entry drawn at a place (lo-res logic units), in 640 x 400 coordinates.
   */
  public static List<Draw> sequenceDraws(GameData gameData, int sequence, LogicPoint place) {
    final PictureParts parts = new PictureParts(gameData, NO_OFFSET, 0, null);
    parts.addParts(sequence, place);
    return parts.getDraws();
  }

  /**
   * (01BA:255C) The cells of the FULL SCREEN close-up in the original's drawing order: 18 times two lines of 10 cells,
   * each going (x + 1, y - 1); start (x0 - 8, y0 + 1).
   */
  public static List<CellPoint> getFullViewCells(int originX, int originY) {
    final List<CellPoint> draws = new ArrayList<>();
    int x = originX - 8;
    int y = originY + 1;
    for (int linePair = 0; linePair < 18; linePair++) {
      for (int step = 0; step < 10; step++) {
        draws.add(new CellPoint(x + step, y - step));
      }
      y++;
      for (int step = 0; step < 10; step++) {
        draws.add(new CellPoint(x + step, y - step));
      }
      x++;
    }
    return draws;
  }

  /**
   * What the close-up shows decides where the human may change the land: 0x01 for an own settlement with its flag, 0x02
   * for an own walker. Returns {_, flags of deity 1, flags of deity 2}.
   */
  public static int[] getViewLandFlags(GameData gameData, GameState gameState, List<CellPoint> cells) {
    final int[] flags = new int[3];
    for (final CellPoint cell : cells) {
      final int x = cell.x();
      final int y = cell.y();
      if (!(0 <= x && x < Position.MAP_CELLS && 0 <= y && y < Position.MAP_CELLS)) {
        continue;
      }
      GameObject object = gameState.getLandMap().getCell(y * Position.MAP_CELLS + x).getFirstObject();
      int guard = 0;
      while (object.isExisting() && guard < 64) {
        guard++;
        final int owner = object.getOwner();
        if (object instanceof Figure figure && figure.isFigure() && (owner == 1 || owner == 2)) {
          final ObjectState state = figure.getState();
          if (isWalkState(state) || state == ObjectState.DROWNING) {
            flags[owner] |= PictureParts.MARK_WALKER;
          } else if (state == ObjectState.SETTLEMENT) {
            final ObjectSequence drawnSequence = getObjectSequence(gameData, object);
            if (drawnSequence != null) {
              for (final FramePart part : gameData.getFrameParts(drawnSequence.address())) {
                if (part.sprite() == PictureParts.FLAG_SPRITE) {
                  flags[owner] |= PictureParts.MARK_SETTLEMENT;
                  break;
                }
              }
            }
          }
        }
        object = object.getNextInCell();
      }
    }
    return flags;
  }

  /**
   * The n x n cells of the normal close-up, row by row.
   */
  public static List<CellPoint> getViewCells(int originX, int originY, int cells) {
    final List<CellPoint> draws = new ArrayList<>();
    for (int viewY = 0; viewY < cells; viewY++) {
      for (int viewX = 0; viewX < cells; viewX++) {
        draws.add(new CellPoint(originX + viewX, originY + viewY));
      }
    }
    return draws;
  }
}
