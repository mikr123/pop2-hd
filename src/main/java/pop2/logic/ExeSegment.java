package pop2.logic;

/**
 * The parts of POP2.EXE the program reads texts, tables and values from. The original's code is divided into segments;
 * this gives the place of each in the file, which follows from the header of the EXE.
 */
public enum ExeSegment {

  /**
   * The main code segment (01BA at run time).
   */
  CODE(0x0018),

  /**
   * The interface segment with the requester texts (125C).
   */
  INTERFACE(0x10BA),

  /**
   * The sound functions' segment (1DF1).
   */
  SOUND(0x1C4F);

  private static final int PARAGRAPH = 16;
  private static final int HEADER_PARAGRAPHS = 8;

  private final int paragraph;

  ExeSegment(int paragraph) {
    this.paragraph = paragraph;
  }

  /**
   * The file offset of the segment in POP2.EXE.
   */
  public int getFileOffset(byte[] exe) {
    final int headerParagraphs = Bits.wordLittleEndian(exe, HEADER_PARAGRAPHS);
    return (headerParagraphs + paragraph) * PARAGRAPH;
  }
}
