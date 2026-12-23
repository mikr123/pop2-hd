package pop2.gfx;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import pop2.logic.Bits;

/**
 * The game's picture formats.
 *
 * <ul>
 *   <li>.PAL: 256 x (r, g, b), 6-bit VGA values
 *   <li>M* .DAT/.TAB: row-wise RLE (0 = end of row, 1..0x7F = that many colour numbers, 0x80..0xFF = skip 256 - n
 *       pixels)
 *   <li>H* (hi-res, VGA mode 12h): 16 colours in 4 bit planes, with a mask plane
 * </ul>
 */
public final class Formats {

  private Formats() {
  }

  /**
   * Colour number of "no pixel" in the decoded pictures.
   */
  static final int TRANSPARENT = 255;

  static final int H_BLOCK_W = 64;
  static final int H_BLOCK_H = 48;
  private static final int PIECE_W = 32;
  private static final int PIECE_H = 16;
  private static final int EMS_PAGE = 16384;

  /**
   * A run code from 0x80 on skips 256 - code pixels; below it copies that many.
   */
  private static final int SKIP_CODES = 0x80;

  public static byte[] readFile(Path path) {
    try {
      return Files.readAllBytes(path);
    } catch (IOException failure) {
      throw new UncheckedIOException(failure);
    }
  }

  /**
   * A .PAL file as 256 opaque ARGB colours (6-bit values x 4).
   */
  public static int[] loadPalette(Path path) {
    final byte[] data = readFile(path);
    if (data.length != 768) {
      throw new IllegalArgumentException(path + ": expected 768 bytes, got " + data.length);
    }
    final int[] palette = new int[256];
    for (int colour = 0; colour < 256; colour++) {
      final int red = Math.min(Bits.unsignedByte(data[3 * colour]) * 4, 255);
      final int green = Math.min(Bits.unsignedByte(data[3 * colour + 1]) * 4, 255);
      final int blue = Math.min(Bits.unsignedByte(data[3 * colour + 2]) * 4, 255);
      palette[colour] = Colour.of(red, green, blue);
    }
    return palette;
  }

  /**
   * The 16 colours of the hi-res mode: entries 0..15 of an HQAZ0x.PAL.
   */
  public static int[] loadHPalette(Path path) {
    final int[] palette = loadPalette(path);
    return java.util.Arrays.copyOf(palette, 16);
  }

  /**
   * One M* sprite: row-wise RLE into width x height colour numbers.
   */
  public static byte[] decodeRle(byte[] data, int offset, int end, int width, int height) {
    final byte[] canvas = new byte[width * height];
    java.util.Arrays.fill(canvas, (byte) TRANSPARENT);
    int position = offset;
    for (int row = 0; row < height; row++) {
      int target = row * width;
      final int rowEnd = target + width;
      while (true) {
        if (position >= end) {
          throw new IllegalArgumentException("unexpected end of data at row " + row);
        }
        final int code = Bits.unsignedByte(data[position++]);
        if (code == 0) {
          break;
        }
        if (code >= SKIP_CODES) {
          target += 256 - code;
        } else {
          for (int index = 0; index < code; index++) {
            if (target < rowEnd) {
              canvas[target] = data[position + index];
            }
            target++;
          }
          position += code;
        }
      }
    }
    return canvas;
  }

  private static int getPlaneBit(int planeByte, int x) {
    return (planeByte >> (7 - (x & 7))) & 1;
  }

  /**
   * One masked sprite: per row, per 8 pixels: mask, plane 0..3 (mask bit 1 = transparent).
   */
  public static byte[] decodeHMasked(byte[] data, int offset, int width, int height) {
    final int groups = width / 8;
    final byte[] canvas = new byte[width * height];
    for (int y = 0; y < height; y++) {
      for (int x = 0; x < width; x++) {
        final int group = offset + (y * groups + x / 8) * 5;
        if (getPlaneBit(byteOrZero(data, group), x) != 0) {
          canvas[y * width + x] = (byte) TRANSPARENT;
          continue;
        }
        int colour = 0;
        for (int plane = 0; plane < 4; plane++) {
          colour |= getPlaneBit(byteOrZero(data, group + 1 + plane), x) << plane;
        }
        canvas[y * width + x] = (byte) colour;
      }
    }
    return canvas;
  }

  /**
   * bytes past the end of a file read as 0, as the original does.
   */
  private static int byteOrZero(byte[] data, int index) {
    return index < data.length ? Bits.unsignedByte(data[index]) : 0;
  }

  private static byte[] decodePiece(byte[] data, int offset) {
    final byte[] result = new byte[PIECE_W * PIECE_H];
    final int rowBytes = PIECE_W / 8;
    for (int y = 0; y < PIECE_H; y++) {
      final int rowStart = offset + y * rowBytes * 5;
      for (int x = 0; x < PIECE_W; x++) {
        final int byteColumn = x / 8;
        if (getPlaneBit(byteOrZero(data, rowStart + byteColumn), x) != 0) {
          result[y * PIECE_W + x] = (byte) TRANSPARENT;
          continue;
        }
        int colour = 0;
        for (int plane = 0; plane < 4; plane++) {
          colour |= getPlaneBit(byteOrZero(data, rowStart + (plane + 1) * rowBytes + byteColumn), x) << plane;
        }
        result[y * PIECE_W + x] = (byte) colour;
      }
    }
    return result;
  }

