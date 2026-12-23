package pop2.logic;

/**
 * The place where the game logic reports that something is to be heard. The logic does not know how sounds are played;
 * the interface listens and decides.
 */
public final class Sound {

  // sound numbers (named after what triggers them in the original)
  static final int WHIRLPOOL = 6;
  static final int QUAKE = 13;
  static final int QUAKE_HEAL = 15;
  static final int VOLCANO = 20;
  static final int ERUPTION = 21;
  static final int WIND = 25;
  static final int CRACK_DEATH = 40;
  static final int CHARMED = 41;
  static final int CONVERTED = 42;
  static final int SWAMP_DEATH = 43;
  static final int LAVA_DEATH = 44;
  static final int HERO = 52;

  /**
   * A game starts (and the result of a won level).
   */
  public static final int LEVEL_START = 47;

  /**
   * A level ends (lost: after the sounds are stopped).
   */
  public static final int LEVEL_END = 55;

  /**
   * The click of the game screen: panel buttons, element and effect icons, keys (01BA:1CC9 ff., 5FE2, 1C0E:000A).
   */
  public static final int CLICK = 57;

  private static Listener listener;

  private Sound() {
  }

  public static void setListener(Listener newListener) {
    Sound.listener = newListener;
  }

  /**
   * Runs the action without sounds (two-player game: ticks computed again after a rollback were heard already).
   */
  public static void runSilently(Runnable action) {
    final Listener kept = listener;
    listener = null;
    try {
      action.run();
    } finally {
      listener = kept;
    }
  }

  /**
   * A direct play.
   */
  public static void play(int sound) {
    if (listener != null) {
      listener.event("play", sound);
    }
  }

  /**
   * A request for this frame.
   */
  public static void request(int sound) {
    if (listener != null) {
      listener.event("request", sound);
    }
  }

  /**
   * Receives the sounds the game logic reports; set by the interface, which plays them.
   */
  public interface Listener {

    /**
     * kind: "play" (the original plays at once) or "request" (asked for this frame).
     */
    void event(String kind, int sound);
  }
}
