package pop2.graphicstool;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import javax.imageio.ImageIO;
import pop2.gfx.Colour;
import pop2.gfx.Picture;

/**
 * Reads and writes the pictures as PNG files and manages the work folder of the tool.
 */
final class PictureFiles {

  private PictureFiles() {
  }

  static Picture read(Path file) throws IOException {
    final BufferedImage image = ImageIO.read(file.toFile());
    if (image == null) {
      throw new IOException("not a picture: " + file);
    }
    final int width = image.getWidth();
    final int height = image.getHeight();
    return new Picture(width, height, image.getRGB(0, 0, width, height, null, 0, width));
  }

  /**
   * Writes the picture (without an alpha channel when it is opaque) by way of a temporary file.
   */
  static void write(Picture picture, Path file) throws IOException {
    final int[] pixels = picture.getPixels();
    boolean opaque = true;
    for (final int pixel : pixels) {
      opaque &= Colour.isOpaque(pixel);
    }
    final int width = picture.getWidth();
    final BufferedImage image =
        new BufferedImage(
            width, picture.getHeight(), opaque ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB);
    image.setRGB(0, 0, width, picture.getHeight(), pixels, 0, width);
    Files.createDirectories(file.toAbsolutePath().getParent());
    final Path unfinished = file.resolveSibling(file.getFileName() + ".part");
    ImageIO.write(image, "png", unfinished.toFile());
    Files.move(unfinished, file, StandardCopyOption.REPLACE_EXISTING);
  }

  /**
   * Deletes a work folder of the tool with everything in it (nothing happens when it does not exist).
   */
  static void deleteFolder(Path folder) throws IOException {
    if (!Files.isDirectory(folder)) {
      return;
    }
    Files.walkFileTree(
        folder,
        new SimpleFileVisitor<>() {
          @Override
          public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
            Files.delete(file);
            return FileVisitResult.CONTINUE;
          }

          @Override
          public FileVisitResult postVisitDirectory(Path visited, IOException failure) throws IOException {
            Files.delete(visited);
            return FileVisitResult.CONTINUE;
          }
        });
  }
}
