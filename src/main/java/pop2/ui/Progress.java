package pop2.ui;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import pop2.gfx.Colour;
import pop2.gfx.FlcAnimation;
import pop2.gfx.Formats;
import pop2.gfx.Picture;
import pop2.gfx.ScreenFormats;
import pop2.logic.Bits;
import pop2.logic.LandNote;
import pop2.logic.TileFlag;

/**
 * The animation after a won conquest level, in which the deity is judged and gets its experience points.
 *
 * <p>The progress picture after a won conquest level (125C:9C30), lo-res 320 x 200, one step per call of step() as the
 * original's loop (it waits 4 ticks of its 72.8 Hz timer, about 18 steps per second): the animation DATA/MJUDGE.DAT
 * with the deity's face in the oval, the next opponent as the judge's head, an award statue every 150 levels, the hand
 * throwing one lightning per experience point won, and on the table the won level's landscape regenerated from its seed
 * with the level's land changes replayed.
 */
final class Progress {

  /**
   * Lo-res face positions (x, hair y): the human deity in the oval (125C:A027), the next opponent as the judge's head
   * (125C:A015); where the lightnings land (125C:A039).
   */
  private static final int[] FACE = {46, 59};

  private static final int[] JUDGE = {152, 10};
  private static final int[][] BOLTS = {{96, 30}, {82, 32}, {68, 36}, {52, 38}, {38, 42}};

  /**
   * Land changes kept for the replay (0x80A..0x2214, 3 bytes each).
   */
  static final int REPLAY_MAX = 2222;

  /**
   * Owner ids of parts: the award, and the first of the judge's face.
   */
  private static final int AWARD_ID = 1;

  private static final int JUDGE_ID = 30;

  private final FlcAnimation animation;
  private final byte[] awards;
  private final byte[] hands;
  private final List<Formats.Indexed> faces;
  private final int[] landTable;
  private final byte[] landscape;
  private final List<LandNote> replay;
  private final byte[] picture = new byte[320 * 200];

  /**
   * For the hi-res pictures: which part drew every point last (0 = the animation, CELLS = the land of the table), the
   * parts drawn (owner id -> name, index, x, y, w, h; names 0 judge, 1 award, 2 hand, 3 face), the frame of the
   * animation shown and the points each frame writes.
   */
  private static final int CELLS = 255;

  /**
   * The award pictures (MEMSAWRD): 24 x 97 bytes each; picture 6 is the lightning, colour 0xFF transparent.
   */
  private static final int AWARD_BYTES = 24 * 97;

  private static final int BOLT_AWARD = 6;
  private static final int BOLT_TRANSPARENT = 0xFF;

  /**
   * The hand pictures: 32 x 32 bytes each.
   */
  private static final int HAND_BYTES = 32 * 32;

  /**
   * The little land of the progress screen: the back corner at lo-res (2 * 0x50, 0x7B); the colours of the tiles from
   * entry 0xEA of the land table on.
   */
  private static final int LAND_LEFT = 0x50;

  private static final int LAND_TOP = 0x7B;
  private static final int LAND_COLOURS = 0xEA;

  /**
   * The pictures of the hand: moving, and from HAND_THROWS on drawing back until HAND_THROWN.
   */
  private static final int HAND_THROWS = 8;

  private static final int HAND_THROWN = 15;

  /**
   * A byte with every bit set: the pixels a frame writes differ in a buffer of zeros or of these.
   */
  private static final byte ALL_BITS = (byte) 0xFF;

  private final int[] tiles = new int[64 * 64];
  private int landVersion;
  private final byte[] owner = new byte[320 * 200];
  private final java.util.TreeMap<Integer, int[]> parts = new java.util.TreeMap<>();
  private int shown;
  private final java.util.Map<Integer, int[]> written = new java.util.HashMap<>();
  private final java.util.Map<Long, Part> partCache = new java.util.HashMap<>();
  private final int[] judge;
  private final int points;
  private int left;
  private int frame = 1;
  private int count;
  private boolean throwing;
  private int replayPosition = -1;

  /**
   * Sounds of the last step (8: a lightning lands).
   */
  private final List<Integer> sounds = new ArrayList<>();

