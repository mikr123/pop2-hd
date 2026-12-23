package pop2.gfx;

/**
 * Which animation an object is drawn with, and how high above the ground its pictures are placed.
 *
 * @param address the sequence entry (byte offset in the sequence table)
 * @param anchorOffset the anchor's height above the ground plus 72 (the original's K)
 */
public record ObjectSequence(int address, int anchorOffset) {
}
