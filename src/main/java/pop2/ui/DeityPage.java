package pop2.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import pop2.gfx.Picture;
import pop2.logic.Bits;
import pop2.logic.Deity;
import pop2.text.Text;

/**
 * The deity screen (CREATE YOUR DEITY in the menu, F11 in the game): experience spent on the elements, the face, the
 * name, the 20-letter code, PLAYER.GOD saved and loaded.
 */
final class DeityPage {

  private final Ui ui;
  private final Deity deity;
  private final Path gameDir;
  private final PageHost host;

  /**
   * The name, the code being typed (null: the deity's own code is shown), the input field being typed in (0 name, 1
   * code, -1 none), and the screen CONTINUE leads back to.
   */
  private String name = "";

  private String code;
  private int focus = -1;
  private ScreenMode returnMode = ScreenMode.MENU;

  DeityPage(Ui ui, Deity deity, Path gameDir, PageHost host) {
    this.ui = ui;
    this.deity = deity;
    this.gameDir = gameDir;
    this.host = host;
  }

  /**
   * Opened; CONTINUE and Esc lead back to this screen.
   */
  void open(ScreenMode back) {
    returnMode = back;
    focus = -1;
    code = null;
  }

  /**
   * Esc: typing ends; else back.
   */
  void escape() {
    if (focus >= 0) {
      focus = -1;
      code = null;
    } else {
      host.showScreen(returnMode);
    }
  }

  /**
   * Whether the name or the code is being typed.
   */
  boolean isTyping() {
    return focus >= 0;
  }

  /**
   * A key while typing: the name (up to 15 signs), or the code (up to 20 of the letters A - P; Enter tries it).
   */
  void type(boolean backspace, boolean enter, char typed, String upper) {
    if (focus == 0) {
      if (backspace) {
        name = name.isEmpty() ? "" : name.substring(0, name.length() - 1);
      } else if (enter) {
        focus = -1;
      } else if (typed >= 32 && typed < 127 && name.length() < 15) {
        name += upper;
      }
    } else {
      final String typedCode = code == null ? "" : code;
      if (backspace) {
        code = typedCode.isEmpty() ? "" : typedCode.substring(0, typedCode.length() - 1);
      } else if (enter) {
        host.setNote(Text.get(deity.enterCode(typedCode) ? "note.codeAccepted" : "note.codeRefused"));
        code = null;
        focus = -1;
      } else if (typed != 0
          && "ABCDEFGHIJKLMNOP".indexOf(Character.toUpperCase(typed)) >= 0
          && typedCode.length() < 20) {
        code = typedCode + upper;
      }
    }
  }

  void click(Requester shown, int x, int y) {
    if (shown == null) {
      return;
    }
    final String button = shown.getLabelAt(x, y);
    if (button != null) {
      switch (button) {
        case "CONTINUE" -> {
          focus = -1;
          code = null;
          if (returnMode == ScreenMode.GAME) {
            host.returnToGame(true);
          } else {
            host.showScreen(returnMode);
          }
        }
        case "SAVE" -> {
          final Path path = gameDir.resolve("POPSAVE").resolve("PLAYER.GOD");
          try {
            deity.save(path, name);
            host.setNote(Text.format("note.saved", path));
          } catch (IOException failure) {
            host.showDiskError(failure, path); // (125C:0EB4)
          }
        }
        case "LOAD" -> {
          final Path path = gameDir.resolve("POPSAVE").resolve("PLAYER.GOD");
          final boolean loaded;
          try {
            loaded = deity.load(path);
          } catch (IOException failure) {
            host.showDiskError(failure, path);
            return;
          }
          if (loaded) {
            name = getGodName(path);
          }
          host.setNote(Text.format(loaded ? "note.loaded" : "note.noDeity", path));
        }
        default -> {}
      }
      return;
    }
    for (int element = 0; element < 6; element++) {
      final ScreenPoint position = Ui.getElementPosition(element);
      if (shown.getLeft() + position.x() <= x
          && x < shown.getLeft() + position.x() + 64
          && shown.getTop() + position.y() <= y
          && y < shown.getTop() + position.y() + 64) {
        deity.spendPoint(element);
        return;
      }
    }
    final Requester.GridCell cell = shown.getCellAt(x, y);
    for (final Requester.Arrow arrow : shown.getArrows()) {
      if (cell.row() == arrow.row() && cell.column() == arrow.column()) {
        deity.cyclePart((arrow.row() - 6) / 2, arrow.sign() == Sign.ARROW_BACK ? -1 : 1);
        return;
      }
    }
    for (int index = 0; index < shown.getInputs().size(); index++) {
      final Requester.GridSpan input = shown.getInputs().get(index);
      if (cell.row() == input.row() && input.column() <= cell.column() && cell.column() <= input.end()) {
        focus = index;
        if (index == 1 && code == null) {
          code = "";
        }
        return;
      }
    }
  }

  Requester draw(Picture picture) {
    final Requester requester = ui.getRequester("deity");
    final int points = deity.getPoints();
    final String experience =
        points == 0 ? ui.getTexts().getNothing() : String.join(" ", "}".repeat(Math.min(points, 8)).split(""));
    ui.drawRequester(
        picture,
        requester,
        Ui.Values.NONE.withFields(experience).withInputs(focus, name, code == null ? deity.getNameCode() : code));
    for (int element = 0; element < 6; element++) {
      final ScreenPoint position = Ui.getElementPosition(element);
      ui.drawPicture(
          picture,
          ui.getElementPicture(element, deity.getExperience(element)),
          requester.getLeft() + position.x(),
          requester.getTop() + position.y());
    }
    ui.drawFace(picture, deity.getParts(), requester.getLeft(), requester.getTop());
    return requester;
  }

  private static String getGodName(Path path) {
    try {
      final byte[] data = Files.readAllBytes(path);
      final StringBuilder name = new StringBuilder();
      for (int index = 10; index < Math.min(25, data.length) && data[index] != 0; index++) {
        name.append(Sign.isAscii(Bits.unsignedByte(data[index])) ? (char) data[index] : '�');
      }
      return name.toString();
    } catch (IOException failure) {
      return "";
    }
  }
}
