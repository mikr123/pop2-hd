package pop2.gfx;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import pop2.logic.Bits;

/**
 * DATA/MJUDGE.DAT: an animation in the FLC style (Autodesk animator). A 12-byte header chunk (size, type 0xAF12, frame
 * count, width, height); then frames (type 0xF1FA: number of sub-chunks, 8 reserved bytes, sub-chunks with 4-byte size
 * and 2-byte type). Sub-chunks: 4 palette (6-bit values), 15 whole picture (byte runs per row), 7 changes (word runs
 * per line), 18 (empty). The original reads the frames one after the other; after the last it continues with frame 2
 * (frame 1 is the full picture).
 */
public final class FlcAnimation {

  /**
   * The magic words of an FLC file and of its frames; a line packet with this bit skips lines.
   */
  private static final int FLC_MAGIC = 0xAF12;

  private static final int FRAME_MAGIC = 0xF1FA;
  private static final int SKIP_LINES_BIT = 0x4000;

  private final byte[] data;
  private final int width;
  private final int height;
  private final List<int[]> frames = new ArrayList<>();
  private int[] palette = new int[256];

  public FlcAnimation(byte[] data) {
    this.data = data;
    final int size = readDword(0);
    if (readWord(4) != FLC_MAGIC) {
      throw new IllegalArgumentException("not an FLC header");
    }
    final int frameCount = readWord(6);
    width = readWord(8);
    height = readWord(10);
    Arrays.fill(palette, Colour.BLACK);
    int position = size;
    for (int index = 0; index < frameCount; index++) {
      if (readWord(position + 4) != FRAME_MAGIC) {
        break;
      }
      final int chunks = readWord(position + 6);
      int chunk = position + 16;
      frames.add(new int[] {chunk, chunks});
      for (int sub = 0; sub < chunks; sub++) {
        chunk += readDword(chunk);
      }
      position = chunk;
    }
  }

  public int getFrameCount() {
    return frames.size();
  }

  private int byteAt(int offset) {
    return Bits.unsignedByte(data[offset]);
  }

  private int readWord(int offset) {
    return byteAt(offset) | byteAt(offset + 1) << 8;
  }

  private int readDword(int offset) {
    return readWord(offset) | readWord(offset + 2) << 16;
  }

  /**
   * Apply frame k (0-based) to the 320 x 200 picture.
   */
  public void apply(int frameIndex, byte[] picture) {
    int chunk = frames.get(frameIndex)[0];
    for (int sub = 0; sub < frames.get(frameIndex)[1]; sub++) {
      final int chunkSize = readDword(chunk);
      final int chunkType = readWord(chunk + 4);
      int position = chunk + 6;
      if (chunkType == 4) {
        final int[] newPalette = palette.clone();
        final int packets = readWord(position);
        position += 2;
        int colour = 0;
        for (int packet = 0; packet < packets; packet++) {
          colour += byteAt(position);
          final int colours = byteAt(position + 1) == 0 ? 256 : byteAt(position + 1);
          position += 2;
          for (int index = 0; index < colours; index++) {
            int argb = Colour.BLACK;
            for (int channel = 0; channel < 3; channel++) {
              final int value = byteAt(position + 3 * index + channel);
              argb |= Math.min(255, value * 4 + value / 16) << (16 - 8 * channel);
            }
            newPalette[colour + index] = argb;
          }
          position += 3 * colours;
          colour += colours;
        }
        palette = newPalette;
      } else if (chunkType == 15) {
        for (int y = 0; y < height; y++) {
          position++; // (packet count, not used)
          int x = 0;
          while (x < width) {
            final int runLength = data[position++];
            if (runLength < 0) {
              System.arraycopy(data, position, picture, y * width + x, -runLength);
              position -= runLength;
              x -= runLength;
            } else {
              Arrays.fill(picture, y * width + x, y * width + x + runLength, data[position]);
              position++;
              x += runLength;
            }
          }
        }
      } else if (chunkType == 7) {
        final int lines = readWord(position);
        position += 2;
        int y = 0;
        for (int line = 0; line < lines; line++) {
          int packetCount;
          while (true) {
            packetCount = (short) readWord(position);
            position += 2;
            if (packetCount >= 0) {
              break;
            }
            if ((packetCount & SKIP_LINES_BIT) != 0) {
              y -= packetCount; // skip lines
            } else {
              picture[y * width + width - 1] = (byte) packetCount; // last pixel of the line
            }
          }
          int x = 0;
          for (int packet = 0; packet < packetCount; packet++) {
            x += byteAt(position);
            final int runLength = data[position + 1];
            position += 2;
            if (runLength > 0) {
              System.arraycopy(data, position, picture, y * width + x, 2 * runLength);
              position += 2 * runLength;
              x += 2 * runLength;
            } else {
              for (int repeat = 0; repeat < -runLength; repeat++) {
                picture[y * width + x + 2 * repeat] = data[position];
                picture[y * width + x + 2 * repeat + 1] = data[position + 1];
              }
              position += 2;
              x -= 2 * runLength;
            }
          }
          y++;
        }
      }
      chunk += chunkSize;
    }
  }

  public int[] getPalette() {
    return palette;
  }

  public void setPalette(int[] palette) {
    this.palette = palette;
  }
}
