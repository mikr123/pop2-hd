package pop2.fx;

import java.util.List;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

/**
 * The lettering of the painted menus: gold on stone.
 */
final class StoneLook {

  private static final Color PLAIN = Color.rgb(246, 219, 160);
  private static final Color CHOSEN = Color.rgb(255, 250, 228);
  private static final Color GLOW = Color.rgb(255, 176, 40, 0.95);
  private static final Color SHADOW = Color.rgb(24, 13, 5);

  /**
   * The first of these fonts that the system has is taken.
   */
  private static final List<String> FONTS = List.of("Palatino Linotype", "Book Antiqua", "Constantia", "Georgia");

  private static final String FAMILY = FONTS.stream().filter(Font.getFamilies()::contains).findFirst().orElse("Serif");

  private StoneLook() {
  }

  static Font createFont(double size) {
    return Font.font(FAMILY, FontWeight.BOLD, size);
  }

  static Color getPlain() {
    return PLAIN;
  }

  static Color getChosen() {
    return CHOSEN;
  }

  static Color getGlow() {
    return GLOW;
  }

  static Color getShadow() {
    return SHADOW;
  }
}
