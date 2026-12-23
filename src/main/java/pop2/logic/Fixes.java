package pop2.logic;

import java.util.BitSet;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import pop2.text.Text;

/**
 * Switchable corrections of the original's bugs (numbered as in the project's bug list). With nothing active the game
 * behaves like the original; the verification always runs so. Ten faults are always corrected: a storm (15) and a fire
 * rain (77) that are free when the effect table gets full (WeatherEffects.castStorm, VolcanoEffects.castFireRain), big
 * troops that die at once in water and lava (Hazards.drown, 17) or after a lightning (Disasters.takeStruckLoss, 70) and
 * that a city wall stops (Walkers.getPassability, 78), the vents of a volcano (VolcanoEffects.spitVolcanicBombs, 40),
 * the divide error in the score (Game.createLevelResult, 42), the check before a change of the land
 * (World.isLandBlocked, 51), a storm cloud blown off the map (WeatherEffects.findCloud, 75) and a walker or a creature
 * in the former place of a hero (Figure.setFlags, 76).
 */
public final class Fixes {

  /**
   * The numbers in the bug list that have a correction (short title, title and description: pop2.text.Text, keys
   * fix.N.menu in the game's font, fix.N.title, fix.N.text).
   */
  private static final Set<Integer> MENU =
      Collections.unmodifiableSet(
          new TreeSet<>(
              Set.of(2, 8, 12, 18, 24, 25, 26, 29, 33, 39, 46, 48, 49, 52, 53, 55, 57, 59, 60, 64, 67, 68, 72)));

  /**
   * Corrections the program uses unless started with --original. The verification runs (DebugHashRun) start without
   * corrections; the program (pop2.fx.StartOptions) switches these on.
   */
  private static final Set<Integer> DEFAULT_ON = Set.of(18, 26, 33, 39, 46, 55, 67, 68);

  /**
   * The active corrections, one bit per number.
   */
  private static final BitSet ACTIVE = new BitSet();

  private Fixes() {
  }

  public static boolean isActive(int number) {
    return number >= 0 && ACTIVE.get(number);
  }

  public static void setActive(Iterable<Integer> numbers) {
    ACTIVE.clear();
    for (final int number : numbers) {
      if (MENU.contains(number)) {
        ACTIVE.set(number);
      }
    }
  }

  /**
   * All corrections, in order.
   */
  public static Set<Integer> getMenuNumbers() {
    return MENU;
  }

  /**
   * The description of a correction in the current language (pop2.text.Text).
   */
  public static String getDescription(int number) {
    return MENU.contains(number) ? Text.get("fix." + number + ".text") : "";
  }

  /**
   * The title of a correction in the current language.
   */
  public static String getTitle(int number) {
    return MENU.contains(number) ? Text.get("fix." + number + ".title") : "";
  }

  /**
   * "46,52" / "all" / "" -> the numbers.
   */
  public static Set<Integer> parse(String spec) {
    final String text = spec == null ? "" : spec.strip().toLowerCase();
    if (text.isEmpty()) {
      return Set.of();
    }
    if (text.equals("all")) {
      return getMenuNumbers();
    }
    final Set<Integer> numbers = new TreeSet<>();
    for (final String part : text.replace(" ", "").split(",")) {
      if (!part.isEmpty()) {
        numbers.add(Integer.parseInt(part));
      }
    }
    return numbers;
  }

  /**
   * One entry per correction: [x] for active, number, title, description.
   */
  public static String describe() {
    final StringBuilder text = new StringBuilder();
    for (final int number : MENU) {
      if (!text.isEmpty()) {
        text.append('\n');
      }
      text.append(
          Text.format("fixes.list", isActive(number) ? "x" : " ", number, getTitle(number), getDescription(number)));
    }
    return text.toString();
  }

  /**
   * The active corrections in ascending order.
   */
  public static Set<Integer> getActiveNumbers() {
    final Set<Integer> numbers = new TreeSet<>();
    ACTIVE.stream().forEach(numbers::add);
    return Collections.unmodifiableSet(numbers);
  }

  public static Set<Integer> getDefaultOn() {
    return DEFAULT_ON;
  }
}
