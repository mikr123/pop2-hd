package pop2.net;

import pop2.logic.Bits;
import pop2.logic.Command;
import pop2.logic.Control;
import pop2.logic.Game;

/**
 * One command of a deity as it goes over the network: the command number and its x and y as the game queues them (a
 * direction is already in the top bits of x).
 *
 * @param code the command number (Command)
 * @param x the x value, 0 to 255
 * @param y the y value, 0 to 255
 */
public record NetCommand(int code, int x, int y) {

  /**
   * Not a game command but who plays the sender's deity: x is the Control code (HUMAN or COMPUTER ASSIST). It takes
   * effect at the start of its tick on both computers.
   */
  private static final int CONTROL_CODE = 255;

  public NetCommand {
    code = Bits.unsignedByte(code);
    x = Bits.unsignedByte(x);
    y = Bits.unsignedByte(y);
  }

  /**
   * The command that switches who plays the sender's deity (COMPUTER ASSIST on or off).
   */
  public static NetCommand ofControl(Control control) {
    return new NetCommand(CONTROL_CODE, control.getCode(), 0);
  }

  /**
   * Queues the command for the deity, as a click of that deity would (a control command sets who plays it at once).
   */
  void queueIn(Game game, int deity) {
    if (code == CONTROL_CODE) {
      final Control control = x == Control.COMPUTER_ASSIST.getCode() ? Control.COMPUTER_ASSIST : Control.HUMAN;
      game.getGameState().getPlayer(deity).setControl(control);
      return;
    }
    game.queueCommandDirectly(deity, Command.of(code), x, y);
  }
}
