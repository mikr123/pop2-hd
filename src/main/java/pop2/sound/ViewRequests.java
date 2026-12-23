package pop2.sound;

import java.util.ArrayList;
import java.util.List;
import pop2.gfx.GameData;
import pop2.gfx.ObjectSequence;
import pop2.gfx.ViewRender;
import pop2.logic.Bits;
import pop2.logic.CellPoint;
import pop2.logic.CodeTable;
import pop2.logic.Effect;
import pop2.logic.Figure;
import pop2.logic.GameObject;
import pop2.logic.GameState;
import pop2.logic.ObjectFlag;
import pop2.logic.ObjectKind;
import pop2.logic.ObjectState;
import pop2.logic.Sequence;

/**
 * The sounds of the sprites on the close-up view.
 *
 * <p>Every animated sprite the original draws requests the sound number stored with its current animation frame (second
 * word of the frame entry in HSEQ.ANI, 1..57), if its animation pointer is a multiple of 4 (01BA:0F95). Drawn are:
 * every record linked into a cell of the close-up (the 8 x 8 cells from 0xB370, or the cells of FULL SCREEN / the big
 * table) and, in the normal layout, the figure shown in the Colosseum (0xB364) wherever it is. A storm cloud (kind
 * 0x36) with an active strike also draws its lightning column (sound 8) and the strike's splash (+0x1A); a kind-0x2A
 * sky record always draws a column (sound 8). People and houses (kinds 2-0x12) are drawn by their state (01BA:07FB): a
 * house (state 6) requests nothing but its plague overlay; a burning house (0x1E) the overlay and +0x0A; walking states
 * the overlay and the direction sequence; states 0, 0x10, 0x44, 0x48 nothing.
 */
public final class ViewRequests {

  private static final int LIGHTNING = 8;
  private final GameState gameState;
  private final byte[] sequences;
  private final GameData gameData;
  private final List<Integer> out = new ArrayList<>();

  private ViewRequests(GameState gameState, GameData gameData) {
    this.gameState = gameState;
    this.gameData = gameData;
    sequences = gameData.getSequences();
  }

  /**
   * The requests of one frame. cells: the cells seen (null: the 8 x 8 close-up from 0xB370); colosseum: the figure of
   * the Colosseum is drawn (normal layout, not in the paint mode).
   */
  public static List<Integer> collectRequests(
      GameState gameState, GameData gameData, List<CellPoint> cells, boolean colosseum) {
    final ViewRequests requests = new ViewRequests(gameState, gameData);
    requests.collectCells(cells, colosseum);
    return requests.out;
  }

  private void requestFromStep(int address) {
    if (address != 0 && address % 4 == 0 && address + 4 <= sequences.length) {
      final int sound = Bits.wordBigEndian(sequences, address + 2);
      if (0 < sound && sound < SoundBank.SOUND_COUNT) {
        out.add(sound);
      }
    }
  }

  private static boolean isOverlayState(ObjectState state) {
    return switch (state) {
      case DECIDE, WALK, MEET, GO_TO_MAGNET, HERO_SEEK, HERO_CHASE, CHARMED, SETTLEMENT, STRUCK_SETTLEMENT -> true;
      default -> false;
    };
  }

  private static boolean isWithoutSprite(ObjectKind kind) {
    return switch (kind) {
      case TREE, ROCK, WHIRLPOOL, FUNGUS, UNDRAWN_2E, UNDRAWN_30, UNDRAWN_34 -> true;
      default -> false;
    };
  }

  private void requestFigure(Figure object) {
    final ObjectState state = object.getState();
    if (state == ObjectState.NONE
        || state == ObjectState.DEFEND
        || state == ObjectState.NEUTRAL
        || state == ObjectState.INVISIBLE) {
      return;
    }
    if (isOverlayState(state) && object.isFlag(ObjectFlag.OVERLAY)) {
      requestFromStep(object.getOverlaySequence()); // (plague overlay)
    }
    if (state == ObjectState.SETTLEMENT) {
      return;
    }
    if (state == ObjectState.STRUCK_SETTLEMENT) {
      requestFromStep(object.getAnimation());
      return;
    }
    final ObjectSequence sequence = ViewRender.getFigureSequence(gameData, object);
    if (sequence != null) {
      requestFromStep(sequence.address());
    }
  }

  private void requestRecord(GameObject object) {
    final ObjectKind kind = object.getKind();
    if (object instanceof Figure figure && figure.isFigure()) {
      requestFigure(figure);
      return;
    }
    if (isWithoutSprite(kind)) {
      return;
    }
    if (object instanceof Effect storm && kind == ObjectKind.STORM_CLOUD) {
      if (storm.getTimer() != 0) {
        out.add(LIGHTNING);
      }
      requestFromStep(storm.getImpactAnimation());
    } else if (kind == ObjectKind.LIGHTNING) {
      out.add(LIGHTNING);
    }
    requestFromStep(object.getAnimation());
  }

  private void collectCells(List<CellPoint> cells, boolean colosseum) {
    List<CellPoint> seen = cells;
    if (seen == null) {
      final int viewX = gameState.getScreen().getViewX();
      final int viewY = gameState.getScreen().getViewY();
      seen = new ArrayList<>();
      for (int y = viewY; y < viewY + 8; y++) {
        for (int x = viewX; x < viewX + 8; x++) {
          seen.add(new CellPoint(x, y));
        }
      }
    }
    for (final CellPoint cell : seen) { // the records linked into the cells of the close-up
      if (!(0 <= cell.x() && cell.x() < 64 && 0 <= cell.y() && cell.y() < 64)) {
        continue;
      }
      GameObject object = gameState.getLandMap().getCell(cell.y() * 64 + cell.x()).getFirstObject();
      int count = 0;
      while (object.isExisting() && count < 400) {
        requestRecord(object);
        object = object.getNextInCell();
        count++;
      }
    }
    if (colosseum
        && gameState.getScreen().getShownFigure() instanceof Figure queried // the figure in the colosseum
        && queried.isExisting()
        && queried.getOwner() != 0) {
      final ObjectKind kind = queried.getKind();
      if (queried.isFigure()) {
        requestFigure(queried); // (01BA:5811, the same drawing)
        requestFromStep(
            Bits.unsignedWord(
                gameData.getEntry(CodeTable.WEAPON_SEQUENCE, queried.getStrength())
                    + Sequence.WEAPONS)); // (01BA:5823) weapon
      } else {
        requestFromStep(queried.getAnimation());
      }
    }
  }
}
