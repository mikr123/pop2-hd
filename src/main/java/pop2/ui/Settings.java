package pop2.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import pop2.gfx.LandLook;
import pop2.logic.Fixes;
import pop2.text.Text;

/**
 * The program's settings, switched in the game requester and GAME OPTIONS and kept in POPSAVE/PROTO.CFG: VIEW, BLOOM,
 * SMOOTH, POINTER, PC SPEED, TOOLTIPS, the active corrections and the language of the texts, whether the hi-res
 * pictures are shown, GPU ACCELERATED and the frame rate.
 */
public final class Settings {

  /**
   * The PC speed's limits: ticks per second at GAME SPEED 0.
   */
  private static final int MIN_TICKS_PER_SECOND = 1;

  private static final int MAX_TICKS_PER_SECOND = 60;

  /**
   * From this PC speed on one step in the developer view is 5 ticks per second.
   */
  private static final int FINE_SPEED_LIMIT = 5;

  /**
   * The frame rates offered (pictures per second; only those the screen reaches).
   */
  private static final int[] FRAME_RATES = {30, 60, 90, 120, 144};

  /**
   * The frame rate SCREEN: the screen's own refresh rate.
   */
  private static final int SCREEN_FRAME_RATE = 0;

  /**
   * The frame rate at start and the screen's rate when it is not known (JavaFX's own pulse).
   */
  public static final int DEFAULT_FRAME_RATE = 60;

  /**
   * A screen this much slower still counts as reaching a rate (59 Hz reported for 59.94 Hz).
   */
  private static final int SCREEN_RATE_TOLERANCE = 2;

  private ViewMode viewMode = ViewMode.ORIGINAL;
  private boolean smooth;

  /**
   * Bloom and tooltips are switches only while their feature exists (not with --no-bloom / --no-tooltips).
   */
  private boolean bloomAvailable;

  private boolean bloom;
  private boolean tooltipsAvailable;
  private boolean tooltips;

  /**
   * Hi-res pictures: a folder highres was found (not with --no-highres / --original).
   */
  private boolean highResAvailable;

  /**
   * The hi-res pictures are wanted (HIGHRES in PROTO.CFG; on unless switched off).
   */
  private boolean highRes = true;

  /**
   * GPU ACCELERATED: the window draws the pictures on the graphics card (GPU in PROTO.CFG; off unless switched on).
   */
  private boolean gpu;

  /**
   * LAND: the window has an engine for the looks in 3D.
   */
  private boolean land3dAvailable;

  /**
   * How the land is wanted (LAND3D in PROTO.CFG).
   */
  private LandLook landLook = LandLook.NATURAL;

  /**
   * DRAG LAND: a held mouse button levels the land it passes (DRAGLAND in PROTO.CFG; off unless switched on).
   */
  private boolean dragLand;

  /**
   * The frame rate: pictures per second the window draws at most, or SCREEN_FRAME_RATE (FPS in PROTO.CFG).
   */
  private int frameRate = DEFAULT_FRAME_RATE;

  /**
   * The screen's refresh rate (pictures per second).
   */
  private int screenRate = DEFAULT_FRAME_RATE;

  /**
   * The pointer is the system's mouse pointer (not drawn into the picture).
   */
  private boolean systemPointer;

  /**
   * The PC speed: ticks per second at GAME SPEED 0.
   */
  private int ticksPerSecond = 10;

  /**
   * POPSAVE/PROTO.CFG (null: not used, e.g. with --original or in tests).
   */
  private Path file;

  ViewMode getViewMode() {
    return viewMode;
  }

  public void setViewMode(ViewMode viewMode) {
    this.viewMode = viewMode;
  }

  void switchViewMode() {
    viewMode = viewMode.next();
  }

  boolean isSmooth() {
    return smooth;
  }

  public void setSmooth(boolean smooth) {
    this.smooth = smooth;
  }

  void switchSmooth() {
    smooth = !smooth;
  }

  boolean isBloomAvailable() {
    return bloomAvailable;
  }

  /**
   * Whether bloom can be switched at all; it starts switched on with it.
   */
  public void setBloomAvailable(boolean available) {
    bloomAvailable = available;
    bloom = available;
  }

  /**
   * Bloom is drawn: available and switched on.
   */
  boolean isBloomOn() {
    return bloomAvailable && bloom;
  }

  void switchBloom() {
    if (bloomAvailable) {
      bloom = !bloom;
    }
  }

  boolean isHighResAvailable() {
    return highResAvailable;
  }