  /**
   * landTable: the 0x2FA bytes of the world type's table block (colours of the lo-res land: + 0xEA).
   */
  Progress(
      Path gameDir,
      int[] landTable,
      int[] deityParts,
      int[] judgeFace,
      int newLevel,
      int points,
      byte[] landscape,
      List<LandNote> replay) {
    final Path data = gameDir.resolve("DATA");
    animation = new FlcAnimation(Formats.readFile(data.resolve("MJUDGE.DAT")));
    awards = Formats.readFile(data.resolve("MAWARDS.DAT")); // 7 pictures of 24 x 97; 6 = lightning
    hands = Formats.readFile(data.resolve("MHANDS.DAT")); // 16 pictures of 32 x 32
    faces =
        ScreenFormats.loadLowResSprites(
            Formats.readFile(data.resolve("MEMSFACE.DAT")), Formats.readFile(data.resolve("MEMSFACE.TAB")));
    this.landTable = landTable;
    this.landscape = landscape;
    this.replay = replay;
    animation.apply(0, picture);
    final int award = newLevel / 150;
    if (award != 0) {
      blitRaw(awards, (award - 1) * AWARD_BYTES, 24, 97 - 1, 16, 48, -1, new int[] {1, award - 1, AWARD_ID});
    }
    drawFace(deityParts, FACE[0], FACE[1], 2);
    judge = judgeFace;
    this.points = points;
    left = points;
  }

  /**
   * part: {name, index, owner id} or null.
   */
  private void blitRaw(byte[] source, int offset, int width, int height, int x, int y, int transparent, int[] part) {
    if (part != null) {
      parts.put(part[2], new int[] {part[0], part[1], x, y, width, height});
    }
    final int id = part != null ? part[2] : 0;
    for (int row = 0; row < height; row++) {
      for (int column = 0; column < width; column++) {
        final int value = Bits.unsignedByte(source[offset + row * width + column]);
        if (value != transparent) {
          picture[(y + row) * 320 + x + column] = (byte) value;
          owner[(y + row) * 320 + x + column] = (byte) id;
        }
      }
    }
  }

  private void drawFace(int[] faceParts, int x, int y, int part) {
    final int[][] order = {{2, 16, 32}, {1, 8, 16}, {0, 0, 0}};
    for (int index = 0; index < order.length; index++) {
      final int[] facePart = order[index];
      final int number = facePart[1] + 1 + faceParts[facePart[0]] % 8;
      final Formats.Indexed face = faces.get(number);
      if (part != 0) {
        parts.put(part + index, new int[] {3, number, x, y + facePart[2], face.width(), face.height()});
      }
      if (face.pixels() == null) {
        continue;
      }
      for (int row = 0; row < face.height(); row++) {
        for (int column = 0; column < face.width(); column++) {
          final int value = Bits.unsignedByte(face.pixels()[row * face.width() + column]);
          final int targetY = y + facePart[2] + row;
          if (value != 255 && 0 <= targetY && targetY < 200) {
            picture[targetY * 320 + x + column] = (byte) value;
            owner[targetY * 320 + x + column] = (byte) (part != 0 ? part + index : 0);
          }
        }
      }
    }
  }

  /**
   * The points frame k of the animation writes (whatever the picture holds): found by applying it to two blank
   * pictures.
   */
  private int[] getWrittenPoints(int frameIndex) {
    return written.computeIfAbsent(
        frameIndex,
        unusedKey -> {
          final int[] palette = animation.getPalette();
          final byte[] zeros = new byte[64000];
          final byte[] ones = new byte[64000];
          java.util.Arrays.fill(ones, ALL_BITS);
          animation.apply(frameIndex, zeros);
          animation.apply(frameIndex, ones);
          animation.setPalette(palette);
          int count = 0;
          final int[] points = new int[64000];
          for (int index = 0; index < 64000; index++) {
            if (zeros[index] != 0 || ones[index] != ALL_BITS) {
              points[count++] = index;
            }
          }
          return java.util.Arrays.copyOf(points, count);
        });
  }

  private void drawCell(int x, int y, int tile) {
    if (tiles[y * 64 + x] != tile) {
      tiles[y * 64 + x] = tile;
      landVersion++;
    }
    final int screenX = 2 * (LAND_LEFT + x - y);
    final int screenY = LAND_TOP + (x + y) / 2;
    final int value = LAND_COLOURS + tile < landTable.length ? landTable[LAND_COLOURS + tile] : 0;
    picture[screenY * 320 + screenX] = (byte) value;
    picture[screenY * 320 + screenX + 1] = (byte) value;
    owner[screenY * 320 + screenX] = (byte) CELLS;
    owner[screenY * 320 + screenX + 1] = (byte) CELLS;
  }

