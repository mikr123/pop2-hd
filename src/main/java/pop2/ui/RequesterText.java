package pop2.ui;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Builds and takes apart the text of a requester: rows of characters in the game's font, one byte each, with a piece of
 * the frame at both ends. Used for the requesters the program adds to those of the original.
 */
final class RequesterText {

  private RequesterText() {
  }

  /**
   * One byte per character; the signs of the frame have the codes from 0x80 on.
   */
  static byte[] toLatin1(String text) {
    return text.getBytes(StandardCharsets.ISO_8859_1);
  }

  static byte[] spaces(int count) {
    final byte[] blank = new byte[count];
    Arrays.fill(blank, (byte) ' ');
    return blank;
  }

  static byte[] concat(byte[]... parts) {
    final ByteArrayOutputStream out = new ByteArrayOutputStream();
    for (final byte[] part : parts) {
      out.writeBytes(part);
    }
    return out.toByteArray();
  }

  static byte[] padRight(byte[] text, int width) {
    return text.length >= width ? text : concat(text, spaces(width - text.length));
  }

  /**
   * Centres a text with spaces (an odd rest: the extra space goes to the left when the width is odd, else to the
   * right).
   */
  static byte[] padCenter(byte[] text, int width) {
    if (text.length >= width) {
      return text;
    }
    final int surplus = width - text.length;
    final int left = (surplus + width % 2) / 2;
    return concat(spaces(left), text, spaces(surplus - left));
  }

  static byte[] stripRight(byte[] text) {
    int end = text.length;
    while (end > 0 && text[end - 1] == ' ') {
      end--;
    }
    return Arrays.copyOf(text, end);
  }

  /**
   * Is nothing between the two pieces of the frame?
   */
  static boolean isBlank(byte[] row) {
    return isBlank(row, 1, row.length - 1);
  }

  static boolean isBlank(byte[] row, int from, int to) {
    for (int index = from; index < to; index++) {
      if (row[index] != ' ') {
        return false;
      }
    }
    return true;
  }

  /**
   * A row with the left and right edge of the frame around its content (inner: the width between them).
   */
  static byte[] framed(byte[] content, int inner) {
    return concat(toLatin1("\u0083"), padRight(content, inner), toLatin1("\u00a1"));
  }

  /**
   * The same row of the frame with other content.
   */
  static byte[] framedLike(byte[] row, byte[] content) {
    return insert(row, 1, row.length - 1, content);
  }

  /**
   * The row with other content from one column up to another.
   */
  static byte[] insert(byte[] row, int from, int to, byte[] content) {
    return concat(Arrays.copyOfRange(row, 0, from), content, Arrays.copyOfRange(row, to, row.length));
  }

  static void addRow(List<byte[]> out, int inner, byte[] content) {
    if (content.length > inner) {
      throw new IllegalStateException("requester row too long");
    }
    out.add(framed(content, inner));
  }

  /**
   * The rows of a requester text (a final line break opens no further row).
   */
  static List<byte[]> split(byte[] text) {
    int end = text.length;
    while (end > 0 && text[end - 1] == '\n') {
      end--;
    }
    final List<byte[]> rows = new ArrayList<>();
    int start = 0;
    for (int index = 0; index <= end; index++) {
      if (index == end || text[index] == '\n') {
        rows.add(Arrays.copyOfRange(text, start, index));
        start = index + 1;
      }
    }
    return rows;
  }

  /**
   * The text of a requester with these rows.
   */
  static byte[] join(List<byte[]> rows) {
    final ByteArrayOutputStream out = new ByteArrayOutputStream();
    for (final byte[] row : rows) {
      out.writeBytes(row);
      out.write('\n');
    }
    return out.toByteArray();
  }

  /**
   * The text with the first `from` replaced by `to`.
   */
  static byte[] replace(byte[] text, byte[] from, byte[] to) {
    final int at = indexOf(text, from, 0);
    return at < 0 ? text : insert(text, at, at + from.length, to);
  }

  /**
   * Where needle is found first, from a place on; -1: nowhere.
   */
  static int indexOf(byte[] haystack, byte[] needle, int from) {
    outer:
    for (int index = from; index + needle.length <= haystack.length; index++) {
      for (int needleIndex = 0; needleIndex < needle.length; needleIndex++) {
        if (haystack[index + needleIndex] != needle[needleIndex]) {
          continue outer;
        }
      }
      return index;
    }
    return -1;
  }

  /**
   * Where needle is found last before a place; -1: nowhere.
   */
  static int lastIndexOf(byte[] haystack, byte[] needle, int before) {
    for (int index = before - needle.length; index >= 0; index--) {
      boolean match = true;
      for (int needleIndex = 0; needleIndex < needle.length && match; needleIndex++) {
        match = haystack[index + needleIndex] == needle[needleIndex];
      }
      if (match) {
        return index;
      }
    }
    return -1;
  }

  /**
   * The top or bottom edge of a button around a label of the given length.
   */
  static byte[] buildButtonEdge(int left, int middle, int right, int labelLength) {
    final byte[] edge = new byte[labelLength + 2];
    Arrays.fill(edge, (byte) middle);
    edge[0] = (byte) left;
    edge[edge.length - 1] = (byte) right;
    return edge;
  }
}
