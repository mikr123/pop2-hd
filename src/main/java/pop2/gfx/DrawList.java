package pop2.gfx;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.IntStream;

/**
 * What was drawn on a surface, in order: for the graphics card (GPU ACCELERATED), or to be drawn here in bands on all
 * cores. Whoever needs the surface's points gets the notes drawn on the surface itself ({@link #drawHere}); from then
 * on the picture is drawn there at once.
 */
public final class DrawList {

  /**
   * Drawn in bands: at least this many rows per band, at most this many bands per processor core (more bands than cores
   * share the work better: some bands have more to draw).
   */
  private static final int MIN_BAND_ROWS = 16;

  private static final int BANDS_PER_CORE = 4;

  private final List<DrawCommand> commands = new ArrayList<>();
  private boolean active;

  /**
   * Noted for the graphics card (else to be drawn here in bands).
   */
  private boolean forGpu;

  DrawList() {
  }

  /**
   * The surface's version when the notes began.
   */
  private int startVersion;

  /**
   * A new picture: no notes, noting (for the graphics card or for the bands); version: the surface's version now.
   */
  void restart(boolean newForGpu, int version) {
    clear();
    active = true;
    forGpu = newForGpu;
    startVersion = version;
  }

  int getStartVersion() {
    return startVersion;
  }

  void clear() {
    for (final DrawCommand command : commands) {
      command.release();
    }
    commands.clear();
  }

  void add(DrawCommand command) {
    commands.add(command);
  }

  boolean isActive() {
    return active;
  }

  boolean isForGpu() {
    return forGpu;
  }

  /**
   * The notes drawn on the surface itself (innerRows: its inner height); noting ends for this picture. Notes that can
   * be drawn in bands are drawn so on all cores, in runs between the others (the same points as one after the other).
   */
  void drawHere(int innerRows) {
    active = false;
    final int bands = Math.min(innerRows / MIN_BAND_ROWS, BANDS_PER_CORE * Runtime.getRuntime().availableProcessors());
    int start = 0;
    while (start < commands.size()) {
      int end = start;
      while (end < commands.size() && commands.get(end).isBandable()) {
        end++;
      }
      if (end == start) {
        commands.get(start).drawHere();
        start++;
        continue;
      }
      final List<DrawCommand> run = commands.subList(start, end);
      if (bands < 2 || run.size() < 2) {
        run.forEach(DrawCommand::drawHere);
      } else {
        run.forEach(DrawCommand::prepare);
        IntStream.range(0, bands)
            .parallel()
            .forEach(
                band -> {
                  final int fromRow = innerRows * band / bands;
                  final int toRow = innerRows * (band + 1) / bands;
                  for (final DrawCommand command : run) {
                    command.drawRows(fromRow, toRow);
                  }
                });
      }
      start = end;
    }
    clear();
  }

  public List<DrawCommand> getCommands() {
    return Collections.unmodifiableList(commands);
  }

  /**
   * Do the notes draw the same as an earlier picture's notes (in the same order)?
   */
  public boolean isSameDrawing(List<DrawCommand> earlier) {
    if (earlier == null || earlier.size() != commands.size()) {
      return false;
    }
    for (int index = 0; index < commands.size(); index++) {
      if (!commands.get(index).isSameAs(earlier.get(index))) {
        return false;
      }
    }
    return true;
  }

  /**
   * Does the first note set every point of the surface (the picture does not depend on what was there)?
   */
  public boolean isCoveringAll() {
    return !commands.isEmpty() && commands.get(0).isCoveringAll();
  }

  /**
   * The notes are not drawn (the surface already shows what they draw); noting ends for this picture.
   */
  void dropWithoutDrawing() {
    active = false;
    clear();
  }
}