  void step() {
    sounds.clear();
    animation.apply(frame, picture); // frames 2..9 in a loop
    for (final int point : getWrittenPoints(frame)) {
      owner[point] = 0;
    }
    shown = frame;
    frame = frame + 1 < animation.getFrameCount() ? frame + 1 : 1;
    count = (count + 1) % 8;
    if (count == 0 && left != 0) {
      throwing = true;
    }
    final int hand = count + (throwing ? HAND_THROWS : 0);
    blitRaw(hands, hand * HAND_BYTES, 32, 32, 147, 52, -1, new int[] {2, hand, 20});
    if (hand == HAND_THROWN) { // the hand throws: a lightning lands
      throwing = false;
      final int[] bolt = BOLTS[points - left];
      blitRaw(
          awards,
          BOLT_AWARD * AWARD_BYTES,
          24,
          97,
          bolt[0],
          bolt[1],
          BOLT_TRANSPARENT,
          new int[] {1, 6, 10 + points - left});
      left--;
      sounds.add(8); // 125C:9E45: sound 8
    }
    drawFace(judge, JUDGE[0], JUDGE[1], JUDGE_ID);
    for (int change = 0; change < 4; change++) { // the level's land changes, replayed
      if (replayPosition < 0) {
        for (int index = 0; index < 64 * 64; index++) {
          drawCell(index % 64, index / 64, Bits.unsignedByte(landscape[4 * index + 1]));
        }
        replayPosition = 0;
      }
      if (replayPosition >= replay.size()) {
        replayPosition = -1;
        break;
      }
      final LandNote entry = replay.get(replayPosition);
      drawCell(entry.x(), entry.y(), entry.tile());
      replayPosition++;
    }
  }

  /**
   * The state as text: lightnings left, replay position, sounds of the last step.
   */
  String describe() {
    return "progress: bolts left "
        + left
        + " replay "
        + (replayPosition < 0 ? "none" : replayPosition)
        + " of "
        + replay.size()
        + " sounds "
        + sounds;
  }

  /**
   * Sounds of the last step (8: a lightning lands).
   */
  List<Integer> getSounds() {
    return sounds;
  }

  /**
   * For a window that draws the picture itself.
   *
   * @param tileClass the class words of the tiles
   */
  Judgement getJudgement(pop2.gfx.HighRes highRes, int[] tileClass) {
    final int[] palette = animation.getPalette();
    final int[] land = new int[tiles.length];
    for (int cell = 0; cell < land.length; cell++) {
      if (!TileFlag.WATER.isIn(tileClass[tiles[cell]])) {
        land[cell] = Colour.opaque(palette[landTable[LAND_COLOURS + tiles[cell]]]);
      }
    }
    int awardNumber = 0;
    MenuSheet.Image award = null;
    final List<MenuSheet.Image> deityFace = new ArrayList<>();
    final List<MenuSheet.Image> judgeFace = new ArrayList<>();
    for (final var entry : parts.entrySet()) {
      final int id = entry.getKey();
      final int[] part = entry.getValue();
      final Picture made = getPartPicture(highRes, part[0], part[1], part[5]).picture();
      if (id == AWARD_ID) {
        awardNumber = part[1];
        award = new MenuSheet.Image(new ScreenArea(0, 0, part[4], part[5]), made, false);
      } else if (part[0] == 3) {
        final boolean judges = id >= JUDGE_ID;
        final ScreenArea area = new ScreenArea(0, part[3] - (judges ? JUDGE[1] : FACE[1]), part[4], part[5]);
        (judges ? judgeFace : deityFace).add(new MenuSheet.Image(area, made, false));
      }
    }
    final double windUp = throwing ? (count + 1.0) / HAND_THROWS : 0;
    return new Judgement(land, landVersion, windUp, points - left, deityFace, judgeFace, awardNumber, award);
  }

  /**
   * The picture doubled onto 640 x 400.
   */
  void draw(Picture target) {
    final int[] palette = animation.getPalette();
    final Picture lowRes = new Picture(320, 200);
    final int[] lowResPixels = lowRes.getPixelsToChange();
    for (int index = 0; index < 320 * 200; index++) {
      lowResPixels[index] = palette[Bits.unsignedByte(picture[index])];
    }
    target.blitScaled(lowRes, 0, 0, 640, 400);
  }