  /**
   * Landscape blocks EMSCBLK n: 16-KB pages of 32 x 16 pieces; six .TAB entries (page, offset) per 64 x 48 block, left
   * column then right column; (0, 0) other than the very first entry = empty piece.
   */
  public static List<byte[]> loadHBlockTiles(Path datFile, Path tabFile) {
    final byte[] data = readFile(datFile);
    final byte[] table = readFile(tabFile);
    final int entries = table.length / 4; // (whole 4-byte entries)
    final Map<Long, byte[]> pieces = new HashMap<>();
    final List<byte[]> blocks = new ArrayList<>();
    for (int block = 0; block < entries / 6; block++) {
      final byte[] canvas = new byte[H_BLOCK_W * H_BLOCK_H];
      java.util.Arrays.fill(canvas, (byte) TRANSPARENT);
      for (int pieceIndex = 0; pieceIndex < 6; pieceIndex++) {
        final int entry = 4 * (block * 6 + pieceIndex);
        final int page = Bits.wordLittleEndian(table, entry);
        final int offset = Bits.wordLittleEndian(table, entry + 2);
        if (page == 0 && offset == 0 && !(block == 0 && pieceIndex == 0)) {
          continue;
        }
        final byte[] piece =
            pieces.computeIfAbsent((long) page << 16 | offset, key -> decodePiece(data, page * EMS_PAGE + offset));
        final int pieceX = (pieceIndex / 3) * PIECE_W;
        final int pieceY = (pieceIndex % 3) * PIECE_H;
        for (int y = 0; y < PIECE_H; y++) {
          for (int x = 0; x < PIECE_W; x++) {
            final byte colour = piece[y * PIECE_W + x];
            if (Bits.unsignedByte(colour) != TRANSPARENT) {
              canvas[(pieceY + y) * H_BLOCK_W + pieceX + x] = colour;
            }
          }
        }
      }
      blocks.add(canvas);
    }
    return blocks;
  }

  /**
   * A picture as the original's files hold it: width, height and for every point the number of a colour in the palette
   * (null for an empty record). It becomes a Picture when the palette is known.
   */
  public record Indexed(int width, int height, byte[] pixels) {
  }

  /**
   * EMSSPR / EMSFACES / ...: 6-byte records (page, offset, width, height), masked 4-plane pictures.
   */
  public static List<Indexed> loadHSprites(Path datFile, Path tabFile) {
    final byte[] data = readFile(datFile);
    final byte[] table = readFile(tabFile);
    final List<Indexed> result = new ArrayList<>();
    for (int index = 0; index + 5 < table.length; index += 6) {
      final int page = Bits.wordLittleEndian(table, index);
      final int offset = Bits.wordLittleEndian(table, index + 2);
      final int width = Bits.unsignedByte(table[index + 4]);
      final int height = Bits.unsignedByte(table[index + 5]);
      final int start = page * EMS_PAGE + offset;
      if (width == 0 || height == 0 || width % 8 != 0 || start >= data.length) {
        result.add(new Indexed(0, 0, null));
        continue;
      }
      result.add(new Indexed(width, height, decodeHMasked(data, start, width, height)));
    }
    return result;
  }

  /**
   * HPOINTER: .TAB entries (32-bit offset, width, height).
   */
  public static List<Indexed> loadHPointers(Path datFile, Path tabFile) {
    final byte[] data = readFile(datFile);
    final byte[] table = readFile(tabFile);
    final List<Indexed> result = new ArrayList<>();
    for (int index = 0; index + 5 < table.length; index += 6) {
      final long offset = Bits.toDword(Bits.wordLittleEndian(table, index + 2), Bits.wordLittleEndian(table, index));
      final int width = Bits.unsignedByte(table[index + 4]);
      final int height = Bits.unsignedByte(table[index + 5]);
      if (width == 0 || height == 0 || width % 8 != 0 || offset >= data.length) {
        result.add(new Indexed(0, 0, null));
        continue;
      }
      result.add(new Indexed(width, height, decodeHMasked(data, (int) offset, width, height)));
    }
    return result;
  }

  /**
   * M* sprites with a .TAB of (32-bit offset, width, height) entries, e.g. MPOINTER.
   */
  public static List<Indexed> loadMSprites(Path datFile, Path tabFile) {
    final byte[] data = readFile(datFile);
    final byte[] table = readFile(tabFile);
    final List<long[]> entries = new ArrayList<>();
    for (int index = 0; index + 5 < table.length; index += 6) {
      entries.add(
          new long[] {
            Bits.toDword(Bits.wordLittleEndian(table, index + 2), Bits.wordLittleEndian(table, index)),
            Bits.unsignedByte(table[index + 4]),
            Bits.unsignedByte(table[index + 5])
          });
    }
    final List<Indexed> result = new ArrayList<>();
    for (int index = 0; index < entries.size(); index++) {
      final long offset = entries.get(index)[0];
      final int width = (int) entries.get(index)[1];
      final int height = (int) entries.get(index)[2];
      final long end =
          index + 1 < entries.size() && entries.get(index + 1)[0] > offset ? entries.get(index + 1)[0] : data.length;
      try {
        result.add(
            width != 0
                ? new Indexed(
                    width, height, decodeRle(data, (int) offset, (int) Math.min(end, data.length), width, height))
                : new Indexed(0, 0, null));
      } catch (IllegalArgumentException | ArrayIndexOutOfBoundsException broken) {
        result.add(new Indexed(0, 0, null));
      }
    }
    return result;
  }
}
