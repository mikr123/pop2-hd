package pop2.ui;

import pop2.logic.Bits;
import pop2.logic.Command;
import pop2.logic.Game;
import pop2.logic.GameKind;
import pop2.logic.GameState;
import pop2.logic.Player;
import pop2.logic.SpecialCode;
import pop2.text.Text;

/**
 * The keys of the game screen, as the original handles them.
 */
final class GameKeys {

  /**
   * MAGGIE: mana a neutral creature costs.
   */
  private static final long MAGGIE_COST = 60_000L;

  /**
   * OBLIVIOUS (F9): the mana of command ADD_MANA (x: low byte, y: high byte).
   */
  static final int OBLIVIOUS_MANA = 10_000;

  /**
   * The cursor keys and the close-up's move (Home / PgUp / End / PgDn: along x / y).
   */
  private static final int[][] SCROLL_KEYS = {
    {Keyboard.KEY_UP, -1, -1}, {Keyboard.KEY_DOWN, 1, 1}, {Keyboard.KEY_LEFT, -1, 1}, {Keyboard.KEY_RIGHT, 1, -1},
    {Keyboard.KEY_HOME, -1, 0}, {Keyboard.KEY_PAGE_UP, 0, -1}, {Keyboard.KEY_END, 0, 1}, {Keyboard.KEY_PAGE_DOWN, 1, 0}
  };

  /**
   * F1-F6: the six elements; 1-5: the effect icons; Alt + 1-6: the six neutral creatures (MAGGIE).
   */
  private static final int ELEMENTS = 6;

  private static final int EFFECT_KEYS = 5;

  private static final int NEUTRAL_CREATURES = 6;

  /**
   * GAME SPEED (0xB3AC) runs from 0 to 15.
   */
  private static final int MAX_GAME_SPEED = 15;

  /**
   * S J F G: settle, join, fight, go to the papal magnet.
   */
  private static final int[] BEHAVIOUR_KEYS = {Keyboard.KEY_S, Keyboard.KEY_J, Keyboard.KEY_F, Keyboard.KEY_G};

  private static final Command[] BEHAVIOUR_COMMANDS = {
    Command.SETTLE, Command.JOIN, Command.FIGHT, Command.GO_TO_MAGNET
  };

  /**
   * What a key on the game screen asks of the program around it, because the game screen cannot do it itself.
   */
  enum Action {

    NONE,
    PAUSE,
    QUIT_MAP,
    FULL_SCREEN,
    GAME_REQUESTER
  }

  private final GameScreen screen;
  private final Game game;
  private final GameState gameState;
  private final Controls controls;
  private final Keyboard keyboard;

  GameKeys(GameScreen screen, Controls controls, Keyboard keyboard) {
    this.screen = screen;
    game = screen.getGame();
    gameState = screen.getGameState();
    this.controls = controls;
    this.keyboard = keyboard;
  }

