package pop2.ui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import pop2.gfx.Picture;
import pop2.logic.Bits;
import pop2.logic.GameState;
import pop2.text.Text;

/**
 * The LOAD / SAVE requester: lists the saved games in POPSAVE, twelve lines at a time, with scrolling and a field for
 * the file name; loads or saves the chosen one. From the main menu (LOAD GAME) it lies on a black screen. In the
 * original at 125C:14C8.
 */
final class FilesPage {

  private final Ui ui;
  private final Path gameDir;
  private final GameState gameState;
  private final GameScreen screen;
  private final PageHost host;

  /**
   * LOAD (else SAVE); the save games, the first line shown, the chosen line (-1: none), the file name, whether it is
   * being typed, and whether the requester came from the main menu.
   */
  private boolean load = true;

  private List<String> names = new ArrayList<>();
  private int top;
  private int selected = -1;
  private String fileName = "";
  private boolean editing;
  private boolean fromMenu;

  FilesPage(Ui ui, Path gameDir, GameScreen screen, PageHost host) {
    this.ui = ui;
    this.gameDir = gameDir;
    this.gameState = screen.getGameState();
    this.screen = screen;
    this.host = host;
  }

  /**
   * LOAD GAME of the main menu.
   */
  void openFromMenu() {
    open(true);
    fromMenu = true;
  }

  /**
   * Whether the requester came from the main menu (a black screen behind it).
   */
  boolean isFromMenu() {
    return fromMenu;
  }

  /**
   * CANCEL: true (and forgotten) when the requester came from the main menu.
   */
  boolean takeFromMenu() {
    final boolean was = fromMenu;
    fromMenu = false;
    return was;
  }

  /**
   * Whether the file name is being typed.
   */
  boolean isEditing() {
    return editing;
  }

  /**
   * Esc while typing: the file name stays as it is.
   */
  void stopEditing() {
    editing = false;
  }

  /**
   * A key while the file name is typed: Backspace, Enter, or a letter, digit, dot, underscore or minus (at most 12).
   */
  void type(boolean backspace, boolean enter, char typed, String upper) {
    if (backspace) {
      fileName = fileName.isEmpty() ? "" : fileName.substring(0, fileName.length() - 1);
    } else if (enter) {
      editing = false;
    } else if (typed != 0
        && (Character.isLetterOrDigit(typed) || "._-".indexOf(typed) >= 0)
        && fileName.length() < 12) {
      fileName += upper;
    }
  }

  void open(boolean load) {
    fromMenu = false;
    this.load = load;
    names = getSaveNames();
    top = 0;
    selected = -1;
    editing = false;
    host.stopSounds(); // (125C:14D5)
    host.showScreen(ScreenMode.FILES);
  }

  /**
   * Hotspots: 1 up, 2-13 the 12 lines, 14 down, 15 file name, 16 LOAD / SAVE, 17 CANCEL. A line puts its file name into
   * the field, a second click on the same line loads / saves it. Bug list point 58: the down arrow stops at (count -
   * 12) as a byte; with fewer than 12 files it never stops.
   */
  void click(int x, int y) throws IOException {
    final int hotspot = ui.getRequester("files").getHotspot(x, y);
    if (hotspot == 0) {
      return;
    }
    editing = false;
    final int count = names.size();
    if (hotspot == 1) {
      if (top > 0) {
        top--;
      }
    } else if (hotspot == 14) {
      if (top != Bits.unsignedByte(count - 12)) {
        top = Bits.unsignedByte(top + 1);
      }
    } else if (hotspot <= 13) {
      final int index = Bits.unsignedByte(hotspot - 2 + top);
      if (index == selected) {
        loadOrSave();
        return;
      }
      selected = index;
      if (index >= count) {
        selected = -1;
      } else {
        fileName = names.get(index);
      }
    } else if (hotspot == 15) {
      editing = true;
    } else if (hotspot == 16) {
      loadOrSave();
    } else if (hotspot == 17) {
      host.closeGameRequester();
    }
  }

  /**
   * (125C:167B) The file POPSAVE/name, the extension made ".GAM"; load or save the data segment 0x0000-0xB3AD (45,998
   * bytes).
   */
  private void loadOrSave() throws IOException {
    if (fileName.isEmpty()) {
      host.setNote(Text.get("note.noFileName"));
      return;
    }
    final int dot = fileName.lastIndexOf('.');
    final String name = (dot >= 0 ? fileName.substring(0, dot) : fileName) + ".GAM";
    final Path path = gameDir.resolve("POPSAVE").resolve(name);
    try {
      if (load) {
        final byte[] data = Files.readAllBytes(path);
        host.loadGameData(data);
        host.setNote(Text.format("note.loaded", name));
      } else {
        Files.createDirectories(path.getParent());
        gameState.getScreen().setView(screen.getOriginX(), screen.getOriginY());
        Files.write(path, gameState.toSavedGame());
        host.setNote(Text.format("note.saved", name));
      }
    } catch (IOException failure) {
      host.showDiskError(failure, path); // (125C:1776: DISK ERROR, back to the list)
      return;
    }
    if (fromMenu) {
      fromMenu = false; // from the menu: the game screen starts
      host.beginPlay();
      return;
    }
    host.closeGameRequester();
  }

  Requester draw(Picture picture) {
    final Requester requester = ui.getRequester("files");
    final String word = ui.getTexts().getLoadSave(load ? 1 : 0);
    final Object[] fields = new Object[14];
    fields[0] = word;
    for (int line = 0; line < 12; line++) {
      final int index = top + line;
      fields[1 + line] = 0 <= index && index < names.size() ? names.get(index) : "";
    }
    fields[13] = word;
    ui.drawRequester(picture, requester, Ui.Values.NONE.withFields(fields).withInputs(editing ? 0 : -1, fileName));
    return requester;
  }

  private List<String> getSaveNames() {
    final List<String> names = new ArrayList<>();
    try (var files = Files.list(gameDir.resolve("POPSAVE"))) {
      files.forEach(
          file -> {
            final String name = file.getFileName().toString().toUpperCase();
            if (name.endsWith(".GAM")) {
              names.add(name);
            }
          });
    } catch (IOException failure) {
      return names;
    }
    names.sort(null);
    return new ArrayList<>(names.subList(0, Math.min(128, names.size()))); // (the original: at most 128)
  }
}
