package pop2.ui;

import java.io.IOException;
import java.net.InetSocketAddress;

/**
 * What the window TWO PLAYER GAME (NetworkPage) asks of the program (App).
 */
interface NetworkPageHost {

  void showScreen(ScreenMode mode);

  /**
   * Offers a two-player game on the UDP port; this computer plays the deity.
   */
  void offerNetworkGame(int port, int deity) throws IOException;

  /**
   * Joins the two-player game offered at the address.
   */
  void joinNetworkGame(InetSocketAddress hostAddress);

  /**
   * Leaves the two-player game (connecting or playing), if there is one.
   */
  void leaveNetworkGame();

  boolean isNetworkGame();

  /**
   * What the connection is doing (waiting, connecting), for the window.
   */
  String getNetworkStatus();
}
