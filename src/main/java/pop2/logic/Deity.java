package pop2.logic;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * The human deity's profile and PLAYER.GOD.
 *
 * <p>What the original keeps between conquest levels (10 bytes, "packed"):
 *
 * <ul>
 *   <li>byte 0: high nibble appearance part 1, low nibble part 2 (0-7 each)
 *   <li>byte 1: high nibble appearance part 3, low nibble unspent experience points
 *   <li>bytes 2-7: experience in the six elements, 0-255 each
 *   <li>bytes 8-9: word, conquest level (low 12 bits, 0-999) | game speed << 12
 * </ul>
 *
 * <p>These live in deity 1's player record at +0x4E (parts 1-3), +0x52..+0x57 (elements), +0x58 (points), the level at
 * 0xB3AA and the speed at 0xB3AC. The deity's "name" on the deity screen is these 10 bytes as a code of 20 letters A-P:
 * every byte mixed with its byte of a 10-byte key (b = ror1(b ^ k) ^ k), the 80-bit buffer rotated right by one bit,
 * every byte two letters, low nibble first. PLAYER.GOD (50 bytes) is the 10 packed bytes and the first 40 bytes of the
 * deity screen's text buffer: the typed name (15 bytes), 0xFF, the 20-letter code (zero terminated).
 */
public final class Deity {

  private static final int GOD_SIZE = 50;
  private static final int TEXT_SIZE = 40;
  private static final int NAME_LENGTH = 15;

  /**
   * The name ends with this byte; only ASCII characters are kept in it.
   */
  private static final byte NAME_END_MARK = (byte) 0xFF;

  private static final int ASCII_LIMIT = 0x80;

  /**
   * The packed word is level + SPEED_UNIT * game speed; the level is at most 999.
   */
  private static final int SPEED_UNIT = 4096;

  private static final int HIGHEST_LEVEL = 999;

  /**
   * The parts of the looks (Player.look).
   */
  private static final int HAIR = 0;

  private static final int EYES = 1;
  private static final int MOUTH = 2;

  /**
   * Looks per part.
   */
  private static final int LOOKS = 8;

  private static final int MAX_EXPERIENCE = 0xFF;

  private final GameState gameState;
  private final byte[] key;
  private final Player player;

  /**
   * The key sits in the code segment right behind the code reader (rol al,1 / xor al,ah / mov [si-1],al / loop and the
   * epilogue that follows).
   */
  public Deity(GameState gameState, byte[] exe) {
    this.gameState = gameState;
    final byte[] signature = Bits.toHex("d0c032c48844ffe2f09d5f075e1f595b58c9cb");
    final int found = Bits.findBytes(exe, signature);
    if (found < 0) {
      throw new IllegalStateException("deity code key not found in POP2.EXE");
    }
    key = Arrays.copyOfRange(exe, found + signature.length, found + signature.length + 10);
    player = gameState.getPlayer(1);
  }

  private static int rotateRight(int value) {
    return Bits.unsignedByte(value / 2 + 128 * value);
  }

  private static int rotateLeft(int value) {
    return Bits.unsignedByte(2 * value + value / 128);
  }

  // -- the code ---------------------------------------------------------------------------------------------------

  String encode(byte[] packed) {
    final int[] mixed = new int[10];
    for (int index = 0; index < 10; index++) {
      final int keyByte = Bits.unsignedByte(key[index]);
      mixed[index] = rotateRight(Bits.unsignedByte(packed[index]) ^ keyByte) ^ keyByte;
    }
    int carry = mixed[9] % 2;
    for (int index = 0; index < 10; index++) { // rotate right through all 80 bits
      final int next = mixed[index] % 2;
      mixed[index] = mixed[index] / 2 + 128 * carry;
      carry = next;
    }
    final StringBuilder code = new StringBuilder();
    for (final int value : mixed) {
      code.append((char) ('A' + value % 16)).append((char) ('A' + value / 16));
    }
    return code.toString();
  }

  /**
   * The 10 packed bytes of a code, or null when it is not 20 letters A-P.
   */
  byte[] decode(String text) {
    final String code = text.strip().toUpperCase();
    if (code.length() != 20) {
      return null;
    }
    for (int index = 0; index < 20; index++) {
      if (code.charAt(index) < 'A' || code.charAt(index) > 'P') {
        return null;
      }
    }
    final int[] mixed = new int[10];
    for (int index = 0; index < 10; index++) {
      mixed[index] = code.charAt(2 * index) - 'A' + 16 * (code.charAt(2 * index + 1) - 'A');
    }
    int carry = mixed[0] / 128;
    for (int index = 9; index >= 0; index--) { // rotate left through all 80 bits
      final int next = mixed[index] / 128;
      mixed[index] = Bits.unsignedByte(2 * mixed[index] + carry);
      carry = next;
    }
    final byte[] packed = new byte[10];
    for (int index = 0; index < 10; index++) {
      final int keyByte = Bits.unsignedByte(key[index]);
      packed[index] = (byte) (rotateLeft(mixed[index] ^ keyByte) ^ keyByte);
    }
    return packed;
  }

  // -- fields -----------------------------------------------------------------------------------------------------

  /**
   * Appearance parts {hair, eyes, mouth} (0-7 each).
   */
  public int[] getParts() {
    return new int[] {player.getLook(HAIR), player.getLook(EYES), player.getLook(MOUTH)};
  }

