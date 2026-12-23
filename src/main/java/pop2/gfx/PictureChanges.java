package pop2.gfx;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * GPU ACCELERATED: the changes of a picture's points (shared by the picture and its views). The version counts every
 * change, so that the graphics card knows when a picture it keeps has to be loaded anew. The waiting notes are those
 * that draw the picture and are not drawn yet: before the points change, they get a copy of the picture as it is (drawn
 * later, they show it as it was when they were noted).
 */
final class PictureChanges {

  private int version;
  private final Deque<DrawCommand> waitingNotes = new ArrayDeque<>();

  int getVersion() {
    return version;
  }

  void countUp() {
    version++;
  }

  boolean isWaitedFor() {
    return !waitingNotes.isEmpty();
  }

  void addWaitingNote(DrawCommand command) {
    waitingNotes.add(command);
  }

  void removeWaitingNote(DrawCommand command) {
    waitingNotes.removeFirstOccurrence(command);
  }

  /**
   * The waiting notes, handed over (none wait any more).
   */
  Deque<DrawCommand> takeWaitingNotes() {
    final Deque<DrawCommand> taken = new ArrayDeque<>(waitingNotes);
    waitingNotes.clear();
    return taken;
  }
}
