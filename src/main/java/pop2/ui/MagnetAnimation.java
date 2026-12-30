package pop2.ui;

import pop2.logic.Bits;
import pop2.logic.CellPoint;
import pop2.logic.GameObject;
import pop2.logic.GameState;
import pop2.logic.ObjectKind;
import pop2.logic.Position;
import pop2.logic.Sequence;

/**
 * Turns the papal magnets in view.
 */
final class MagnetAnimation {

  /**
   * A sequence's entries are 4 bytes long (sprite word, offsets).
   */
  private static final int SEQUENCE_ENTRY_SIZE = 4;

  private final GameState gameState;
  private final WorldPictures pictures;
  private final MapView mapView;

  MagnetAnimation(GameState gameState, WorldPictures pictures, MapView mapView) {
    this.gameState = gameState;
    this.pictures = pictures;
    this.mapView = mapView;
  }

  /**
   * (01BA:0C4B) The papal magnet turns while it is drawn: each frame of the close-up moves its sequence pointer +0x0A
   * on by one entry; an entry whose first word is 0 or negative jumps back by that many bytes. Before that the pointer
   * is put back into the deity's range.
   */
  void step() {
    final byte[] sequences = pictures.getGameData().getSequences();
    for (final CellPoint cell : mapView.getViewCells()) {
      final int x = cell.x();
      final int y = cell.y();
      if (!(0 <= x && x < Position.MAP_CELLS && 0 <= y && y < Position.MAP_CELLS)) {
        continue;
      }
      GameObject object = gameState.getLandMap().getCell(y * Position.MAP_CELLS + x).getFirstObject();
      for (int guard = 0; object.isExisting() && guard < 64; guard++) {
        if (object.isKind(ObjectKind.PAPAL_MAGNET)) {
          int sequencePointer = object.getAnimation();
          final boolean deityOne = object.getOwner() == 1;
          final int first = deityOne ? Sequence.PAPAL_MAGNET_1 : Sequence.PAPAL_MAGNET_2;
          final int end = deityOne ? Sequence.PAPAL_MAGNET_2 : Sequence.PAPAL_MAGNET_2_END;
          if (Math.floorMod(sequencePointer, SEQUENCE_ENTRY_SIZE) != 0
              || !(first <= sequencePointer && sequencePointer < end)) {
            sequencePointer = first;
          }
          sequencePointer += SEQUENCE_ENTRY_SIZE;
          if (sequencePointer + 2 <= sequences.length) {
            final int entry = Bits.signedWordBigEndian(sequences, sequencePointer);
            if (entry <= 0) {
              sequencePointer = Bits.unsignedWord(sequencePointer + entry);
            }
          }
          object.setAnimation(sequencePointer);
        }
        object = object.getNextInCell();
      }
    }
  }
}
