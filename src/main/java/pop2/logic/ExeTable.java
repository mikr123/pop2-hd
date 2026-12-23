package pop2.logic;

/**
 * Describes where a table of numbers lies in POP2.EXE. The program contains none of these numbers itself (prices,
 * speeds, search lists ...) but reads them from the user's own copy of the original.
 *
 * <p>A table (or a single value) in POP2.EXE: where it lies, the width of its entries and how many there are.
 * Implemented by {@link Table} (the table block) and {@link CodeTable} (the code segment 01BA); read through {@link
 * GameTables} with value, entry, entries and records.
 *
 * <p>A table holds count records of fields entries each (fields 1: a plain list). A list that the original ends with
 * the mark 0xFF9D has the count END_MARKED; its length is found when it is read.
 */
public interface ExeTable {

  /**
   * The end mark of a list (-99 as a signed word).
   */
  int END_MARK = 0xFF9D;

  /**
   * The count of a list that ends with END_MARK.
   */
  int END_MARKED = -1;

  /**
   * How the entries of a table are stored: their width in bytes and whether they can be negative.
   */
  enum Unit {

    /**
     * A byte, 0 to 255.
     */
    BYTE(1, false),

    /**
     * A byte, -128 to 127.
     */
    SIGNED_BYTE(1, true),

    /**
     * A little-endian word, 0 to 65535.
     */
    WORD(2, false),

    /**
     * A little-endian word, -32768 to 32767.
     */
    SIGNED_WORD(2, true);

    private final int size;

    private final boolean signed;

    Unit(int size, boolean signed) {
      this.size = size;
      this.signed = signed;
    }

    /**
     * Bytes per entry.
     */
    public int getSize() {
      return size;
    }

    /**
     * The entry at exe[at].
     */
    int read(byte[] exe, int at) {
      final int raw = size == 1 ? Bits.unsignedByte(exe[at]) : Bits.wordLittleEndian(exe, at);
      if (!signed) {
        return raw;
      }
      return size == 1 ? (byte) raw : (short) raw;
    }

    /**
     * The raw (unsigned) entry at exe[at], for the end mark.
     */
    int readRaw(byte[] exe, int at) {
      return size == 1 ? Bits.unsignedByte(exe[at]) : Bits.wordLittleEndian(exe, at);
    }
  }

  /**
   * Its offset in the table block or in the code segment.
   */
  int getOffset();

  Unit getUnit();

  /**
   * Number of records (1 for a single value; END_MARKED for a list up to END_MARK).
   */
  int getCount();

  /**
   * Entries per record (1 for a plain list).
   */
  int getFieldCount();

  /**
   * Reading a table at the start of its segment in exe (segment: the table block or the code segment).
   */
  static int getEntryAtOffset(byte[] exe, int segment, ExeTable table, int byteOffset) {
    return table.getUnit().read(exe, segment + table.getOffset() + byteOffset);
  }

  /**
   * Entry number index of a table at the start of its segment in exe.
   */
  static int getEntry(byte[] exe, int segment, ExeTable table, int index) {
    return getEntryAtOffset(exe, segment, table, index * table.getUnit().getSize());
  }

  /**
   * All entries, record after record (a list up to its end mark, without it).
   */
  static int[] getEntries(byte[] exe, int segment, ExeTable table) {
    final Unit unit = table.getUnit();
    final int recordSize = unit.getSize() * table.getFieldCount();
    int records = table.getCount();
    if (records == END_MARKED) {
      records = 0;
      while (unit.readRaw(exe, segment + table.getOffset() + records * recordSize) != END_MARK) {
        records++;
      }
    }
    final int[] values = new int[records * table.getFieldCount()];
    for (int index = 0; index < values.length; index++) {
      values[index] = unit.read(exe, segment + table.getOffset() + index * unit.getSize());
    }
    return values;
  }

  /**
   * All records, each with its fields.
   */
  static int[][] getRecords(byte[] exe, int segment, ExeTable table) {
    final int[] values = getEntries(exe, segment, table);
    final int fields = table.getFieldCount();
    final int[][] records = new int[values.length / fields][fields];
    for (int record = 0; record < records.length; record++) {
      System.arraycopy(values, record * fields, records[record], 0, fields);
    }
    return records;
  }
}
