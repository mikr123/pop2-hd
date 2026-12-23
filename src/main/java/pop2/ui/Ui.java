package pop2.ui;

import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import pop2.gfx.Formats;
import pop2.gfx.HighRes;
import pop2.gfx.Picture;
import pop2.gfx.Scaling;
import pop2.gfx.ScreenFormats;
import pop2.logic.Bits;

/**
 * Pictures of the menus and requesters, and drawing requesters on a 640 x 400 picture.
 *
 * <ul>
 *   <li>Font DATA/HFONT.DAT: 102 glyphs of 16 x 16 pixels, 4 bit planes of 32 bytes each (rows of 2 bytes); a character
 *       c below 0x80 is glyph c - 32, the frame and button characters 0x80-0xAA are glyphs c - 0x45. Colour 13 is the
 *       requester background. Behind them the program's umlauts Ä, Ö, Ü ({@link UmlautGlyphs}).
 *   <li>DATA/HELEMENT.DAT: 12 element pictures of 64 x 64 (rows of 4 planes x 8 bytes); 0-5 lit, 6-11 plain.
 *   <li>DATA/HPANEL.DAT: the backdrop behind the deity face, 96 x 128, four planes one after the other.
 * </ul>
 */
public final class Ui {

  /**
   * Requester background and the colour behind input fields.
   */
  private static final int BACKGROUND = 13;

  static final int FIELD_BACKGROUND = 12;

  /**
   * (part, sprite base, lo-res y) of the deity face: mouth, eyes, hair (hair on top).
   */
  private static final int[][] FACE_PARTS = {{2, 16, 80}, {1, 8, 64}, {0, 0, 48}};

  static final int FACE_X = 248;
  private static final int BACKDROP_X = 2 * (FACE_X - 8);
  private static final int BACKDROP_Y = 2 * (48 - 8);

  private final Texts texts;
  private final byte[][] font;
  private final byte[][] elements;
  private final byte[] backdrop;
  private final List<Formats.Indexed> icons;
  private final List<Formats.Indexed> faces;
  private final List<Formats.Indexed> fullScreenIcons;
  private final byte[] titlePixels;
  private final int[] titlePalette;
  private int[] palette;
  private final Map<Long, Picture> cache = new HashMap<>();
  private final Map<Integer, Picture> elementBases = new HashMap<>();
  private Picture title;

  /**
   * Hi-res pictures (null: none); hiResOk: the palette's colour 6 is that of world type 0 (else pictures with colour 6
   * keep the original).
   */
  private HighRes highRes;

  private boolean hiResOk = true;

  Ui(Path gameDir, byte[] exe, int[] palette) {
    texts = new Texts(exe);
    final Path data = gameDir.resolve("DATA");
    font = UmlautGlyphs.appendTo(ScreenFormats.loadFont(Formats.readFile(data.resolve("HFONT.DAT"))));
    elements = ScreenFormats.loadElements(Formats.readFile(data.resolve("HELEMENT.DAT")));
    backdrop = ScreenFormats.loadBackdrop(Formats.readFile(data.resolve("HPANEL.DAT")));
    icons = Formats.loadHSprites(data.resolve("EMSICONS.DAT"), data.resolve("EMSICONS.TAB"));
    faces = Formats.loadHSprites(data.resolve("EMSFACES.DAT"), data.resolve("EMSFACES.TAB"));
    fullScreenIcons = Formats.loadHSprites(data.resolve("EMSICON1.DAT"), data.resolve("EMSICON1.TAB"));
    titlePixels = Formats.readFile(data.resolve("MTITLE.DAT"));
    titlePalette = Formats.loadPalette(data.resolve("MTITLE.PAL"));
    setPalette(palette);
  }

  void setPalette(int[] newPalette) {
    palette = newPalette;
    cache.clear();
    elementBases.clear();
    title = null;
  }

  void setHighRes(HighRes value) {
    highRes = value;
    cache.clear();
    elementBases.clear();
    title = null;
  }

  /**
   * Announces the hi-res version of a picture made from the colour numbers; pictures with colour 6 keep the original
   * outside world type 0.
   */
  private Picture registerHiRes(Picture picture, String name, byte[] colourNumbers) {
    if (highRes != null && picture != null && (hiResOk || colourNumbers == null || !isUsingColour6(colourNumbers))) {
      highRes.register(picture, name);
    }
    return picture;
  }

