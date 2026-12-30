package pop2.ui;

import java.nio.file.Files;
import java.nio.file.Path;
import pop2.install.ProgramFolder;

/**
 * The painted symbols of the effects, elements and commands, which go with the painted look. They lie in the folder
 * menu_signs of the figures and are named after the numbers of the original's pictures.
 */
final class PaintedSigns {

  private static final Path FOLDER = ProgramFolder.findFigures().resolve("menu_signs");
  private static final boolean AVAILABLE = Files.isDirectory(FOLDER);

  private PaintedSigns() {
  }

  static boolean isAvailable() {
    return AVAILABLE;
  }

  /**
   * number: that of the EMSICON1 picture.
   */
  static Path findPanelPicture(int number) {
    return FOLDER.resolve(String.format("panel_%02d.png", number));
  }

  static Path findElement(int element, boolean lit) {
    return FOLDER.resolve("element_" + element + (lit ? "" : "_dull") + ".png");
  }
}
