package pop2.ui;

import static pop2.ui.OriginalScreen.HEIGHT;
import static pop2.ui.OriginalScreen.WIDTH;

import java.nio.file.Path;
import java.util.List;
import pop2.gfx.Colour;
import pop2.gfx.Formats;
import pop2.gfx.GameData;
import pop2.gfx.HighRes;
import pop2.gfx.Picture;
import pop2.gfx.ScreenFormats;
import pop2.logic.GameState;
import pop2.logic.GameTables;

/**
 * The pictures of the game screen in the colours of the world type shown, and their hi-res versions.
 */
final class WorldPictures {

  private final GameState gameState;
  private final Path gameDir;
  private final Path dataDir;

  /**
   * 0-3: this graphics set for the whole run; -1: that of the world type.
   */
  private final int fixedType;

  private final byte[] backgroundPixels;
  private int worldType = -1;
  private GameData gameData;
  private int[] palette;
  private Picture background;
  private List<Picture> icons = List.of();
  private List<Picture> pointers = List.of();

  /**
   * The hi-res pictures (null: none), and whether they are shown; registered stay their pictures either way.
   */
  private HighRes highRes;

  private boolean highResShown = true;

  WorldPictures(GameState gameState, Path gameDir, int fixedType) {
    this.gameState = gameState;
    this.gameDir = gameDir;
    this.fixedType = fixedType;
    dataDir = gameDir.resolve("DATA");
    backgroundPixels = ScreenFormats.loadPlanar(dataDir.resolve("HQAZ.DAT"), WIDTH, HEIGHT);
    followWorldType();
  }

  /**
   * Loads the pictures and the palette of the game's world type; false when they are shown already.
   */
  boolean followWorldType() {
    final int wanted = fixedType >= 0 ? fixedType : gameState.getLevel().getWorldType() % GameTables.WORLD_TYPES;
    if (wanted == worldType) {
      return false;
    }
    worldType = wanted;
    load();
    return true;
  }

  private void load() {
    gameData = new GameData(gameDir, worldType);
    palette = Formats.loadHPalette(dataDir.resolve("HQAZ0" + worldType + ".PAL"));
    background = Picture.fromIndexed(backgroundPixels, WIDTH, HEIGHT, palette);
    icons = colour(Formats.loadHSprites(dataDir.resolve("EMSICONS.DAT"), dataDir.resolve("EMSICONS.TAB")));
    pointers = colour(Formats.loadHPointers(dataDir.resolve("HPOINTER.DAT"), dataDir.resolve("HPOINTER.TAB")));
    if (highRes != null) {
      registerHighRes();
    }
  }

  /**
   * The sprites in the present palette (null for an empty one).
   */
  private List<Picture> colour(List<Formats.Indexed> sprites) {
    return sprites.stream()
        .map(
            sprite ->
                sprite.pixels() == null
                    ? null
                    : Picture.fromIndexed(sprite.pixels(), sprite.width(), sprite.height(), palette))
        .toList();
  }

  /**
   * Hi-res pictures from now on (null: none).
   */
  void setHighRes(HighRes value) {
    highRes = value;
    load();
  }

  boolean isInHighRes() {
    return highRes != null;
  }

  /**
   * The hi-res pictures to draw with; null when there are none or they are switched off.
   */
  HighRes getShownHighRes() {
    return highResShown ? highRes : null;
  }

  void setHighResShown(boolean shown) {
    highResShown = shown;
  }

  /**
   * Whether the hi-res pictures of the user interface fit this world type. They have the colours of world type 0, and
   * colour 6 differs elsewhere: pictures with it keep the original there.
   */
  boolean isUiInHighRes() {
    return Colour.rgbOf(palette[6]) == Colour.rgbOf(Colour.of(140, 132, 0));
  }

  /**
   * The names of the hi-res versions of the world type's pictures.
   */
  private void registerHighRes() {
    final String world = worldType + "_" + HighRes.getWorlds()[worldType];
    highRes.register(background, "screens/game_background_" + world + "_640x400.png");
    for (int index = 0; index < gameData.getBlocks().size(); index++) {
      highRes.register(gameData.getBlocks().get(index), String.format("blocks_%s/block_%04d.png", world, index));
    }
    for (int index = 0; index < gameData.getSprites().size(); index++) {
      highRes.register(gameData.getSprites().get(index), String.format("sprites_%s/spr_%04d.png", world, index));
    }
    final List<Formats.Indexed> iconSprites =
        Formats.loadHSprites(dataDir.resolve("EMSICONS.DAT"), dataDir.resolve("EMSICONS.TAB"));
    for (int index = 0; index < icons.size(); index++) {
      if (isUiInHighRes() || !isUsingColour6(iconSprites.get(index))) {
        highRes.register(icons.get(index), String.format("icons_panel/icons_%04d.png", index));
      }
    }
    final List<Formats.Indexed> pointerSprites =
        Formats.loadHPointers(dataDir.resolve("HPOINTER.DAT"), dataDir.resolve("HPOINTER.TAB"));
    for (int index = 0; index < pointers.size(); index++) {
      if (isUiInHighRes() || !isUsingColour6(pointerSprites.get(index))) {
        highRes.register(pointers.get(index), String.format("pointers/ptr_%04d.png", index));
      }
    }
  }

  /**
   * Does the picture use colour 6? (its hi-res version has the colour of world type 0)
   */
  private static boolean isUsingColour6(Formats.Indexed sprite) {
    if (sprite == null || sprite.pixels() == null) {
      return false;
    }
    for (final byte value : sprite.pixels()) {
      if (value == 6) {
        return true;
      }
    }
    return false;
  }

  byte[] getBackgroundPixels() {
    return backgroundPixels;
  }

  int getWorldType() {
    return worldType;
  }

  GameData getGameData() {
    return gameData;
  }

  /**
   * The 16 colours of the world type shown.
   */
  int[] getPalette() {
    return palette;
  }

  Picture getBackground() {
    return background;
  }

  /**
   * A picture of EMSICONS, null when there is none with this number.
   */
  Picture getIcon(int number) {
    return number >= 0 && number < icons.size() ? icons.get(number) : null;
  }

  /**
   * A pointer of HPOINTER, null when there is none with this number.
   */
  Picture getPointer(int number) {
    return number < pointers.size() ? pointers.get(number) : null;
  }
}