  private static boolean isUsingColour6(byte[] colourNumbers) {
    for (final byte value : colourNumbers) {
      if (value == 6) {
        return true;
      }
    }
    return false;
  }

  int getColour(int number) {
    return palette[number];
  }

  // -- pictures --------------------------------------------------------------------------------------------------

  private Picture createPicture(byte[] colourNumbers, int width, int height, int transparent) {
    final int[] pixels = new int[width * height];
    for (int index = 0; index < pixels.length; index++) {
      final int number = Bits.unsignedByte(colourNumbers[index]);
      pixels[index] = number == transparent ? 0 : palette[number];
    }
    return new Picture(width, height, pixels);
  }

  /**
   * A glyph with the requester background transparent.
   */
  Picture getGlyph(int glyph) {
    final Picture cached = cache.get(1L << 32 | glyph);
    if (cached != null) {
      return cached;
    }
    final Picture picture = createPicture(font[glyph], 16, 16, BACKGROUND);
    if (glyph < Sign.FIRST_UMLAUT_GLYPH) {
      registerHiRes(picture, String.format("font/glyph_%04d.png", glyph), font[glyph]);
    } else if (highRes != null) { // an umlaut: put together from the hi-res letter and full stop
      final Picture letter = getGlyph(UmlautGlyphs.getLetterGlyph(glyph));
      final Picture stop = getGlyph(UmlautGlyphs.getStopGlyph());
      final HighRes pictures = highRes;
      highRes.registerComposite(
          picture,
          (width, height) -> {
            final int side = 16 * Math.max(1, (Math.max(width, height) + 15) / 16);
            final int[] built =
                UmlautGlyphs.buildHighRes(
                    glyph, pictures.getScaled(letter, side, side), pictures.getScaled(stop, side, side), side);
            return side == width && side == height ? built : Scaling.scaleSmoothly(built, side, side, width, height);
          });
    }
    cache.put(1L << 32 | glyph, picture);
    return picture;
  }

  /**
   * An EMSICONS picture (null: none).
   */
  Picture getIcon(int number) {
    return getSprite(icons, 2, number);
  }

  /**
   * An EMSICON1 picture (the FULL SCREEN panel; null: none).
   */
  Picture getFullScreenIcon(int number) {
    return getSprite(fullScreenIcons, 6, number);
  }

  /**
   * An EMSFACES picture. The original draws only an even number of rows: the last row of a face part with an odd height
   * is left out.
   */
  private Picture getFace(int number) {
    return getSprite(faces, 3, number);
  }

  private Picture getSprite(List<Formats.Indexed> bank, int bankKey, int number) {
    if (number < 0 || number >= bank.size() || bank.get(number).pixels() == null) {
      return null;
    }
    return cache.computeIfAbsent(
        (long) bankKey << 32 | number,
        unusedKey -> {
          final Formats.Indexed sprite = bank.get(number);
          final int height = bankKey == 3 ? sprite.height() / 2 * 2 : sprite.height();
          final byte[] shown = java.util.Arrays.copyOf(sprite.pixels(), sprite.width() * height);
          final String name =
              switch (bankKey) {
                case 2 -> String.format("icons_panel/icons_%04d.png", number);
                case 3 -> String.format("faces/faces_%04d.png", number);
                default -> String.format("icons_fullscreen/icons_%04d.png", number);
              };
          return registerHiRes(createPicture(shown, sprite.width(), height, 255), name, shown);
        });
  }

  /**
   * DATA/MTITLE.DAT in its own palette (320 x 200).
   */
  Picture getTitle() {
    if (title == null) {
      final int[] pixels = new int[320 * 200];
      for (int index = 0; index < pixels.length; index++) {
        pixels[index] = titlePalette[Bits.unsignedByte(titlePixels[index])];
      }
      title = new Picture(320, 200, pixels);
      if (highRes != null) {
        highRes.register(title, "lowres/title_320x200.png");
      }
    }
    return title;
  }

