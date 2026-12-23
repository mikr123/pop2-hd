package pop2.gfx;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import pop2.logic.Bits;
import pop2.logic.CodeTable;
import pop2.logic.ExeTable;
import pop2.logic.Sequence;
import pop2.logic.Table;

/**
 * Everything that is needed to draw one of the four worlds. Loaded from the original's files; another world type has
 * its own.
 *
 * <p>The pictures and drawing tables of one world type: landscape blocks EMSCBLK n, object sprites EMSSPR-n, animation
 * sequences HSEQ.ANI and frames HFRAME.ANI, and the small tables of POP2.EXE (found by short search patterns).
 */
public final class GameData {

  /**
   * The words a table starts with, to find it in POP2.EXE: the building sequences, the walker sequences (at 01BA:2C36)
   * and the sequences of the settlement parts; the shape table is the bytes 0 - 15, fifteen zeros and 0x0F.
   */
  private static final int[] BUILDING_SEQUENCE_START = {0x204, 0x204, 0xF60};

  private static final int[] WALKER_SEQUENCE_START = {0x0000, 0x0FF0, 0x1090};
  private static final int WALKER_SEQUENCES = 0x2C36;
  private static final int[] SETTLEMENT_PART_SEQUENCE_START = {0x0000, 0x0254, 0x0264, 0x02E8};
  private static final byte SHAPE_SIGNATURE_END = 0x0F;

  private final byte[] exe;

  /**
   * Block-shape class of every tile (corner bits in the low nibble).
   */
  private final byte[] shape;

  private final int[] buildingSequences;
  private final int[] buildingCapacity;
  private final int[] heroSequences;
  private final int[] settlementPartSequences;
  private final int[] tileClass;

  /**
   * Walker sequences: [1] deity 1, [2] everybody else (8 graphics classes each).
   */
  private final int[][] walkerSequences = new int[3][];

  private final int codeSegment;
  private final byte[] sequences;
  private final byte[] frames;
  private final List<Picture> blocks = new ArrayList<>();

  /**
   * Sprite pictures by number; null for an empty record. Cropped variants are appended.
   */
  private final List<Picture> sprites = new ArrayList<>();

  private final Map<Long, Integer> crops = new HashMap<>();

  public GameData(Path gameDir, int style) {
    exe = Formats.readFile(gameDir.resolve("POP2.EXE"));
    final byte[] signature = new byte[32];
    for (int index = 0; index < 16; index++) {
      signature[index] = (byte) index;
    }
    signature[31] = SHAPE_SIGNATURE_END;
    final int shapeTable = Bits.findBytes(exe, signature);
    shape = java.util.Arrays.copyOfRange(exe, shapeTable, shapeTable + 256);
    buildingSequences = findWords(BUILDING_SEQUENCE_START, Table.SIZES);
    // people a building of each sub type holds per flag step (flag height)
    buildingCapacity = findWords(new int[] {4, 8, 12, 16, 20, 25}, Table.SIZES);
    final int[] walkerWords = findWords(WALKER_SEQUENCE_START, 28);
    walkerSequences[1] = java.util.Arrays.copyOfRange(walkerWords, 0, 8);
    walkerSequences[2] = java.util.Arrays.copyOfRange(walkerWords, 8, 16);
    heroSequences = java.util.Arrays.copyOfRange(walkerWords, 16, 28); // walkers with flag bit 0x02 (heroes)
    codeSegment = Bits.findBytes(exe, wordsToBytes(WALKER_SEQUENCE_START)) - WALKER_SEQUENCES;
    // the walls and outbuildings around big settlements
    settlementPartSequences = findWords(SETTLEMENT_PART_SEQUENCE_START, 35);
    final int[] settlementBlock = new int[19];
    for (int index = 0; index < 17; index++) {
      settlementBlock[index] = index + 1;
    }
    settlementBlock[17] = 40;
    settlementBlock[18] = 100;
    final int tableBlock = Bits.findBytes(exe, wordsToBytes(settlementBlock));
    tileClass = new int[Table.TILES];
    if (tableBlock >= 0) {
      System.arraycopy(ExeTable.getEntries(exe, tableBlock, Table.TILE_CLASS), 0, tileClass, 0, tileClass.length);
    }
    final Path dataDir = gameDir.resolve("DATA");
    sequences = Formats.readFile(dataDir.resolve("HSEQ.ANI"));
    frames = Formats.readFile(dataDir.resolve("HFRAME.ANI"));
    final int[] palette = Formats.loadHPalette(dataDir.resolve("HQAZ0" + style + ".PAL"));
    for (final byte[] block :
        Formats.loadHBlockTiles(
            dataDir.resolve("EMSCBLK" + style + ".DAT"), dataDir.resolve("EMSCBLK" + style + ".TAB"))) {
      blocks.add(Picture.fromIndexed(block, Formats.H_BLOCK_W, Formats.H_BLOCK_H, palette));
    }
    for (final Formats.Indexed sprite :
        Formats.loadHSprites(
            dataDir.resolve("EMSSPR-" + style + ".DAT"), dataDir.resolve("EMSSPR-" + style + ".TAB"))) {
      sprites.add(
          sprite.pixels() == null
              ? null
              : Picture.fromIndexed(sprite.pixels(), sprite.width(), sprite.height(), palette));
    }
  }

