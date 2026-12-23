package pop2.ui;

import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import pop2.gfx.Colour;
import pop2.gfx.Picture;
import pop2.logic.Fixes;
import pop2.text.Text;

/**
 * The program's FIXES requester: the corrections of the original's faults page by page, STANDARD / ALL ON / ALL OFF,
 * and the description of the chosen correction.
 */
final class FixesPage {

  /**
   * Colour of the description (system font).
   */
  private static final int DESCRIPTION_COLOUR = Colour.of(255, 255, 200);

  private final Ui ui;
  private final PageHost host;

  /**
   * The page shown and the correction whose description is shown (-1: the hint).
   */
  private int page;

  private int description = -1;

  FixesPage(Ui ui, PageHost host) {
    this.ui = ui;
    this.host = host;
  }

  /**
   * Opened from the game requester: the hint instead of a description.
   */
  void open() {
    description = -1;
  }

  void click(int x, int y) {
    final Requester requester = ui.getRequester("fixes" + page);
    final int hotspot = requester.getHotspot(x, y);
    if (hotspot == 0) {
      final int row = requester.getCellAt(x, y).row(); // a click on a title: its description
      final Integer number = ui.getTexts().getFixRows().get(page).get(row);
      if (number != null) {
        description = number;
      }
      return;
    }
    final HotspotAction meaning = ui.getTexts().getFixMeanings().get(page).get(hotspot - 1);
    Set<Integer> active = new TreeSet<>(Fixes.getActiveNumbers());
    switch (meaning.kind()) {
      case FIX -> {
        final int number = meaning.value();
        if (!active.remove(number)) {
          active.add(number);
        }
        description = number;
      }
      case STANDARD -> active = new HashSet<>(Fixes.getDefaultOn());
      case ALL -> active = new HashSet<>(Fixes.getMenuNumbers());
      case NONE -> active = new HashSet<>();
      case PAGE -> {
        page = Math.floorMod(page + meaning.value(), ui.getTexts().getFixPages().size());
        description = -1;
        return;
      }
      case OK -> {
        host.showScreen(ScreenMode.GAMEREQ);
        return;
      }
      default -> {}
    }
    Fixes.setActive(active);
    host.saveSettings();
  }

  Requester draw(Picture picture) {
    final Requester requester = ui.getRequester("fixes" + page);
    final int[] numbers = ui.getTexts().getFixPages().get(page);
    final Set<Integer> active = Fixes.getActiveNumbers();
    final Object[] fields = new Object[numbers.length + 1];
    final boolean[] toggles = new boolean[numbers.length];
    for (int index = 0; index < numbers.length; index++) {
      fields[index] = ui.getTexts().getOnOff(Fixes.isActive(numbers[index]) ? 1 : 0);
      toggles[index] = Fixes.isActive(numbers[index]);
    }
    fields[numbers.length] = (page + 1) + " / " + ui.getTexts().getFixPages().size();
    ui.drawRequester(
        picture,
        requester,
        Ui.Values.NONE
            .withFields(fields)
            .withChecks(active.equals(Fixes.getDefaultOn()), active.equals(Fixes.getMenuNumbers()), active.isEmpty())
            .withToggles(toggles));
    return requester;
  }

  /**
   * The description of the chosen correction in the free lines above OK (in a system font: the game's font has no small
   * letters).
   */
  void drawDescription(Picture picture, Requester requester) {
    final String text;
    if (description < 0) {
      text = Text.get("fixes.hint");
    } else {
      text =
          Text.format(
              "fixes.line",
              description,
              Fixes.getTitle(description),
              Text.get(Fixes.isActive(description) ? "word.on" : "word.off"),
              Fixes.getDescription(description));
    }
    SystemText.draw(
        picture,
        requester.getCellX(2),
        requester.getCellY(18),
        Requester.CELL * (requester.getWidth() - 4),
        4,
        text,
        DESCRIPTION_COLOUR);
  }
}