  /**
   * With hi-res pictures: the animation frame shown, the parts on top in their order, each from its hi-res picture, and
   * on top the land of the table and the points the animation drew over a part afterwards (lo-res).
   */
  void drawLayers(Picture target, pop2.gfx.HighRes highRes) {
    target.blitScaled(getPartPicture(highRes, 0, shown, 200).picture(), 0, 0, 640, 400);
    final BitSet covered = new BitSet(320 * 200);
    for (final int[] part : parts.values()) {
      final Part made = getPartPicture(highRes, part[0], part[1], part[5]);
      final Picture image = made.picture();
      final BitSet opaque = made.opaque();
      target.blitScaled(image, 2 * part[2], 2 * part[3], 2 * part[4], 2 * part[5]);
      for (int row = Math.max(0, part[3]); row < Math.min(200, part[3] + part[5]); row++) {
        for (int column = 0; column < Math.min(part[4], 320 - part[2]); column++) {
          if (opaque.get((row - part[3]) * part[4] + column)) {
            covered.set(row * 320 + part[2] + column);
          }
        }
      }
    }
    final Picture over = new Picture(320, 200);
    final int[] overPixels = over.getPixelsToChange();
    for (int index = 0; index < 320 * 200; index++) {
      final int id = Bits.unsignedByte(owner[index]);
      if (id == CELLS || (id == 0 && covered.get(index))) {
        overPixels[index] = Colour.opaque(animation.getPalette()[Bits.unsignedByte(picture[index])]);
      }
    }
    target.blitScaled(over, 0, 0, 640, 400);
  }

  /**
   * A part of the progress screen: its picture and its opaque points, one bit per point (row by row).
   */
  private record Part(Picture picture, BitSet opaque) {
  }

  /**
   * The picture and opaque points of a part (lo-res, the animation's palette), announced with its hi-res file: name 0
   * the animation frame k (frames 0..k applied to a blank picture), 1 award k, 2 hand k, 3 face k; h rows.
   */
  private Part getPartPicture(pop2.gfx.HighRes highRes, int name, int index, int rows) {
    final long key = (long) name << 40 | (long) index << 20 | rows;
    Part made = partCache.get(key);
    if (made == null) {
      final int width;
      final int height;
      final byte[] pixels;
      final int transparent;
      final String file;
      if (name == 0) {
        final byte[] buffer = new byte[64000];
        final int[] palette = animation.getPalette();
        for (int frameIndex = 0; frameIndex <= index; frameIndex++) {
          animation.apply(frameIndex, buffer);
        }
        animation.setPalette(palette);
        width = 320;
        height = 200;
        pixels = buffer;
        transparent = -1;
        file = String.format("lowres/progress/judge_frame_%02d.png", index);
      } else if (name == 1) {
        width = 24;
        height = rows;
        pixels = Arrays.copyOfRange(awards, index * AWARD_BYTES, index * AWARD_BYTES + 24 * rows);
        transparent = index == BOLT_AWARD ? BOLT_TRANSPARENT : -1;
        file = String.format("lowres/progress/award_%d.png", index);
      } else if (name == 2) {
        width = 32;
        height = 32;
        pixels = Arrays.copyOfRange(hands, index * HAND_BYTES, (index + 1) * HAND_BYTES);
        transparent = -1;
        file = String.format("lowres/progress/hand_%02d.png", index);
      } else {
        final Formats.Indexed face = faces.get(index);
        width = face.width();
        height = rows;
        pixels = face.pixels() == null ? new byte[width * height] : face.pixels();
        transparent = 255;
        file = String.format("lowres/progress/face_%02d.png", index);
      }
      final Picture image = new Picture(width, height);
      final int[] imagePixels = image.getPixelsToChange();
      final BitSet opaque = new BitSet(width * height);
      for (int point = 0; point < width * height; point++) {
        final int value = Bits.unsignedByte(pixels[point]);
        if (value != transparent) {
          imagePixels[point] = Colour.opaque(animation.getPalette()[value]);
          opaque.set(point);
        }
      }
      if (highRes != null) {
        highRes.register(image, file);
      }
      made = new Part(image, opaque);
      partCache.put(key, made);
    }
    return made;
  }
}
