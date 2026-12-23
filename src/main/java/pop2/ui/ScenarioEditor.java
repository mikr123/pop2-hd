package pop2.ui;

import pop2.logic.Bits;
import pop2.logic.Command;
import pop2.logic.Game;
import pop2.logic.GameState;
import pop2.logic.Scenario;
import pop2.logic.ScenarioEvent;
import pop2.text.Text;

/**
 * Lets the player change the scenario list, the commands that happen by themselves at a certain tick, in the palette of
 * the paint mode: an entry of the list at 0x4FDA (tick, command, x, y), back / on, and a field to type a number into
 * (the game stands still meanwhile and the keys go there). The original has it but cannot reach it; correction 67 opens
 * it.
 */
final class ScenarioEditor {

  /**
   * The palette's hotspots of the editor (125C:0935, jump table entries 11-16).
   */
  private static final int ENTRY_BACK = 11;

  private static final int ENTRY_ON = 12;
  private static final int FIELD_TIME = 13;
  private static final int FIELD_COMMAND = 14;
  private static final int FIELD_X = 15;

  /**
   * The numbers of an entry that can be typed in, with how many digits each takes.
   */
  enum Field {

    TIME(5),
    COMMAND(3),
    X(3),
    Y(3);

    private final int digits;

    Field(int digits) {
      this.digits = digits;
    }

    private int getDigits() {
      return digits;
    }
  }

  private final GameState gameState;
  private int entry;

  /**
   * The field being typed into (null: none).
   */
  private Field field;

  private String text = "";

  ScenarioEditor(GameState gameState) {
    this.gameState = gameState;
  }

  int getEntry() {
    return entry;
  }

  ScenarioEvent getEvent() {
    return gameState.getScenario().getEvent(entry);
  }

  /**
   * Has the scenario passed the entry already?
   */
  boolean isDone() {
    return gameState.getScenario().isDone(entry);
  }

  Field getField() {
    return field;
  }

  String getText() {
    return text;
  }

  /**
   * True while a field takes typed digits.
   */
  boolean isEditing() {
    return field != null;
  }

  /**
   * A click on one of the editor's hotspots: the entry back / on, or a field to type into; returns the message.
   */
  String click(int hotspot) {
    commit();
    if (hotspot == ENTRY_BACK) {
      entry = Math.max(0, entry - 1); // (125C:0A01)
    } else if (hotspot == ENTRY_ON) {
      entry = Math.min(Scenario.ENTRIES - 1, entry + 1); // (125C:09E8)
    } else {
      field =
          switch (hotspot) {
            case FIELD_TIME -> Field.TIME;
            case FIELD_COMMAND -> Field.COMMAND;
            case FIELD_X -> Field.X;
            default -> Field.Y;
          };
      text = "";
    }
    return describe();
  }

  /**
   * The number typed goes into the entry (the command only even and below 0x80; the original takes only odd ones, so
   * none could be entered). Returns the message, or null when nothing was typed.
   */
  String commit() {
    final Field typed = field;
    field = null;
    if (typed == null || text.isEmpty()) {
      return null;
    }
    final int value = Integer.parseInt(text);
    final ScenarioEvent event = getEvent();
    switch (typed) {
      case TIME -> event.setTick(Bits.unsignedWord(value));
      case X -> event.setX(Bits.unsignedByte(value));
      case Y -> event.setY(Bits.unsignedByte(value));
      case COMMAND -> {
        if (!ScenarioEvent.isValidCommandCode(value)) {
          return Text.get("msg.scenarioCommand");
        }
        event.setCommandCode(value);
      }
    }
    return describe();
  }

  /**
   * Typing: digits, "BACKSPACE", "ENTER" takes the number (returns its message), "ESCAPE" drops it; else null.
   */
  String key(String key, String typed) {
    switch (key) {
      case "ENTER" -> {
        return commit();
      }
      case "ESCAPE" -> field = null;
      case "BACKSPACE" -> {
        if (!text.isEmpty()) {
          text = text.substring(0, text.length() - 1);
        }
      }
      default -> {
        final int limit = field != null ? field.getDigits() : Field.X.getDigits();
        if (typed.length() == 1 && Character.isDigit(typed.charAt(0)) && text.length() < limit) {
          text += typed;
        }
      }
    }
    return null;
  }

  private String describe() {
    final ScenarioEvent event = getEvent();
    final int tick = event.getTick();
    final Command command = Command.of(event.getCommandCode());
    return Text.format(
            "msg.scenario",
            entry,
            tick,
            event.getCommandCode(),
            command.isEffect() ? Game.getEffectLabel(command) : "-",
            event.getX(),
            event.getY(),
            gameState.getProgress().getShortTick())
        + (isDone() ? Text.get("msg.scenario.done") : "")
        + (tick == 0 ? Text.get("msg.scenario.end") : "");
  }
}