  /**
   * The picture of element i for experience e (deity screen): the left half is lit from the bottom in e / 16 steps of 4
   * rows, the right half in e % 16 steps.
   */
  Picture getElementPicture(int element, int experience) {
    return cache.computeIfAbsent(
        4L << 32 | element << 8 | experience,
        unusedKey -> {
          final byte[] lit = elements[element];
          final byte[] gauge = elements[6 + element].clone();
          for (int y = 0; y < 64; y++) {
            final int step = y / 4;
            for (int x = 0; x < 64; x++) {
              final boolean shown = x < 32 ? step >= 16 - experience / 16 : step >= 16 - experience % 16;
              if (shown) {
                gauge[64 * y + x] = lit[64 * y + x];
              }
            }
          }
          final Picture picture = createPicture(gauge, 64, 64, -1);
          if (highRes != null) {
            final Picture litPicture = elementBases.computeIfAbsent(element, this::buildElementBase);
            final Picture plainPicture = elementBases.computeIfAbsent(6 + element, this::buildElementBase);
            highRes.registerComposite(
                picture,
                (width, height) ->
                    HighRes.buildElementGauge(highRes, litPicture, plainPicture, experience, width, height));
          }
          return picture;
        });
  }

  /**
   * Lit (0-5) and plain (6-11) element pictures with their hi-res versions.
   */
  private Picture buildElementBase(int number) {
    return registerHiRes(
        createPicture(elements[number], 64, 64, -1),
        String.format("elements/element_%04d.png", number),
        elements[number]);
  }

  /**
   * The deity face on its backdrop: parts {hair, eyes, mouth}, each one of 8 looks.
   */
  void drawFace(Picture target, int[] parts, int dx, int dy) {
    final Picture panel =
        cache.computeIfAbsent(
            5L << 32,
            unusedKey ->
                registerHiRes(createPicture(backdrop, 96, 128, -1), "screens/panel_backdrop_96x128.png", backdrop));
    target.blit(panel, dx + BACKDROP_X, dy + BACKDROP_Y);
    for (final int[] part : FACE_PARTS) {
      final Picture picture = getFace(part[1] + 1 + parts[part[0]] % 8);
      if (picture != null) {
        target.blit(picture, dx + 2 * FACE_X, dy + 2 * part[2]);
      }
    }
  }

  /**
   * Where the picture of an element lies in the deity requester, relative to its corner.
   */
  static ScreenPoint getElementPosition(int element) {
    return new ScreenPoint(64 + 96 * (element % 3), 64 + 80 * (element / 3));
  }

  // -- text and requesters ---------------------------------------------------------------------------------------

  void drawText(Picture target, int x, int y, String text) {
    final byte[] characters = toAsciiReplacing(text);
    for (int index = 0; index < characters.length; index++) {
      final int glyph = Sign.glyphIndex(Bits.unsignedByte(characters[index]));
      if (0 <= glyph && glyph < font.length) {
        target.blit(getGlyph(glyph), x + 16 * index, y);
      }
    }
  }

  /**
   * Text with line breaks, as the original prints it (125C:249F): column in characters, y in pixels; every line starts
   * at the column.
   */
  void drawTextBlock(Picture target, int column, int y, String text, int x0, int y0) {
    final String[] lines = text.split("\n", -1);
    for (int line = 0; line < lines.length; line++) {
      drawText(target, x0 + Requester.CELL * column, y0 + y + Requester.CELL * line, lines[line]);
    }
  }

  /**
   * Characters above 0x7F become '?'; the umlauts stay.
   */
  private static byte[] toAsciiReplacing(String text) {
    final byte[] characters = new byte[text.length()];
    for (int index = 0; index < text.length(); index++) {
      final char character = text.charAt(index);
      characters[index] = (byte) (Sign.isText(character) ? character : '?');
    }
    return characters;
  }

  Requester getRequester(String name) {
    final Texts.Template template = texts.getTemplate(name);
    return new Requester(template.line(), template.text(), template.column(), template.englishText());
  }

  /**
   * What a requester shows besides its text: values, input texts, check boxes, rule marks, the input field with the
   * cursor (-1: none), marks 0x88 on / off.
   */
  record Values(Object[] fields, String[] inputs, boolean[] checks, boolean[] marks, int focus, boolean[] toggles) {

    static final Values NONE =
        new Values(new Object[0], new String[0], new boolean[0], new boolean[0], -1, new boolean[0]);

    Values withFields(Object... newFields) {
      return new Values(newFields, inputs, checks, marks, focus, toggles);
    }

    Values withInputs(int newFocus, String... newInputs) {
      return new Values(fields, newInputs, checks, marks, newFocus, toggles);
    }

    Values withChecks(boolean... newChecks) {
      return new Values(fields, inputs, newChecks, marks, focus, toggles);
    }