  public int getExperience(int element) {
    return player.getExperience(element);
  }

  public int getPoints() {
    return player.getPoints();
  }

  private int getLevel() {
    return gameState.getLevel().getNumber();
  }

  private int getSpeed() {
    return gameState.getProgress().getSpeed();
  }

  private static final String[] ELEMENTS = {"people", "vegetation", "earth", "air", "fire", "water"};

  /**
   * looks, points, experience, level, speed, code.
   */
  public String describe() {
    final int[] parts = getParts();
    final StringBuilder text =
        new StringBuilder("deity: looks [" + parts[0] + ", " + parts[1] + ", " + parts[2] + "], points " + getPoints());
    for (int element = 0; element < ELEMENTS.length; element++) {
      text.append(", ").append(ELEMENTS[element]).append(' ').append(getExperience(element));
    }
    return text.append(", level ")
        .append(getLevel())
        .append(", speed ")
        .append(getSpeed())
        .append(", code ")
        .append(getNameCode())
        .toString();
  }

  /**
   * The conquest level the deity is at.
   */
  public int getConquestLevel() {
    return getLevel();
  }

  // -- the deity screen -------------------------------------------------------------------------------------------

  /**
   * One experience point into an element (refused without points or when the element is full at 255).
   */
  public boolean spendPoint(int element) {
    if (getPoints() == 0 || player.getExperience(element) == MAX_EXPERIENCE) {
      return false;
    }
    player.setExperience(element, player.getExperience(element) + 1);
    player.setPoints(getPoints() - 1);
    return true;
  }

  /**
   * Next / previous look of appearance part 0-2 (eight looks each).
   */
  public void cyclePart(int part, int step) {
    player.setLook(part, Math.floorMod(player.getLook(part) + step, LOOKS));
  }

  // -- packing ----------------------------------------------------------------------------------------------------

  byte[] pack() {
    final byte[] packed = new byte[10];
    packed[0] = (byte) (16 * player.getLook(HAIR) + player.getLook(EYES));
    // (| and not +: more than 15 points run into the bits of the mouth, as in the original)
    packed[1] = (byte) (16 * player.getLook(MOUTH) | player.getPointsLowByte());
    for (int element = 0; element < ELEMENTS.length; element++) {
      packed[2 + element] = (byte) player.getExperience(element);
    }
    final int levelAndSpeed = Bits.unsignedWord(getLevel() + SPEED_UNIT * getSpeed());
    packed[8] = (byte) levelAndSpeed;
    packed[9] = (byte) (levelAndSpeed / 256);
    return packed;
  }

  /**
   * Take over 10 packed bytes; false (and nothing changed) when they are not valid.
   */
  boolean unpack(byte[] packed) {
    final int part1 = Bits.unsignedByte(packed[0]) / 16;
    final int part2 = Bits.unsignedByte(packed[0]) % 16;
    final int part3 = Bits.unsignedByte(packed[1]) / 16;
    final int levelAndSpeed = Bits.wordLittleEndian(packed, 8);
    if (part1 > 7 || part2 > 7 || part3 > 7 || levelAndSpeed % SPEED_UNIT > HIGHEST_LEVEL) {
      return false;
    }
    player.setLook(HAIR, part1);
    player.setLook(EYES, part2);
    player.setLook(MOUTH, part3);
    player.setPointsLowByte(Bits.unsignedByte(packed[1]) % 16); // (only the low byte of the word)
    for (int element = 0; element < ELEMENTS.length; element++) {
      player.setExperience(element, Bits.unsignedByte(packed[2 + element]));
    }
    gameState.getLevel().setNumber(levelAndSpeed % SPEED_UNIT);
    gameState.getProgress().setSpeed(levelAndSpeed / SPEED_UNIT);
    return true;
  }

  public String getNameCode() {
    return encode(pack());
  }

  public boolean enterCode(String code) {
    final byte[] packed = decode(code);
    return packed != null && unpack(packed);
  }

  // -- PLAYER.GOD -------------------------------------------------------------------------------------------------

  byte[] buildGodFile(String name) {
    final byte[] text = new byte[TEXT_SIZE];
    final byte[] nameBytes = toAsciiReplacing(name);
    System.arraycopy(nameBytes, 0, text, 0, Math.min(NAME_LENGTH, nameBytes.length));
    text[NAME_LENGTH] = NAME_END_MARK;
    final byte[] code = getNameCode().getBytes(StandardCharsets.US_ASCII);
    System.arraycopy(code, 0, text, NAME_LENGTH + 1, Math.min(code.length, TEXT_SIZE - NAME_LENGTH - 1));
    final byte[] file = new byte[GOD_SIZE];
    System.arraycopy(pack(), 0, file, 0, 10);
    System.arraycopy(text, 0, file, 10, TEXT_SIZE);
    return file;
  }

  private static byte[] toAsciiReplacing(String text) {
    final byte[] bytes = new byte[text.length()];
    for (int index = 0; index < text.length(); index++) {
      final char character = text.charAt(index);
      bytes[index] = (byte) (character < ASCII_LIMIT ? character : '?');
    }
    return bytes;
  }

  public void save(Path path, String name) throws IOException {
    Files.write(path, buildGodFile(name));
  }

  public boolean load(Path path) throws IOException {
    final byte[] data = Files.readAllBytes(path);
    return data.length >= 10 && unpack(Arrays.copyOf(data, 10));
  }
}
