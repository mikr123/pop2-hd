package pop2.graphicstool;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import pop2.gfx.Colour;
import pop2.gfx.FlcAnimation;
import pop2.gfx.Formats;
import pop2.gfx.HighRes;
import pop2.gfx.Picture;
import pop2.gfx.ScreenFormats;
import pop2.logic.Bits;

/**
 * All pictures of the original the game has hi-res versions for, 1:1, under the names it looks for in the folder
 * highres. Empty pictures are left out.
 */
final class OriginalPictures {

  private static final String LAND_BLOCKS = "blocks_";
  private static final int NO_TRANSPARENT_COLOUR = -1;
  private static final int TRANSPARENT = 255;
  private static final int BLOCK_WIDTH = 64;
  private static final int BLOCK_HEIGHT = 48;

  /**
   * The progress picture: its size, the award statues (one after the other, with a gap) and the hands.
   */
  private static final int LOW_RES_WIDTH = 320;

  private static final int LOW_RES_HEIGHT = 200;
  private static final int AWARDS = 7;
  private static final int AWARD_BYTES = 2328;
  private static final int AWARD_WIDTH = 24;
  private static final int AWARD_HEIGHT = 97;
  private static final int HANDS = 16;
  private static final int HAND_SIZE = 32;

  private final Path data;
  private final Map<String, Picture> pictures = new LinkedHashMap<>();

  private OriginalPictures(Path gameDir) {
    data = gameDir.resolve("DATA");
  }

  static Map<String, Picture> read(Path gameDir) {
    final OriginalPictures reader = new OriginalPictures(gameDir);
    reader.readWorlds();
    reader.readScreens();
    reader.readTitle();
    reader.readProgressPicture();
    return reader.pictures;
  }

  /**
   * Whether the picture is a block of the land (its outline must stay exact).
   */
  static boolean isLandBlock(String name) {
    return name.startsWith(LAND_BLOCKS);
  }

  /**
   * The groups for --only: the first folder of the names.
   */
  static Set<String> getGroups(Map<String, Picture> pictures) {
    final Set<String> groups = new LinkedHashSet<>();
    for (final String name : pictures.keySet()) {
      groups.add(name.substring(0, name.indexOf('/')));
    }
    return groups;
  }

  /**
   * The blocks of the land, the figures and objects and the game screen's background, per world type.
   */
  private void readWorlds() {
    final byte[] background = ScreenFormats.loadPlanar(data.resolve("HQAZ.DAT"), 2 * LOW_RES_WIDTH, 2 * LOW_RES_HEIGHT);
    final String[] worlds = HighRes.getWorlds();
    for (int world = 0; world < worlds.length; world++) {
      final String suffix = world + "_" + worlds[world];
      final int[] palette = loadPalette(world);
      final List<byte[]> blocks =
          Formats.loadHBlockTiles(data.resolve("EMSCBLK" + world + ".DAT"), data.resolve("EMSCBLK" + world + ".TAB"));
      for (int index = 0; index < blocks.size(); index++) {
        add(
            String.format(LAND_BLOCKS + "%s/block_%04d.png", suffix, index),
            new Formats.Indexed(BLOCK_WIDTH, BLOCK_HEIGHT, blocks.get(index)),
            palette,
            TRANSPARENT);
      }
      addSprites("sprites_" + suffix + "/spr", "EMSSPR-" + world, palette);
      add(
          "screens/game_background_" + suffix + "_640x400.png",
          new Formats.Indexed(2 * LOW_RES_WIDTH, 2 * LOW_RES_HEIGHT, background),
          palette,
          NO_TRANSPARENT_COLOUR);
    }
  }

  private int[] loadPalette(int world) {
    return Formats.loadHPalette(data.resolve("HQAZ0" + world + ".PAL"));
  }

  /**
   * The icons, faces, pointers, elements, the font and the face's backdrop (in the colours of world type 0).
   */
  private void readScreens() {
    final int[] palette = loadPalette(0);
    addSprites("icons_panel/icons", "EMSICONS", palette);
    addSprites("icons_fullscreen/icons", "EMSICON1", palette);
    addSprites("faces/faces", "EMSFACES", palette);
    addAll(
        "pointers/ptr_%04d.png",
        Formats.loadHPointers(data.resolve("HPOINTER.DAT"), data.resolve("HPOINTER.TAB")), palette);
    final byte[][] elements = ScreenFormats.loadElements(Formats.readFile(data.resolve("HELEMENT.DAT")));
    for (int index = 0; index < elements.length; index++) {
      add(
          String.format("elements/element_%04d.png", index),
          new Formats.Indexed(64, 64, elements[index]),
          palette,
          NO_TRANSPARENT_COLOUR);
    }
    final byte[][] glyphs = ScreenFormats.loadFont(Formats.readFile(data.resolve("HFONT.DAT")));
    for (int index = 0; index < glyphs.length; index++) {
      add(
          String.format("font/glyph_%04d.png", index),
          new Formats.Indexed(16, 16, glyphs[index]),
          palette,
          NO_TRANSPARENT_COLOUR);
    }
    add(
        "screens/panel_backdrop_96x128.png",
        new Formats.Indexed(96, 128, ScreenFormats.loadBackdrop(Formats.readFile(data.resolve("HPANEL.DAT")))),
        palette,
        NO_TRANSPARENT_COLOUR);
  }

