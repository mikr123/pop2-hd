package pop2.logic;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Everything a deity can order: raising and lowering land, the effects, the heroes, the behaviour of the people, the
 * tools of the paint mode. The human's clicks, the computer deity, the scenario list and the other computer of a
 * two-player game all act through these commands only.
 *
 * <p>The commands of the game (command slot 0xB3B0 etc.; the number is even). Most of them are also the tool of the
 * human deity (0xB37C) while it is chosen.
 */
public enum Command {

  /**
   * A code that is no known command.
   */
  UNKNOWN(-1),
  NONE(0),
  RAISE(2),
  LOWER(4),
  FIRE_COLUMN(6, "fire column", Billing.ALWAYS),
  PAPAL_MAGNET(8, "papal magnet", Billing.SUCCESS),
  QUERY(12),
  SETTLE(14, "mode settle", Billing.FREE),
  GO_TO_MAGNET(16, "mode go to magnet", Billing.FREE),
  JOIN(18, "mode join", Billing.FREE),
  FIGHT(20, "mode fight", Billing.FREE),
  WHIRLWIND(22, "whirlwind", Billing.ALWAYS),
  WHIRLPOOL(24, "whirlpool", Billing.ALWAYS),
  FUNGUS(26, "fungus", Billing.ALWAYS),
  CLOUD(28, "storm cloud", Billing.FREE),
  LIGHTNING(30, "lightning", Billing.ALWAYS),
  /**
   * The cloud (and the lightning) is let go.
   */
  CLOUD_END(32, "cloud end", Billing.FREE),
  WALL(34, "city wall", Billing.SUCCESS),
  PERSEUS(36, "Perseus", Billing.SUCCESS),
  FIRE_RAIN(38, "fire rain", Billing.SUCCESS),
  EARTHQUAKE(40, "earthquake", Billing.ALWAYS),
  ROAD(42, "road", Billing.ALWAYS),
  ROAD_REMOVE(44, "road removal", Billing.FREE),
  TREES(46, "trees", Billing.SUCCESS),
  BATHOLITH(48, "batholith", Billing.SUCCESS),
  /**
   * The Batholith a second time while the first one rises.
   */
  BATHOLITH_2(50, "batholith", Billing.SUCCESS),
  FONTS(52, "baptismal fonts", Billing.ALWAYS),
  SWAMP(54, "swamp", Billing.ALWAYS),
  TIDAL_WAVE(56, "tidal wave", Billing.ALWAYS),
  ADONIS(58, "Adonis", Billing.SUCCESS),
  HERACLES(60, "Heracles", Billing.SUCCESS),
  VOLCANO(62, "volcano", Billing.SUCCESS),
  STORM(64, "storm", Billing.SUCCESS),
  ODYSSEUS(66, "Odysseus", Billing.SUCCESS),
  ACHILLES(68, "Achilles", Billing.SUCCESS),
  HELEN(70, "Helen", Billing.SUCCESS),
  ARMAGEDDON(72, "Armageddon", Billing.SUCCESS),
  BASALT(74, "basalt", Billing.SUCCESS),
  WIND(76, "wind", Billing.ALWAYS),
  PLAGUE(78, "plague", Billing.SUCCESS),
  FLOWERS(80, "flowers", Billing.ALWAYS),
  PAINT_BLUE_WALKER(82, "blue man", Billing.FREE),
  PAINT_RED_WALKER(84, "red man", Billing.FREE),
  PLANT_TREE(86, "plant tree", Billing.FREE),
  PAINT_ROCK(88, "rock", Billing.FREE),
  /**
   * The six neutral creatures (NeutralType 2 - 12).
   */
  NEUTRAL_CRACKS_LAND(90, "neutral cracker", Billing.FREE),
  NEUTRAL_LOWERS_LAND(92, "neutral digger", Billing.FREE),
  NEUTRAL_RAISES_WHIRLWINDS(94, "neutral whirler", Billing.FREE),
  NEUTRAL_PLANTS_TREES(96, "neutral planter", Billing.FREE),
  NEUTRAL_RAISES_FIRE(98, "neutral burner", Billing.FREE),
  NEUTRAL_SPREADS_DEATH(100, "neutral reaper", Billing.FREE),
  PAINT_REMOVE(102, "remove", Billing.FREE),
  NEW_MAP(106, "new map", Billing.FREE),
  ADD_MANA(120, "add mana", Billing.FREE),
  LANDSCAPE(122, "landscape", Billing.FREE),
  FIRE_BURST(126, "fire burst", Billing.SUCCESS);

  /**
   * The command number.
   */
  private final int code;

  /**
   * The name in the command log; null: no command the executor carries out.
   */
  private final String logName;

  /**
   * When the command is paid for (bug list points 8, 12, 23, 25, 33); null with logName.
   */
  private final Billing billing;

  Command(int code) {
    this(code, null, null);
  }

  Command(int code, String logName, Billing billing) {
    this.code = code;
    this.logName = logName;
    this.billing = billing;
  }

  /**
   * Whether the command executor carries this command out (raise and lower go their own way).
   */
  public boolean isEffect() {
    return logName != null;
  }

  /**
   * The name in the command log; null for a command that is no effect.
   */
  public String getLogName() {
    return logName;
  }

  /**
   * When the command is paid for; null for a command that is no effect.
   */
  public Billing getBilling() {
    return billing;
  }

  /**
   * The command that sets neutral creature number `index` (0 cracks the land ... 5 spreads death) on the map.
   */
  public static Command ofNeutralCreature(int index) {
    return of(NEUTRAL_CRACKS_LAND.code + 2 * index);
  }

  /**
   * All effect commands, by number.
   */
  public static List<Command> getEffects() {
    final List<Command> commands = new ArrayList<>();
    for (final Command command : values()) {
      if (command.isEffect()) {
        commands.add(command);
      }
    }
    commands.sort(Comparator.comparingInt(command -> command.code));
    return commands;
  }

  /**
   * The command with this number, UNKNOWN for any other.
   */
  public static Command of(int code) {
    for (final Command command : values()) {
      if (command.code == code) {
        return command;
      }
    }
    return UNKNOWN;
  }

  public int getCode() {
    return code;
  }
}
