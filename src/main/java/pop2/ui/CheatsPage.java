package pop2.ui;

import java.util.List;
import pop2.gfx.Colour;
import pop2.gfx.Picture;
import pop2.logic.GameState;
import pop2.logic.GameTables;
import pop2.logic.Player;
import pop2.text.Text;

/**
 * The program's CHEATS requester (Shift on the game requester): mana, the effects of a deity (also by their pictures),
 * the paint mode, the rules, the world type, the level.
 */
final class CheatsPage {

  /**
   * Alpha of the black shade over an effect that is not given.
   */
  private static final int ICON_SHADE_ALPHA = 170;

  /**
   * Mana the CHEATS requester adds or takes per click.
   */
  private static final long CHEAT_MANA = 100_000L;

  /**
   * FULL SCREEN panel's effect pictures: EMSICON1 (entry + 30 x element) / 6 + 1.
   */
  private static final int[] FULL_EFFECT_ENTRIES = {30, 36, 42, 48, 54, 24};

  private final Ui ui;
  private final GameState gameState;
  private final PageHost host;

  /**
   * The deity whose mana and effects are shown (1 or 2).
   */
  private int deity = 1;

  CheatsPage(Ui ui, GameState gameState, PageHost host) {
    this.ui = ui;
    this.gameState = gameState;
    this.host = host;
  }

  /**
   * Opened for this deity.
   */
  void open(int deityNumber) {
    deity = deityNumber;
  }

  private Picture getCheatIcon(int group, int effect) {
    return ui.getFullScreenIcon((FULL_EFFECT_ENTRIES[effect] + 30 * group) / 6 + 1);
  }

  /**
   * The effect whose picture lies under a point (null: none).
   */
  private HotspotAction getIconMeaning(Requester requester, int x, int y) {
    HotspotAction meaning = null;
    for (final ProgramRequesters.CheatIcon icon : ui.getTexts().getCheatIcons()) {
      final int iconX = requester.getCellX(icon.column());
      final int iconY = requester.getCellY(icon.row());
      if (iconX <= x && x < iconX + 32 && iconY <= y && y < iconY + 32) {
        meaning = new HotspotAction(HotspotAction.Kind.SPELL, icon.element(), icon.effect());
      }
    }
    return meaning;
  }

  /**
   * The tooltip at a point: what a click there does (an effect's picture, a hotspot, or the label of an entry); null:
   * none.
   */
  List<TooltipLine> getTooltipLines(int x, int y) {
    final Requester requester = ui.getRequester("cheats");
    HotspotAction meaning = getIconMeaning(requester, x, y);
    if (meaning == null) {
      final int hotspot = requester.getHotspot(x, y);
      if (hotspot != 0) {
        meaning = ui.getTexts().getCheatMeanings().get(hotspot - 1);
      } else {
        final Requester.GridCell cell = requester.getCellAt(x, y);
        meaning = getLabelMeaning(Tooltips.getLabelAt(requester, cell.row(), cell.column()));
      }
    }
    if (meaning == null) {
      return null;
    }
    final String name =
        meaning.kind() == HotspotAction.Kind.SPELL
            ? ui.getTexts().getEffectName(6 * meaning.value() + meaning.second())
            : null;
    return Tooltips.getCheatLines(meaning, name);
  }

  /**
   * The meaning of an entry's English label without a sign of its own: FOR, PAINT MAP, GAME RULES, LANDSCAPE, an
   * element's name; null: none.
   */
  private static HotspotAction getLabelMeaning(String label) {
    if (label == null) {
      return null;
    }
    for (int group = 0; group < 6; group++) {
      if (label.equals(Text.get(Text.Language.EN, "req.group." + group))) {
        return HotspotAction.of(HotspotAction.Kind.ELEMENT, group);
      }
    }
    return switch (label) {
      case "FOR" -> HotspotAction.of(HotspotAction.Kind.FOR);
      case "PAINT MAP" -> HotspotAction.of(HotspotAction.Kind.PAINT);
      case "GAME RULES" -> HotspotAction.of(HotspotAction.Kind.RULES);
      case "LANDSCAPE" -> HotspotAction.of(HotspotAction.Kind.LANDSCAPE);
      default -> null;
    };
  }

