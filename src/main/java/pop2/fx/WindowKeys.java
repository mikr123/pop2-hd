package pop2.fx;

import java.util.Locale;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;
import pop2.ui.App;
import pop2.ui.Keyboard;
import pop2.ui.ScreenMode;

/**
 * The keyboard of the window. On the game screen the original's keys go to it as PC scancodes, and the program's own
 * keys work besides; on the other screens Esc and typing.
 */
final class WindowKeys {

  private static final char FIRST_PRINTED = ' ';
  private static final char DELETE = 127;

  private final App app;
  private final Stage stage;

  WindowKeys(App app, Stage stage) {
    this.app = app;
    this.stage = stage;
  }

  /**
   * Takes the keyboard of the window from now on.
   */
  void listen(Scene scene) {
    scene.setOnKeyPressed(this::press);
    scene.setOnKeyTyped(this::type);
    scene.setOnKeyReleased(this::release);
  }

  /**
   * Do keys write a text now (any screen but the game's, or the scenario editor)?
   */
  private boolean isTyping() {
    return app.getMode() != ScreenMode.GAME || app.getControls().isScenarioEditing();
  }

  private void press(KeyEvent event) {
    if (event.getCode() == KeyCode.ENTER && event.isAltDown()) {
      stage.setFullScreen(!stage.isFullScreen());
    } else if (isTyping()) {
      pressInText(event.getCode());
    } else if (!app.isDeveloperView() || !app.handleDeveloperKey(getDeveloperKeyName(event), event.isAltDown())) {
      app.getControls().keyEvent(toScancode(event), true);
      pressOwnKey(event.getCode());
    }
  }

  private void pressInText(KeyCode key) {
    switch (key) {
      case ESCAPE -> {
        if (!app.escape()) {
          stage.close();
        }
      }
      case BACK_SPACE -> app.type("BACKSPACE", "");
      case ENTER -> app.type("ENTER", "");
      default -> {}
    }
  }

  /**
   * The keys that only this program has.
   */
  private void pressOwnKey(KeyCode key) {
    switch (key) {
      case SPACE -> app.setRunning(!app.isRunning() && app.getGame().getResult() == null);
      case ADD, SUBTRACT -> { // the PC speed, kept in PROTO.CFG
        app.getSettings().changeTicksPerSecond(key == KeyCode.ADD ? 1 : -1);
        app.saveSettings();
      }
      case O -> app.toggleMarkers();
      case F11 -> app.openDeity(ScreenMode.GAME);
      case F12 -> app.openOptions();
      default -> {}
    }
  }

  private void type(KeyEvent event) {
    final String text = event.getCharacter();
    if (isTyping() && text.length() == 1 && text.charAt(0) >= FIRST_PRINTED && text.charAt(0) != DELETE) {
      app.type("", text);
    }
  }

  private void release(KeyEvent event) {
    if (app.getMode() != ScreenMode.GAME) {
      return;
    }
    app.getControls().keyEvent(toScancode(event), false);
    if (event.getCode() == KeyCode.TAB && !app.getControls().isTabClicked()) {
      app.setDeveloperView(!app.isDeveloperView()); // (Tab alone: the developer view on / off)
    }
  }

  /**
   * The name of a key for the developer view (App.handleDeveloperKey): letters and digits small, F1..F12, the arrows,
   * PAGE_UP, PAGE_DOWN, ESCAPE, SPACE.
   */
  private static String getDeveloperKeyName(KeyEvent event) {
    final KeyCode code = event.getCode();
    if (code.isLetterKey() || code.isDigitKey()) {
      return code.getChar().toLowerCase(Locale.ROOT);
    }
    return code.name();
  }

  /**
   * The PC scancode of a key, as the original's keyboard interrupt sees it. JavaFX names keys by the keyboard layout,
   * not by their place: on a German layout the key "-" sits where the US "/" is, "ß" where the US "-" is and the accent
   * key where the US "=" is.
   */
  private static int toScancode(KeyEvent event) {
    final boolean german = Locale.getDefault().getLanguage().equals("de");
    final String text = event.getText();
    return switch (event.getCode()) {
      case ESCAPE -> Keyboard.KEY_ESCAPE;
      case DIGIT1 -> Keyboard.KEY_1;
      case DIGIT2 -> Keyboard.KEY_1 + 1;
      case DIGIT3 -> Keyboard.KEY_1 + 2;
      case DIGIT4 -> Keyboard.KEY_1 + 3;
      case DIGIT5 -> Keyboard.KEY_1 + 4;
      case DIGIT6 -> Keyboard.KEY_1 + 5;
      case MINUS -> german ? Keyboard.KEY_SLASH : Keyboard.KEY_MINUS;
      case EQUALS, DEAD_ACUTE -> Keyboard.KEY_EQUALS;
      case SLASH -> Keyboard.KEY_SLASH;
      case TAB -> Keyboard.KEY_TAB;
      case R -> Keyboard.KEY_R;
      case S -> Keyboard.KEY_S;
      case F -> Keyboard.KEY_F;
      case G -> Keyboard.KEY_G;
      case H -> Keyboard.KEY_H;
      case J -> Keyboard.KEY_J;
      case C -> Keyboard.KEY_C;
      case SHIFT -> Keyboard.KEY_SHIFT;
      case ALT, ALT_GRAPH -> Keyboard.KEY_ALT;
      case F1 -> Keyboard.KEY_F1;
      case F2 -> Keyboard.KEY_F1 + 1;
      case F3 -> Keyboard.KEY_F1 + 2;
      case F4 -> Keyboard.KEY_F1 + 3;
      case F5 -> Keyboard.KEY_F1 + 4;
      case F6 -> Keyboard.KEY_F1 + 5;
      case F7 -> Keyboard.KEY_F7;
      case F8 -> Keyboard.KEY_F7 + 1;
      case F9 -> Keyboard.KEY_F9;
      case F10 -> Keyboard.KEY_F10;
      case HOME, NUMPAD7 -> Keyboard.KEY_HOME;
      case UP, NUMPAD8, KP_UP -> Keyboard.KEY_UP;
      case PAGE_UP, NUMPAD9 -> Keyboard.KEY_PAGE_UP;
      case LEFT, NUMPAD4, KP_LEFT -> Keyboard.KEY_LEFT;
      case RIGHT, NUMPAD6, KP_RIGHT -> Keyboard.KEY_RIGHT;
      case END, NUMPAD1 -> Keyboard.KEY_END;
      case DOWN, NUMPAD2, KP_DOWN -> Keyboard.KEY_DOWN;
      case PAGE_DOWN, NUMPAD3 -> Keyboard.KEY_PAGE_DOWN;
      default -> "ß".equals(text) ? Keyboard.KEY_MINUS : 0;
    };
  }
}