  /**
   * (1C0E:000A) The keys of the game screen, every frame (from the click routine 01BA:1AC1). Keys taken are cleared;
   * the cursor keys work while held.
   *
   * <pre>
   *   Shift + Esc   QUIT MAP (command 112)
   *   Alt + 1-6     a neutral creature at the cursor for 60,000 mana (special code MAGGIE, option 0x10)
   *   Alt + C       the game becomes a custom game (0xB3A8 = 4)
   *   F9            +10,000 mana (special code OBLIVIOUS, option 1)
   *   F10           pause (0xB368)
   *   F1-F6         element;  1-5  the effect icons 1-5 of the element
   *   F7            FULL SCREEN on / off
   *   S J F G       settle, join, fight, go to the papal magnet
   *   /             query tool
   *   cursor keys   the close-up diagonally, Home / PgUp / End / PgDn along x / y
   *   - / =         GAME SPEED (0xB3AC) +1 / -1 (0..15; not in a two player game)
   *   R             the game requester (command 118)
   * </pre>
   */
  Action handle() {
    if (!keyboard.isAnyKeyPressed()) {
      return Action.NONE;
    }
    final int human = screen.getHumanDeity();
    if (keyboard.isHeld(Keyboard.KEY_ESCAPE) && keyboard.isHeld(Keyboard.KEY_SHIFT)) {
      keyboard.release(Keyboard.KEY_ESCAPE);
      keyboard.release(Keyboard.KEY_SHIFT);
      return Action.QUIT_MAP;
    }
    final boolean networkGame = game.isCommandSinkSet(); // (these keys change only this computer's game)
    if (gameState.getSpecialCodes().isOn(SpecialCode.MAGGIE) && keyboard.isHeld(Keyboard.KEY_ALT) && !networkGame) {
      handleMaggieKeys(human);
    }
    if (keyboard.isHeld(Keyboard.KEY_C) && keyboard.isHeld(Keyboard.KEY_ALT) && !networkGame) {
      gameState.getLevel().setKind(GameKind.CUSTOM);
      screen.setMessage(Text.get("msg.altC"));
      return Action.NONE;
    }
    if (gameState.getSpecialCodes().isOn(SpecialCode.OBLIVIOUS) && keyboard.take(Keyboard.KEY_F9)) {
      game.queueCommand(human, Command.ADD_MANA, Bits.unsignedByte(OBLIVIOUS_MANA), OBLIVIOUS_MANA / 256);
      screen.setMessage(Text.get("msg.oblivious"));
      return Action.NONE;
    }
    if (keyboard.take(Keyboard.KEY_F10)) {
      gameState.getProgress().togglePaused();
      return Action.PAUSE;
    }
    for (int group = 0; group < ELEMENTS; group++) {
      if (keyboard.take(Keyboard.KEY_F1 + group)) {
        controls.selectElement(group);
        return Action.NONE;
      }
    }
    for (int icon = 0; icon < EFFECT_KEYS; icon++) {
      if (keyboard.take(Keyboard.KEY_1 + icon)) {
        controls.clickIcon(PanelTarget.effect(icon), 1, false);
      }
    }
    if (keyboard.take(Keyboard.KEY_F7)) {
      return Action.FULL_SCREEN;
    }
    for (int index = 0; index < BEHAVIOUR_KEYS.length; index++) {
      if (keyboard.take(BEHAVIOUR_KEYS[index])) {
        Controls.playClickSound();
        game.queueCommand(human, BEHAVIOUR_COMMANDS[index], 0, 0);
        screen.setMessage(Text.format("msg.behaviour", Controls.getEffectName(BEHAVIOUR_COMMANDS[index])));
      }
    }
    if (keyboard.take(Keyboard.KEY_SLASH)) {
      controls.setTool(Command.QUERY);
    }
    handleScrollKeys();
    if (!gameState.getLevel().isKind(GameKind.TWO_PLAYER)) {
      if (keyboard.take(Keyboard.KEY_EQUALS)) {
        gameState.getProgress().setSpeed(Math.max(0, gameState.getProgress().getSpeed() - 1));
      }
      if (keyboard.take(Keyboard.KEY_MINUS)) {
        gameState.getProgress().setSpeed(Math.min(MAX_GAME_SPEED, gameState.getProgress().getSpeed() + 1));
      }
    }
    if (keyboard.take(Keyboard.KEY_R)) {
      Controls.playClickSound();
      return Action.GAME_REQUESTER;
    }
    return Action.NONE;
  }

  /**
   * (special code MAGGIE) Alt + 1-6: a neutral creature at the point under the mouse for 60,000 mana.
   */
  private void handleMaggieKeys(int human) {
    for (int creature = 0; creature < NEUTRAL_CREATURES; creature++) {
      if (keyboard.take(Keyboard.KEY_1 + creature)) {
        final Player player = gameState.getPlayer(human == 2 ? 2 : 1);
        final long mana = (int) player.getMana() - MAGGIE_COST;
        if (mana >= 0) {
          player.setMana((int) mana);
          keyboard.release(Keyboard.KEY_ALT);
          final PickedPoint point = screen.getPicker().pick(controls.getMouseX(), controls.getMouseY());
          final Command command = Command.ofNeutralCreature(creature);
          game.queueCommand(human, command, point == null ? 0 : point.x(), point == null ? 0 : point.y());
          screen.setMessage(Text.format("msg.maggie", Controls.getEffectName(command)));
        }
        return;
      }
    }
  }

  /**
   * The cursor keys move the close-up while they are held (01BA:47C1 in the tick).
   */
  private void handleScrollKeys() {
    int moveX = 0;
    int moveY = 0;
    for (final int[] scroll : SCROLL_KEYS) {
      if (keyboard.isHeld(scroll[0])) {
        moveX += scroll[1];
        moveY += scroll[2];
      }
    }
    if (moveX != 0 || moveY != 0) {
      screen.getMapView().scroll(moveX, moveY);
    }
  }
}