    Values withMarks(boolean... newMarks) {
      return new Values(fields, inputs, checks, newMarks, focus, toggles);
    }

    Values withToggles(boolean... newToggles) {
      return new Values(fields, inputs, checks, marks, focus, newToggles);
    }
  }

  void drawRequester(Picture target, Requester requester, Values values) {
    target.fill(
        palette[BACKGROUND],
        requester.getLeft(),
        requester.getTop(),
        Requester.CELL * requester.getWidth(),
        Requester.CELL * requester.getHeight());
    int toggleIndex = 0;
    for (int row = 0; row < requester.getRows().size(); row++) {
      final byte[] signs = requester.getRows().get(row);
      for (int column = 0; column < signs.length; column++) {
        int sign = Bits.unsignedByte(signs[column]);
        if (sign == Sign.TOGGLE_OFF) {
          // a mark: 0x88 off, 0x89 on (125C:1E16)
          final int index = toggleIndex++;
          sign = index < values.toggles().length && values.toggles()[index] ? Sign.TOGGLE_ON : Sign.TOGGLE_OFF;
        }
        if (sign == Sign.SPACE) {
          continue;
        }
        if (sign == Sign.RULE_MARK) {
          final int index = findCell(requester.getMarks(), row, column);
          sign = index >= 0 && index < values.marks().length && values.marks()[index] ? Sign.TICK : Sign.CROSS;
        } else if (sign == Sign.CHECK_BOX) {
          final int index = findCell(requester.getChecks(), row, column);
          sign = index < values.checks().length && values.checks()[index] ? Sign.TICK : Sign.CHECK_BOX;
        } else if (sign == Sign.VALUE_FIELD || sign == Sign.INPUT_END) {
          continue;
        } else if (isX(signs, column) && isX(signs, column + 1)
            || column > 0 && isX(signs, column - 1) && isX(signs, column)) {
          continue;
        }
        final int glyph = Sign.glyphIndex(sign);
        if (0 <= glyph && glyph < font.length) {
          target.blit(getGlyph(glyph), requester.getCellX(column), requester.getCellY(row));
        }
      }
    }
    for (int index = 0; index < Math.min(requester.getFields().size(), values.fields().length); index++) {
      final Requester.GridCell field = requester.getFields().get(index);
      drawText(
          target,
          requester.getCellX(field.column()),
          requester.getCellY(field.row()),
          String.valueOf(values.fields()[index]));
    }
    for (int index = 0; index < Math.min(requester.getInputs().size(), values.inputs().length); index++) {
      final Requester.GridSpan input = requester.getInputs().get(index);
      final int x = requester.getCellX(input.column() + 1);
      final int y = requester.getCellY(input.row());
      final int length = input.end() - input.column() - 1;
      target.fill(palette[FIELD_BACKGROUND], x, y, Requester.CELL * length, Requester.CELL);
      final String value = values.inputs()[index];
      drawText(target, x, y, value.substring(0, Math.max(0, Math.min(value.length(), length))));
      if (values.focus() == index) {
        final int cursor = Math.min(value.length(), input.end() - input.column() - 2);
        target.drawHorizontalLine(palette[10], x + 16 * cursor, x + 16 * cursor + 13, y + 14, 2);
      }
    }
  }

  private static boolean isX(byte[] signs, int column) {
    return 0 <= column && column < signs.length && signs[column] == 'X';
  }

  private static int findCell(List<Requester.GridCell> cells, int row, int column) {
    for (int index = 0; index < cells.size(); index++) {
      if (cells.get(index).isAt(row, column)) {
        return index;
      }
    }
    return -1;
  }

  /**
   * The help requester of an effect slot: its icon and its text.
   */
  Requester drawHelp(Picture picture, int slot) {
    final Requester requester = getRequester("help");
    drawRequester(picture, requester, Ui.Values.NONE);
    final Picture icon = getIcon(texts.getIconOfSlot(slot));
    if (icon != null) {
      picture.blit(icon, requester.getLeft() + 32, requester.getTop() + 64);
    }
    drawTextBlock(picture, 2, 128, texts.getHelp(slot), requester.getLeft(), requester.getTop());
    return requester;
  }

  Texts getTexts() {
    return texts;
  }

  void setHiResOk(boolean hiResOk) {
    this.hiResOk = hiResOk;
  }
}