  void click(int x, int y) {
    final Requester requester = ui.getRequester("cheats");
    HotspotAction meaning = getIconMeaning(requester, x, y); // a click on a picture
    if (meaning == null) {
      final int hotspot = requester.getHotspot(x, y);
      if (hotspot == 0) {
        return;
      }
      meaning = ui.getTexts().getCheatMeanings().get(hotspot - 1);
    }
    final Player player = gameState.getPlayer(deity);
    switch (meaning.kind()) {
      case FOR -> deity = deity == 1 ? 2 : 1;
      case MANA -> {
        final long value = player.getMana() + CHEAT_MANA * meaning.value();
        player.setMana(Math.max(0, Math.min(value, Integer.MAX_VALUE)));
      }
      case ALL, NONE -> {
        for (int group = 0; group < 6; group++) {
          for (int effect = 0; effect < 5; effect++) {
            player.setAvailability(6 * group + effect, meaning.kind() == HotspotAction.Kind.ALL ? 1 : 0);
          }
        }
      }
      case SPELL -> {
        final int slot = 6 * meaning.value() + meaning.second();
        player.setAvailability(slot, player.isEffectGiven(slot) ? 0 : 1);
      }
      case ELEMENT -> {
        boolean all = true;
        for (int effect = 0; effect < 5; effect++) {
          all &= player.isEffectGiven(6 * meaning.value() + effect);
        }
        for (int effect = 0; effect < 5; effect++) {
          player.setAvailability(6 * meaning.value() + effect, all ? 0 : 1);
        }
      }
      case PAINT -> gameState.getProgress().setPaintMode(!gameState.getProgress().isPaintMode());
      case LANDSCAPE -> host.nextWorldType();
      case RULES -> {
        // GAME OPTIONS with the rules open also in a conquest; OK leads back here
        host.openRules(deity);
      }
      case LEVEL -> {
        final int value = gameState.getLevel().getNumber() + meaning.value();
        gameState.getLevel().setNumber(Math.max(0, Math.min(999, value)));
      }
      case OK -> host.showScreen(ScreenMode.GAMEREQ);
      default -> {}
    }
  }

  Requester draw(Picture picture) {
    final Requester requester = ui.getRequester("cheats");
    final Player player = gameState.getPlayer(deity);
    final int worldType = gameState.getLevel().getWorldType() % GameTables.WORLD_TYPES;
    final int conquestLevel = gameState.getLevel().getNumber();
    final boolean[] checks = new boolean[11];
    for (int group = 0; group < 6; group++) {
      boolean all = true;
      for (int effect = 0; effect < 5; effect++) {
        all &= player.isEffectGiven(6 * group + effect);
      }
      checks[3 + group] = all;
    }
    ui.drawRequester(
        picture,
        requester,
        Ui.Values.NONE
            .withFields(
                ui.getTexts().getSide(deity == 1 ? 0 : 1),
                String.format("%,d", player.getMana()).replace(' ', ',').replace('.', ','),
                ui.getTexts().getLandscape(worldType),
                conquestLevel + " " + ui.getTexts().getWorldName(conquestLevel))
            .withChecks(checks)
            .withToggles(gameState.getProgress().isPaintMode()));
    return requester;
  }

  /**
   * The effects' pictures right of their marks; an effect not given is shaded (black, alpha 170).
   */
  void drawIcons(Picture picture, Requester requester) {
    final Player player = gameState.getPlayer(deity);
    for (final ProgramRequesters.CheatIcon icon : ui.getTexts().getCheatIcons()) {
      final Picture iconPicture = getCheatIcon(icon.element(), icon.effect());
      if (iconPicture == null) {
        continue;
      }
      final int x = requester.getCellX(icon.column());
      final int y = requester.getCellY(icon.row());
      picture.blit(iconPicture, x, y);
      if (!player.isEffectGiven(6 * icon.element() + icon.effect())) { // (shaded)
        final Picture shade = new Picture(iconPicture.getWidth(), iconPicture.getHeight());
        shade.fill(Colour.withAlpha(Colour.BLACK, ICON_SHADE_ALPHA));
        picture.blit(shade, x, y);
      }
    }
  }
}
