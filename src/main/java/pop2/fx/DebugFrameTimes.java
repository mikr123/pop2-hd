package pop2.fx;

import java.lang.management.ManagementFactory;

/**
 * Debugging aid: measures the window's pictures for the status line, to compare GPU ACCELERATED on and off: pictures
 * per second, the time per picture to draw (or note) it and to show it (on the JavaFX thread; the graphics card's own
 * work runs on JavaFX's render thread and shows in the pictures per second), the process' load of the processor (all
 * cores together), how many pictures the graphics card drew and which way JavaFX draws (Direct3D, OpenGL, Metal or
 * software: without a graphics card GPU ACCELERATED only costs).
 */
final class DebugFrameTimes {

  private static final long NANOS_PER_SECOND = 1_000_000_000L;
  private static final double NANOS_PER_MILLISECOND = 1e6;
  private static final int PERCENT = 100;

  /**
   * -Dpop2.debugFrameLog=true: each line also to the console, with the time, to find the phases of a run in a log.
   */
  private static final boolean LOG_TO_CONSOLE = Boolean.getBoolean("pop2.debugFrameLog");

  /**
   * The process' load of the processor (null: this Java has no such measure).
   */
  private final com.sun.management.OperatingSystemMXBean processorLoad = findProcessorLoad();

  private long measureStartNanos;
  private int pictures;

  /**
   * Frames in which a picture was drawn anew (the others looked the same and were left).
   */
  private int newPictures;

  private long drawNanos;
  private long showNanos;
  private int shownPictures;
  private int gpuPictures;

  private String line = "";

  /**
   * How JavaFX draws (its graphics pipeline), found once in the first line (JavaFX runs then).
   */
  private String pipeline;

  /**
   * The name of JavaFX's graphics pipeline (internal class com.sun.prism.GraphicsPipeline, read by reflection: "?" when
   * it cannot be read).
   */
  private static String findPipeline() {
    try {
      final Object found = Class.forName("com.sun.prism.GraphicsPipeline").getMethod("getPipeline").invoke(null);
      if (found == null) {
        return "?";
      }
      return switch (found.getClass().getSimpleName()) {
        case "D3DPipeline" -> "Direct3D";
        case "ES2Pipeline" -> "OpenGL";
        case "MTLPipeline" -> "Metal";
        case "SWPipeline" -> pop2.text.Text.get("status.frames.software");
        default -> found.getClass().getSimpleName();
      };
    } catch (final ReflectiveOperationException | LinkageError | RuntimeException hidden) {
      return "?"; // (the class is not reachable, e.g. JavaFX as modules)
    }
  }

  private static com.sun.management.OperatingSystemMXBean findProcessorLoad() {
    try {
      return ManagementFactory.getPlatformMXBean(com.sun.management.OperatingSystemMXBean.class);
    } catch (final LinkageError | RuntimeException missing) {
      return null; // (a Java runtime without jdk.management)
    }
  }

  /**
   * One of the pictures shown in this frame: drawn by the graphics card or not.
   */
  void countShownPicture(boolean byGpu) {
    shownPictures++;
    if (byGpu) {
      gpuPictures++;
    }
  }

  /**
   * One frame done: its times for drawing and showing, whether a picture was drawn anew; once a second the line is made
   * anew.
   */
  void addFrame(long nowNanos, long frameDrawNanos, long frameShowNanos, boolean gpuSwitchedOn, boolean drawnAnew) {
    if (measureStartNanos == 0) {
      measureStartNanos = nowNanos;
      return;
    }
    pictures++;
    if (drawnAnew) {
      newPictures++;
    }
    drawNanos += frameDrawNanos;
    showNanos += frameShowNanos;
    final long elapsed = nowNanos - measureStartNanos;
    if (elapsed < NANOS_PER_SECOND) {
      return;
    }
    final double load = processorLoad == null ? -1 : processorLoad.getProcessCpuLoad();
    if (pipeline == null) {
      pipeline = findPipeline();
    }
    line =
        pop2.text.Text.format(
            "status.frames",
            Math.round(pictures * (double) NANOS_PER_SECOND / elapsed),
            Math.round(newPictures * (double) NANOS_PER_SECOND / elapsed),
            drawNanos / NANOS_PER_MILLISECOND / pictures,
            showNanos / NANOS_PER_MILLISECOND / pictures,
            load < 0 ? "?" : String.valueOf(Math.round(load * PERCENT)),
            gpuSwitchedOn
                ? pop2.text.Text.format(
                    "status.frames.gpu", shownPictures == 0 ? 0 : PERCENT * gpuPictures / shownPictures)
                : pop2.text.Text.get("status.frames.cpu"),
            pipeline);
    if (LOG_TO_CONSOLE) {
      System.out.println(java.time.LocalTime.now().withNano(0) + line);
    }
    measureStartNanos = nowNanos;
    pictures = 0;
    newPictures = 0;
    drawNanos = 0;
    showNanos = 0;
    shownPictures = 0;
    gpuPictures = 0;
  }

  /**
   * The measures of the last second for the status line ("" in the first second).
   */
  String getLine() {
    return line;
  }
}
