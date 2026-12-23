package pop2.ui;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import pop2.gfx.Colour;
import pop2.gfx.Picture;
import pop2.logic.Bits;

/**
 * Text in a system font (the game's font has no small letters), word-wrapped into a width. Drawn with AWT into the
 * picture.
 */
final class SystemText {

  private static final int LINE_HEIGHT = 12;

  private SystemText() {
  }

  static void draw(Picture target, int x, int y, int width, int maxLines, String text, int argb) {
    final BufferedImage image = new BufferedImage(width, LINE_HEIGHT * maxLines + 4, BufferedImage.TYPE_INT_ARGB);
    final Graphics2D graphics = image.createGraphics();
    graphics.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
    graphics.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 11));
    graphics.setColor(new Color(argb, true));
    final FontMetrics metrics = graphics.getFontMetrics();
    final List<String> lines = new ArrayList<>();
    String line = "";
    for (final String word : text.split("\\s+")) {
      if (!line.isEmpty() && metrics.stringWidth(line + " " + word) > width) {
        lines.add(line);
        line = word;
      } else {
        line = (line + " " + word).strip();
      }
    }
    lines.add(line);
    for (int index = 0; index < Math.min(maxLines, lines.size()); index++) {
      graphics.drawString(lines.get(index), 0, LINE_HEIGHT * index + metrics.getAscent());
    }
    graphics.dispose();
    for (int row = 0; row < image.getHeight(); row++) {
      for (int column = 0; column < width; column++) {
        final int pixel = image.getRGB(column, row);
        final int alpha = Colour.alphaOf(pixel);
        final int targetX = x + column;
        final int targetY = y + row;
        if (alpha == 0 || targetX < 0 || targetY < 0 || targetX >= target.getWidth() || targetY >= target.getHeight()) {
          continue;
        }
        final int index = targetY * target.getScale() * target.getInnerWidth() + targetX * target.getScale();
        final int under = target.getPixels()[index];
        int blended = Colour.BLACK;
        for (int shift = 0; shift <= 16; shift += 8) {
          final int top = Bits.unsignedByte(pixel >> shift);
          final int bottom = Bits.unsignedByte(under >> shift);
          blended |= ((top * alpha + bottom * (255 - alpha)) / 255) << shift;
        }
        target.fill(blended, targetX, targetY, 1, 1);
      }
    }
  }
}
