package pop2.ui;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import pop2.gfx.Picture;
import pop2.net.NetSession;
import pop2.text.Text;

/**
 * The window TWO PLAYER GAME of the main menu: offer a game (this computer's deity, the UDP port) or join one (address
 * and port of the offering computer), then connect. While connecting it shows what happens; the game opens once both
 * computers are connected.
 */
final class NetworkPage {

  /**
   * The hotspots in the order of ProgramRequesters.buildNetworkWindow.
   */
  private static final int OFFER = 1;

  private static final int JOIN = 2;
  private static final int DEITY = 3;
  private static final int ADDRESS = 4;
  private static final int PORT = 5;
  private static final int CONNECT = 6;
  private static final int CANCEL = 7;

  /**
   * The input fields (focus numbers of Ui.Values).
   */
  private static final int ADDRESS_FIELD = 0;

  private static final int PORT_FIELD = 1;
  private static final int NO_FIELD = -1;

  private static final int LOWEST_PORT = 1;
  private static final int HIGHEST_PORT = 65_535;

  /**
   * At most so many of this computer's addresses are shown.
   */
  private static final int SHOWN_ADDRESSES = 2;

  private final Ui ui;
  private final NetworkPageHost host;
  private boolean offering = true;
  private int deity = 1;
  private String address = "";
  private String port = String.valueOf(NetSession.DEFAULT_PORT);
  private int focus = NO_FIELD;
  private boolean connecting;

  /**
   * What happened last (a failed connection; empty: nothing).
   */
  private String message = "";

  /**
   * This computer's addresses, found when the window opens.
   */
  private List<String> ownAddresses = List.of();

  NetworkPage(Ui ui, NetworkPageHost host) {
    this.ui = ui;
    this.host = host;
  }

  /**
   * Opened from the main menu (or again after a failed connection, with its message).
   */
  void open(String newMessage) {
    connecting = host.isNetworkGame();
    message = newMessage;
    focus = NO_FIELD;
    ownAddresses = findOwnAddresses();
  }

  void click(int x, int y) throws IOException {
    final int hotspot = ui.getRequester(ProgramRequesters.NETWORK_TEMPLATE).getHotspot(x, y);
    if (hotspot == CANCEL) {
      host.leaveNetworkGame();
      connecting = false;
      host.showScreen(ScreenMode.MENU);
      return;
    }
    if (connecting) {
      return; // (while connecting only CANCEL)
    }
    focus = NO_FIELD;
    switch (hotspot) {
      case OFFER -> offering = true;
      case JOIN -> offering = false;
      case DEITY -> deity = offering ? 3 - deity : deity; // (joining: the offering computer decides)
      case ADDRESS -> focus = offering ? NO_FIELD : ADDRESS_FIELD;
      case PORT -> focus = PORT_FIELD;
      case CONNECT -> connect();
      default -> {}
    }
  }

  private void connect() throws IOException {
    final int portNumber = port.isEmpty() ? 0 : Integer.parseInt(port);
    if (portNumber < LOWEST_PORT || portNumber > HIGHEST_PORT) {
      message = Text.get("net.page.badPort");
      return;
    }
    message = "";
    if (offering) {
      host.offerNetworkGame(portNumber, deity);
    } else {
      if (address.isEmpty()) {
        message = Text.get("net.page.noAddress");
        return;
      }
      final InetSocketAddress hostAddress = new InetSocketAddress(address, portNumber);
      if (hostAddress.isUnresolved()) {
        message = Text.format("net.page.unknownAddress", address);
        return;
      }
      host.joinNetworkGame(hostAddress);
    }
    connecting = true;
  }

  boolean isTyping() {
    return focus != NO_FIELD;
  }

  /**
   * Esc while typing: the field is left.
   */
  void stopTyping() {
    focus = NO_FIELD;
  }

  /**
   * A key while a field is typed: Backspace, Enter (leaves the field), else a digit, for the address also a letter, a
   * dot, a minus or a colon.
   */
  void type(boolean backspace, boolean enter, char typed, String upper) {
    if (enter) {
      focus = NO_FIELD;
      return;
    }
    final boolean addressField = focus == ADDRESS_FIELD;
    final String text = addressField ? address : port;
    final int longest =
        addressField ? ProgramRequesters.NETWORK_ADDRESS_LENGTH : ProgramRequesters.NETWORK_PORT_LENGTH - 1;
    final String changed;
    if (backspace) {
      changed = text.isEmpty() ? "" : text.substring(0, text.length() - 1);
    } else if (typed != 0 && text.length() < longest && isAllowed(typed)) {
      changed = text + upper;
    } else {
      return;
    }
    if (addressField) {
      address = changed;
    } else {
      port = changed;
    }
  }

  private boolean isAllowed(char typed) {
    if (Character.isDigit(typed)) {
      return true;
    }
    return focus == ADDRESS_FIELD && (Character.isLetter(typed) || ".-:".indexOf(typed) >= 0);
  }

  Requester draw(Picture picture) {
    final Requester requester = ui.getRequester(ProgramRequesters.NETWORK_TEMPLATE);
    final String firstLine;
    String secondLine = "";
    if (connecting) {
      firstLine = host.getNetworkStatus();
    } else if (!message.isEmpty()) {
      firstLine = message;
    } else {
      firstLine = Text.get(offering ? "net.page.offerHint" : "net.page.joinHint");
    }
    if (offering && !ownAddresses.isEmpty()) {
      secondLine = Text.format("net.page.ownAddress", String.join("  ", ownAddresses));
    }
    ui.drawRequester(
        picture,
        requester,
        Ui.Values.NONE
            .withFields(
                offering ? ui.getTexts().getSide(deity == 2 ? 1 : 0) : Text.get("net.page.deityByHost"),
                firstLine,
                secondLine)
            .withInputs(focus, offering ? "" : address, port)
            .withChecks(offering, !offering, false));
    return requester;
  }

  /**
   * This computer's IPv4 addresses in the local network (the other player enters one of them).
   */
  private static List<String> findOwnAddresses() {
    final List<String> found = new ArrayList<>();
    try {
      for (final NetworkInterface network : Collections.list(NetworkInterface.getNetworkInterfaces())) {
        if (!network.isUp() || network.isLoopback() || network.isVirtual()) {
          continue;
        }
        for (final InetAddress inetAddress : Collections.list(network.getInetAddresses())) {
          if (inetAddress instanceof Inet4Address && found.size() < SHOWN_ADDRESSES) {
            found.add(inetAddress.getHostAddress());
          }
        }
      }
    } catch (SocketException failure) {
      return found;
    }
    return found;
  }
}
