package pop2.ui;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import pop2.logic.OffMapDebugNote;

/**
 * Problem reports in POPSAVE: NAME_BEFORE.GAM (the state before the tick, for repeating it) and NAME.TXT (what
 * happened). CRASH when a tick fails, OFF_MAP once when a figure stands outside the map.
 */
final class ProblemReports {

  /**
   * At most this many figures outside the map are listed.
   */
  private static final int MAX_LISTED = 20;

  private final Path gameDir;

  /**
   * Written at all (not in a headless run).
   */
  private boolean enabled = true;

  /**
   * The save game's name for the report.
   */
  private String savePath = "?";

  /**
   * OFF_MAP was written already.
   */
  private boolean offMapWritten;

  ProblemReports(Path gameDir) {
    this.gameDir = gameDir;
  }

  boolean isEnabled() {
    return enabled;
  }

  void setEnabled(boolean enabled) {
    this.enabled = enabled;
  }

  String getSavePath() {
    return savePath;
  }

  void setSavePath(String savePath) {
    this.savePath = savePath;
  }

  /**
   * A tick failed: CRASH with the stack trace.
   */
  void reportCrash(byte[] before, RuntimeException failure) {
    final StringWriter trace = new StringWriter();
    failure.printStackTrace(new PrintWriter(trace));
    writeReport("CRASH", before, trace.toString());
  }

  /**
   * Figures outside the map after a tick: OFF_MAP once, with the first of them; the list is emptied.
   */
  void reportOffMap(byte[] before, List<OffMapDebugNote> debugNotes) {
    if (debugNotes.isEmpty()) {
      return;
    }
    if (!offMapWritten) {
      final StringBuilder text = new StringBuilder("figures outside the map (object, record):\n");
      for (int index = 0; index < Math.min(MAX_LISTED, debugNotes.size()); index++) {
        if (index > 0) {
          text.append('\n');
        }
        text.append(String.format("0x%04X ", debugNotes.get(index).object()))
            .append(toHex(debugNotes.get(index).record()));
      }
      writeReport("OFF_MAP", before, text.toString());
      offMapWritten = true;
    }
    debugNotes.clear();
  }

  /**
   * POPSAVE/NAME_BEFORE.GAM and POPSAVE/NAME.TXT; nothing without a state before the tick; never fails itself.
   */
  private void writeReport(String name, byte[] before, String text) {
    if (before == null) {
      return;
    }
    try {
      final Path folder = gameDir.resolve("POPSAVE");
      Files.write(folder.resolve(name + "_BEFORE.GAM"), before);
      final int tick = new pop2.logic.GameState(before).getProgress().getShortTick();
      Files.writeString(
          folder.resolve(name + ".TXT"),
          "save game: " + savePath + "\ntick: " + tick + "\n\n" + text,
          StandardCharsets.UTF_8);
      System.out.println(pop2.text.Text.format("console.problem", name, name));
    } catch (IOException | RuntimeException failure) {
      // (never fails itself)
    }
  }

  private static String toHex(byte[] bytes) {
    final StringBuilder text = new StringBuilder();
    for (final byte value : bytes) {
      text.append(String.format("%02x", pop2.logic.Bits.unsignedByte(value)));
    }
    return text.toString();
  }
}