  /**
   * Whether hi-res pictures were loaded; the switch keeps its value from PROTO.CFG.
   */
  void setHighResAvailable(boolean available) {
    highResAvailable = available;
  }

  /**
   * The hi-res pictures are shown: available and switched on.
   */
  boolean isHighResOn() {
    return highResAvailable && highRes;
  }

  void switchHighRes() {
    if (highResAvailable) {
      highRes = !highRes;
    }
  }

  /**
   * The pictures are drawn on the graphics card (in the window).
   */
  boolean isGpuOn() {
    return gpu;
  }

  void switchGpu() {
    gpu = !gpu;
  }

  void setLand3dAvailable(boolean available) {
    land3dAvailable = available;
  }

  boolean isLand3dAvailable() {
    return land3dAvailable;
  }

  /**
   * The land is drawn in 3D: available and switched on. It needs the graphics card, so it implies GPU ACCELERATED.
   */
  boolean isLand3dOn() {
    return getLandLook() != LandLook.CLASSIC;
  }

  LandLook getLandLook() {
    return land3dAvailable ? landLook : LandLook.CLASSIC;
  }

  void switchLandLook() {
    if (land3dAvailable) {
      landLook = landLook.next();
    }
  }

  /**
   * The land is levelled by dragging: only with a look in 3D, the classic one keeps to clicks.
   */
  boolean isDragLandOn() {
    return dragLand && isLand3dOn();
  }

  void switchDragLand() {
    if (isLand3dOn()) {
      dragLand = !dragLand;
    }
  }

  /**
   * The screen's refresh rate; a frame rate it does not reach becomes the fastest one it does.
   */
  public void setScreenRate(int rate) {
    screenRate = rate;
    if (frameRate != SCREEN_FRAME_RATE && !isReached(frameRate)) {
      frameRate = SCREEN_FRAME_RATE;
      for (final int offered : FRAME_RATES) {
        if (isReached(offered)) {
          frameRate = offered;
        }
      }
    }
  }

  private boolean isReached(int rate) {
    return rate <= screenRate + SCREEN_RATE_TOLERANCE;
  }

  /**
   * The pictures per second the window draws at most (SCREEN: the screen's rate).
   */
  public int getFramesPerSecond() {
    return frameRate == SCREEN_FRAME_RATE ? screenRate : Math.min(frameRate, screenRate + SCREEN_RATE_TOLERANCE);
  }

  /**
   * The next frame rate the screen reaches, after the fastest SCREEN, then the slowest again.
   */
  void switchFrameRate() {
    if (frameRate == SCREEN_FRAME_RATE) {
      frameRate = FRAME_RATES[0];
      return;
    }
    for (final int offered : FRAME_RATES) {
      if (offered > frameRate && isReached(offered)) {
        frameRate = offered;
        return;
      }
    }
    frameRate = SCREEN_FRAME_RATE;
  }

  /**
   * The frame rate as the game requester shows it: the number, or SCREEN with the screen's rate.
   */
  String getFrameRateText() {
    return frameRate == SCREEN_FRAME_RATE ? Text.format("req.frameRate.screen", screenRate) : String.valueOf(frameRate);
  }

  boolean isTooltipsAvailable() {
    return tooltipsAvailable;
  }

  /**
   * Whether tooltips can be switched at all; they start switched on with it.
   */
  public void setTooltipsAvailable(boolean available) {
    tooltipsAvailable = available;
    tooltips = available;
  }

  /**
   * Tooltips are shown: available and switched on.
   */
  public boolean isTooltipsOn() {
    return tooltipsAvailable && tooltips;
  }

  void switchTooltips() {
    if (tooltipsAvailable) {
      tooltips = !tooltips;
    }
  }

  public boolean isSystemPointer() {
    return systemPointer;
  }

  public void setSystemPointer(boolean systemPointer) {
    this.systemPointer = systemPointer;
  }

  public int getTicksPerSecond() {
    return ticksPerSecond;
  }

  void setTicksPerSecond(int ticksPerSecond) {
    this.ticksPerSecond = ticksPerSecond;
  }

  /**
   * Changes the PC speed by the given number of ticks per second, within 1 to 60.
   */
  public int changeTicksPerSecond(int change) {
    ticksPerSecond = Math.max(MIN_TICKS_PER_SECOND, Math.min(MAX_TICKS_PER_SECOND, ticksPerSecond + change));
    return ticksPerSecond;
  }

  /**
   * Page up / down in the developer view (step +1 / -1): in steps of 1, from 5 ticks per second on in steps of 5.
   */
  int stepTicksPerSecond(int step) {
    return changeTicksPerSecond(ticksPerSecond >= FINE_SPEED_LIMIT ? FINE_SPEED_LIMIT * step : step);
  }

