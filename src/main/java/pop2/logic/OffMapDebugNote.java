package pop2.logic;

/**
 * Debugging aid: a figure that was found outside the map, which must never happen. Keeps its address and a copy of its
 * 52-byte record for the problem report POPSAVE/OFF_MAP.TXT.
 */
public record OffMapDebugNote(int object, byte[] record) {
}
