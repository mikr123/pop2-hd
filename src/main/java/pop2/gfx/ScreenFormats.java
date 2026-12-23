package pop2.gfx;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import pop2.logic.Bits;

/**
 * The pictures of the original's screens as colour numbers: the font, the element pictures, the backdrop of the deity's
 * face, the game screen's background and the low-resolution sprites. Used by the game's screens and by the tool that
 * enlarges the pictures ({@link Formats} has the sprites and blocks of the land).
 */
public final class ScreenFormats {

  private ScreenFormats() {
  }

  /**
   * HFONT.DAT: glyphs of 16 x 16 points, 4 planes of 16 words each.
   */
  public static byte[][] loadFont(byte[] data) {
    final byte[][] glyphs = new byte[data.length / 128][];
    for (int glyph = 0; glyph < glyphs.length; glyph++) {
      final byte[] pixels = new byte[256];
      for (int plane = 0; plane < 4; plane++) {
        for (int y = 0; y < 16; y++) {
          final int offset = 128 * glyph + 32 * plane + 2 * y;
          final int bits = Bits.wordBigEndian(data, offset);
          for (int x = 0; x < 16; x++) {
            if ((bits >> (15 - x) & 1) != 0) {
              pixels[16 * y + x] |= (byte) (1 << plane);
            }
          }
        }
      }
      glyphs[glyph] = pixels;
    }
    return glyphs;
  }

  /**
   * HELEMENT.DAT: pictures of 64 x 64 points (0-5 lit, 6-11 plain), the 4 planes row by row.
   */
  public static byte[][] loadElements(byte[] data) {
    final byte[][] pictures = new byte[data.length / 2048][];
    for (int picture = 0; picture < pictures.length; picture++) {
      final byte[] pixels = new byte[4096];
      for (int y = 0; y < 64; y++) {
        for (int plane = 0; plane < 4; plane++) {
          for (int byteColumn = 0; byteColumn < 8; byteColumn++) {
            final int bits = Bits.unsignedByte(data[2048 * picture + 32 * y + 8 * plane + byteColumn]);
            for (int bit = 0; bit < 8; bit++) {
              if ((bits >> (7 - bit) & 1) != 0) {
                pixels[64 * y + 8 * byteColumn + bit] |= (byte) (1 << plane);
              }
            }
          }
        }
      }
      pictures[picture] = pixels;
    }
    return pictures;
  }

  /**
   * HPANEL.DAT: the 96 x 128 backdrop of the deity's face, plane after plane.
   */
  public static byte[] loadBackdrop(byte[] data) {
    final byte[] pixels = new byte[96 * 128];
    for (int plane = 0; plane < 4; plane++) {
      for (int y = 0; y < 128; y++) {
        for (int byteColumn = 0; byteColumn < 12; byteColumn++) {
          final int bits = Bits.unsignedByte(data[1536 * plane + 12 * y + byteColumn]);
          for (int bit = 0; bit < 8; bit++) {
            if ((bits >> (7 - bit) & 1) != 0) {
              pixels[96 * y + 8 * byteColumn + bit] |= (byte) (1 << plane);
            }
          }
        }
      }
    }
    return pixels;
  }

  /**
   * A picture of 4 planes stored one after the other (HQAZ.DAT: 640 x 400).
   */
  public static byte[] loadPlanar(Path path, int width, int height) {
    final byte[] data = Formats.readFile(path);
    final int bytesPerRow = width / 8;
    final byte[] pixels = new byte[width * height];
    for (int plane = 0; plane < 4; plane++) {
      final int planeStart = plane * bytesPerRow * height;
      for (int y = 0; y < height; y++) {
        for (int byteColumn = 0; byteColumn < bytesPerRow; byteColumn++) {
          final int landBits = Bits.unsignedByte(data[planeStart + y * bytesPerRow + byteColumn]);
          for (int bitIndex = 0; bitIndex < 8 && landBits != 0; bitIndex++) {
            if ((landBits >> (7 - bitIndex) & 1) != 0) {
              pixels[y * width + 8 * byteColumn + bitIndex] |= (byte) (1 << plane);
            }
          }
        }
      }
    }
    return pixels;
  }

  /**
   * Low-resolution sprites (DATA/M*.DAT + .TAB, 6-byte entries: -, offset, width, height; RLE rows). Transparent = 255.
   */
  public static List<Formats.Indexed> loadLowResSprites(byte[] data, byte[] table) {
    final List<int[]> entries = new ArrayList<>();
    for (int index = 0; index + 5 < table.length; index += 6) {
      entries.add(
          new int[] {
            Bits.wordLittleEndian(table, index + 2),
            Bits.unsignedByte(table[index + 4]),
            Bits.unsignedByte(table[index + 5])
          });
    }
    final List<Formats.Indexed> sprites = new ArrayList<>();
    for (int index = 0; index < entries.size(); index++) {
      final int offset = entries.get(index)[0];
      final int width = entries.get(index)[1];
      final int height = entries.get(index)[2];
      final int end =
          index + 1 < entries.size() && entries.get(index + 1)[0] > offset ? entries.get(index + 1)[0] : data.length;
      try {
        sprites.add(
            width != 0 && height != 0
                ? new Formats.Indexed(
                    width, height, Formats.decodeRle(data, offset, Math.min(end, data.length), width, height))
                : new Formats.Indexed(0, 0, null));
      } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException cutShort) {
        sprites.add(new Formats.Indexed(0, 0, null)); // (the last entry is cut short)
      }
    }
    return sprites;
  }
}
