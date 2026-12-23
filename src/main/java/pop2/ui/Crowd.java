package pop2.ui;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import pop2.gfx.Formats;
import pop2.logic.Bits;
import pop2.logic.ExeSegment;
import pop2.logic.Fixes;

/**
 * The spectators in the colosseum, drawn from DATA/HBARS.DAT: the more people a deity has, the more of its seats are
 * taken.
 *
 * <p>DATA/HBARS.DAT: the spectators in the Colosseum (01BA:5BC8). 2 deities x 4 positions within a byte (2-pixel steps)
 * x 4 pictures, each 6 rows of 5 words (mask, then 4 planes; mask bit 0 = spectator pixel) = 16 pixels. Deity 1 / 2
 * have 73 seats each (code tables 01BA:5D38 / 5E60: x in 2-pixel units, y = row * 160); the number of spectators is the
 * deity's population >> 11, at most 73.
 */
final class Crowd {

  /**
   * Screen x of the first seat byte (screen byte 0x3E).
   */
  private static final int BASE_X = 496;

  private static final int SEATS = 73;

  private final byte[] pictures;

  /**
   * [deity - 1][seat] = {x in 2-pixel units, y * 160}.
   */
  private final int[][][] seats = new int[2][SEATS][];

  /**
   * The seat tables of the two deities in the code segment (01BA): x, y words.
   */
  private static final int[] SEAT_TABLES = {0x5D38, 0x5E60};

  /**
   * HBARS.DAT: per deity four seat columns of four frames of 60 bytes.
   */
  private static final int DEITY_PICTURE_BYTES = 4 * 240;

  Crowd(Path gameDir, byte[] exe) {
    pictures = Formats.readFile(gameDir.resolve("DATA").resolve("HBARS.DAT"));
    final int codeBase = ExeSegment.CODE.getFileOffset(exe);
    for (int deity = 0; deity < 2; deity++) {
      for (int seat = 0; seat < SEATS; seat++) {
        final int entry = codeBase + SEAT_TABLES[deity] + 4 * seat;
        seats[deity][seat] = new int[] {Bits.wordLittleEndian(exe, entry), Bits.wordLittleEndian(exe, entry + 2)};
      }
    }
  }

  private static int getPictureOffset(int deity, int seatX, int frame) {
    return (deity - 1) * DEITY_PICTURE_BYTES + 240 * ((seatX & 7) >> 1) + 60 * frame;
  }

  /**
   * One pixel of a spectator over the colour number old (01BA:5CB3). Row 0 as meant: (old if keep else 0) | bits. From
   * row 1 on the plane segment is not reset (bug list point 59): plane 0 keeps the old bit, the picture's plane-0 bit
   * goes into plane 3, which is masked a second time: bit 3 = (old3 & keep) | (bit0 & keep) | bit3.
   */
  static int compose(int old, boolean keep, int bits, int row) {
    final int keepBit = keep ? 1 : 0;
    if (row == 0) {
      return (keep ? old : 0) | bits;
    }
    return (old & 1)
        | (((old >> 1 & 1 & keepBit) | (bits >> 1 & 1)) << 1)
        | (((old >> 2 & 1 & keepBit) | (bits >> 2 & 1)) << 2)
        | (((old >> 3 & 1 & keepBit) | (bits & 1 & keepBit) | (bits >> 3 & 1)) << 3);
  }

  /**
   * (01BA:5BC8) The spectators of both deities composed in colour numbers over the background (AND mask, OR planes):
   * pixel index (y * 640 + x) -> colour number. The picture of each spectator (one of 4) comes from a value v = mouse x
   * + mouse y + tick (lo-res mouse, 16 bits) that is rotated left by one bit before each spectator, plus the last plane
   * word of the previous spectator's picture (0 for the first of a deity): picture ((w + v) & 6) / 2. v runs on from
   * deity 1 to deity 2. The number is the low word of population >> 11 as a signed number, at most 73.
   */
  Map<Integer, Integer> compose(long[] populations, int mouseX, int mouseY, int tick, byte[] background) {
    final Map<Integer, Integer> colours = new HashMap<>();
    int value = Bits.unsignedWord(mouseX + mouseY + tick);
    for (int deity = 1; deity <= 2; deity++) {
      final long population = populations[deity - 1];
      if (population == 0) {
        continue;
      }
      final int count = Math.min((short) (population >> 11), SEATS);
      int last = 0;
      for (int seat = 0; seat < count; seat++) {
        value = Bits.unsignedWord((value << 1) | (value >> 15));
        final int seatX = seats[deity - 1][seat][0];
        final int seatY = seats[deity - 1][seat][1];
        final int frame = ((last + value) & 6) >> 1;
        final int offset = getPictureOffset(deity, seatX, frame);
        last = Bits.wordLittleEndian(pictures, offset + 58);
        final int x = BASE_X + 16 * (seatX >> 3);
        final int y = seatY / 160;
        for (int row = 0; row < 6; row++) {
          for (int column = 0; column < 16; column++) {
            final int byteIndex = column >> 3;
            final int bit = 7 - (column & 7);
            final boolean keep = (pictures[offset + 10 * row + byteIndex] >> bit & 1) != 0;
            int bits = 0;
            for (int plane = 0; plane < 4; plane++) {
              bits |= (pictures[offset + 10 * row + 2 * (plane + 1) + byteIndex] >> bit & 1) << plane;
            }
            final int pixel = (y + row) * OriginalScreen.WIDTH + x + column;
            final Integer before = colours.get(pixel);
            final int old = before != null ? before : background[pixel];
            colours.put(pixel, compose(old, keep, bits, Fixes.isActive(59) ? 0 : row));
          }
        }
      }
    }
    return colours;
  }
}