  public void setFile(Path file) {
    this.file = file;
  }

  /**
   * Writes PROTO.CFG anew; nothing without a file.
   */
  void save() throws IOException {
    if (file == null) {
      return;
    }
    final StringBuilder text = new StringBuilder();
    text.append("VIEW=").append(viewMode.name()).append('\n');
    if (bloomAvailable) {
      text.append("BLOOM=").append(toOnOff(bloom)).append('\n');
    }
    text.append("SMOOTH=").append(toOnOff(smooth)).append('\n');
    text.append("POINTER=").append(systemPointer ? "SYSTEM" : "GAME").append('\n');
    text.append("PCSPEED=").append(ticksPerSecond).append('\n');
    if (tooltipsAvailable) {
      text.append("TOOLTIPS=").append(toOnOff(tooltips)).append('\n');
    }
    final StringBuilder fixes = new StringBuilder();
    for (final int number : Fixes.getActiveNumbers()) {
      fixes.append(fixes.length() == 0 ? "" : ",").append(number);
    }
    text.append("FIXES=").append(fixes.length() == 0 ? "NONE" : fixes).append('\n');
    text.append("LANG=").append(Text.getLanguage().getCode()).append('\n'); // (the language of the texts)
    text.append("HIGHRES=").append(toOnOff(highRes)).append('\n'); // (hi-res pictures shown)
    text.append("GPU=").append(toOnOff(gpu)).append('\n'); // (drawn on the graphics card)
    text.append("LAND3D=").append(landLook.getCode()).append('\n');
    text.append("DRAGLAND=").append(toOnOff(dragLand)).append('\n');
    text.append("FPS=").append(frameRate == SCREEN_FRAME_RATE ? "SCREEN" : String.valueOf(frameRate)).append('\n');
    Files.writeString(file, text.toString());
  }

  /**
   * FPS in PROTO.CFG: SCREEN or one of the frame rates offered (else the rate stays).
   */
  private static int parseFrameRate(String value, int current) {
    if (value.equals("SCREEN")) {
      return SCREEN_FRAME_RATE;
    }
    for (final int offered : FRAME_RATES) {
      if (value.equals(String.valueOf(offered))) {
        return offered;
      }
    }
    return current;
  }

  private static String toOnOff(boolean on) {
    return on ? "ON" : "OFF";
  }

  /**
   * Reads PROTO.CFG at start (with the extensions only); the corrections only when no --fix / --nofix / --all-fixes was
   * given (takeFixes); POINTER only without --no-system-pointer (takePointer).
   */
  public void load(boolean takeFixes, boolean takePointer) {
    if (file == null || !Files.exists(file)) {
      return;
    }
    final List<String> lines;
    try {
      lines = Files.readAllLines(file);
    } catch (IOException failure) {
      return;
    }
    for (final String line : lines) {
      final String entry = line.strip();
      final int equals = entry.indexOf('=');
      if (equals >= 0) {
        applySetting(entry.substring(0, equals), entry.substring(equals + 1), takeFixes, takePointer);
      }
    }
  }

  private void applySetting(String key, String value, boolean takeFixes, boolean takePointer) {
    final boolean on = !value.equals("OFF");
    switch (key) {
      case "VIEW" -> {
        final ViewMode named = ViewMode.of(value);
        if (named != null) {
          viewMode = named;
        }
      }
      case "BLOOM" -> bloom = bloomAvailable && on;
      case "POINTER" -> {
        if (takePointer) {
          systemPointer = !value.equals("GAME");
        }
      }
      case "SMOOTH" -> smooth = on;
      case "HIGHRES" -> highRes = on;
      case "GPU" -> gpu = on;
      case "LAND3D" -> landLook = LandLook.ofCode(value);
      case "DRAGLAND" -> dragLand = value.equals("ON");
      case "FPS" -> frameRate = parseFrameRate(value, frameRate);
      case "TOOLTIPS" -> tooltips = tooltipsAvailable && on;
      case "PCSPEED" -> {
        if (!value.isEmpty() && value.chars().allMatch(Character::isDigit)) {
          ticksPerSecond = Math.max(MIN_TICKS_PER_SECOND, Math.min(MAX_TICKS_PER_SECOND, Integer.parseInt(value)));
        }
      }
      case "FIXES" -> {
        if (takeFixes) {
          Fixes.setActive(value.equals("NONE") ? Set.of() : Fixes.parse(value));
        }
      }
      default -> {}
    }
  }
}