  /**
   * The main menu's picture and the low-resolution pointers.
   */
  private void readTitle() {
    final int[] palette = Formats.loadPalette(data.resolve("MTITLE.PAL"));
    add(
        "lowres/title_320x200.png",
        new Formats.Indexed(LOW_RES_WIDTH, LOW_RES_HEIGHT, Formats.readFile(data.resolve("MTITLE.DAT"))),
        palette,
        NO_TRANSPARENT_COLOUR);
    addAll(
        "lowres/pointers_lo/mpointer_%02d.png",
        Formats.loadMSprites(data.resolve("MPOINTER.DAT"), data.resolve("MPOINTER.TAB")), palette);
  }

  /**
   * The picture after a won level: the frames of its animation, the awards, the hands and the parts of the faces.
   */
  private void readProgressPicture() {
    final FlcAnimation animation = new FlcAnimation(Formats.readFile(data.resolve("MJUDGE.DAT")));
    final byte[] frame = new byte[LOW_RES_WIDTH * LOW_RES_HEIGHT];
    for (int index = 0; index < animation.getFrameCount(); index++) {
      animation.apply(index, frame);
      add(
          String.format("lowres/progress/judge_frame_%02d.png", index),
          new Formats.Indexed(LOW_RES_WIDTH, LOW_RES_HEIGHT, frame),
          animation.getPalette(),
          NO_TRANSPARENT_COLOUR);
    }
    final int[] palette = animation.getPalette();
    final byte[] awards = Formats.readFile(data.resolve("MAWARDS.DAT"));
    for (int index = 0; index < AWARDS; index++) {
      add(
          "lowres/progress/award_" + index + ".png",
          cut(awards, index * AWARD_BYTES, AWARD_WIDTH, AWARD_HEIGHT),
          palette,
          index == AWARDS - 1 ? TRANSPARENT : NO_TRANSPARENT_COLOUR); // (the last one is the lightning)
    }
    final byte[] hands = Formats.readFile(data.resolve("MHANDS.DAT"));
    for (int index = 0; index < HANDS; index++) {
      add(
          String.format("lowres/progress/hand_%02d.png", index),
          cut(hands, index * HAND_SIZE * HAND_SIZE, HAND_SIZE, HAND_SIZE),
          palette,
          NO_TRANSPARENT_COLOUR);
    }
    addAll(
        "lowres/progress/face_%02d.png",
        ScreenFormats.loadLowResSprites(
            Formats.readFile(data.resolve("MEMSFACE.DAT")), Formats.readFile(data.resolve("MEMSFACE.TAB"))),
        palette);
  }

  private static Formats.Indexed cut(byte[] bytes, int offset, int width, int height) {
    return new Formats.Indexed(width, height, java.util.Arrays.copyOfRange(bytes, offset, offset + width * height));
  }

  private void addSprites(String prefix, String file, int[] palette) {
    addAll(
        prefix + "_%04d.png", Formats.loadHSprites(data.resolve(file + ".DAT"), data.resolve(file + ".TAB")), palette);
  }

  private void addAll(String namePattern, List<Formats.Indexed> sprites, int[] palette) {
    for (int index = 0; index < sprites.size(); index++) {
      add(String.format(namePattern, index), sprites.get(index), palette, TRANSPARENT);
    }
  }

  private void add(String name, Formats.Indexed picture, int[] palette, int transparent) {
    if (picture.pixels() == null) {
      return;
    }
    final int[] pixels = new int[picture.width() * picture.height()];
    boolean empty = true;
    for (int index = 0; index < pixels.length; index++) {
      final int colour = Bits.unsignedByte(picture.pixels()[index]);
      pixels[index] = colour == transparent ? 0 : Colour.opaque(palette[colour]);
      empty &= colour == transparent;
    }
    if (!empty) {
      pictures.put(name, new Picture(picture.width(), picture.height(), pixels));
    }
  }
}