  private static byte[] wordsToBytes(int[] words) {
    final byte[] bytes = new byte[2 * words.length];
    for (int index = 0; index < words.length; index++) {
      bytes[2 * index] = (byte) words[index];
      bytes[2 * index + 1] = (byte) (words[index] >> 8);
    }
    return bytes;
  }

  private int[] findWords(int[] words, int count) {
    final int position = Bits.findBytes(exe, wordsToBytes(words));
    if (position < 0) {
      throw new IllegalStateException("table not found in POP2.EXE");
    }
    final int[] values = new int[count];
    for (int index = 0; index < count; index++) {
      values[index] = Bits.wordLittleEndian(exe, position + 2 * index);
    }
    return values;
  }

  /**
   * Entry number index of a table of the code segment.
   */
  public int getEntry(CodeTable table, int index) {
    return ExeTable.getEntryAtOffset(exe, codeSegment, table, index * table.getUnit().getSize());
  }

  /**
   * Field number field of record number record.
   */
  public int getEntry(CodeTable table, int record, int field) {
    return getEntry(table, record * table.getFieldCount() + field);
  }

  /**
   * The sprites that glow as lightning, one bit per sprite number (made on first use).
   */
  private BitSet boltSprites;

  /**
   * Whether the sprite belongs to one of the two lightning columns (sequences 0xD30, 0xD34) or is a cut-off variant of
   * one: these glow with the bloom.
   */
  boolean isBoltSprite(int sprite) {
    if (boltSprites == null) {
      boltSprites = new BitSet();
      for (final int sequence : new int[] {Sequence.BOLT, Sequence.BOLT_2}) {
        for (final FramePart part : getFrameParts(sequence)) {
          boltSprites.set(part.sprite());
        }
      }
      for (final Map.Entry<Long, Integer> crop : crops.entrySet()) {
        if (boltSprites.get((int) (crop.getKey() >> 32))) {
          boltSprites.set(crop.getValue());
        }
      }
    }
    return sprite >= 0 && boltSprites.get(sprite);
  }

  /**
   * The class bits of a tile (0x400: lava crater, 8: water).
   */
  public int getTileClassBits(int tile) {
    return tileClass[tile];
  }

  public boolean isDrawable(int sprite) {
    return sprite >= 0 && sprite < sprites.size() && sprites.get(sprite) != null;
  }

  /**
   * Number of a sprite variant with only the top `rows` logic rows (made on demand).
   */
  int getCroppedSprite(int sprite, int logicRows) {
    final long key = (long) sprite << 32 | logicRows;
    return crops.computeIfAbsent(
        key,
        unusedKey -> {
          final Picture picture = sprites.get(sprite);
          sprites.add(picture.topRows(Math.min(picture.getHeight(), 2 * logicRows)));
          final int variant = sprites.size() - 1;
          if (boltSprites != null && boltSprites.get(sprite)) {
            boltSprites.set(variant); // a cut-off piece of a lightning column glows as lightning
          }
          return variant;
        });
  }

  private static int signed8(byte value) {
    return value;
  }

  /**
   * All parts of the frame a sequence entry points to; the fourth field of a frame record is the word index of the next
   * part (0 = last).
   */
  private List<FramePart> getFrameParts(int seqAddr, int step) {
    final List<FramePart> parts = new ArrayList<>();
    final int entry = seqAddr + 4 * step;
    if (entry < 0 || entry + 2 > sequences.length) {
      return parts;
    }
    int frameWord = (short) Bits.wordBigEndian(sequences, entry);
    while (frameWord >= 0 && frameWord * 2 + 6 <= frames.length && parts.size() < 16) {
      final int frame = frameWord * 2;
      parts.add(
          new FramePart(
              signed8(frames[frame]), signed8(frames[frame + 1]), Bits.wordBigEndian(frames, frame + 2) / 12));
      frameWord = Bits.wordBigEndian(frames, frame + 4);
      if (frameWord == 0) {
        break;
      }
    }
    return parts;
  }

  /**
   * The parts of the first frame of a sequence entry.
   */
  List<FramePart> getFrameParts(int seqAddr) {
    return getFrameParts(seqAddr, 0);
  }

  byte[] getShape() {
    return shape;
  }

  int[] getBuildingSequences() {
    return buildingSequences;
  }

  int[] getBuildingCapacity() {
    return buildingCapacity;
  }

  int[] getHeroSequences() {
    return heroSequences;
  }

  int[] getSettlementPartSequences() {
    return settlementPartSequences;
  }

  int[] getTileClass() {
    return tileClass;
  }

  int[][] getWalkerSequences() {
    return walkerSequences;
  }

  public byte[] getSequences() {
    return sequences;
  }

  public List<Picture> getBlocks() {
    return blocks;
  }

  public List<Picture> getSprites() {
    return sprites;
  }
}
