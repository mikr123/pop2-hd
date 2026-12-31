package pop2.land3d;

import com.jme3.math.ColorRGBA;
import java.util.List;
import java.util.stream.IntStream;
import pop2.gfx.Colour;
import pop2.gfx.GameData;
import pop2.gfx.Picture;
import pop2.logic.Tile;

/**
 * The colours of the land, taken from the original's pictures of the world at run time: one for each kind of ground.
 */
final class LandColours {

  /**
   * Some slopes of the original's blocks, whose number is the tile's.
   */
  private static final int[] COAST_BLOCKS = {4, 8, 12};

  private static final int[] HILL_BLOCKS = {Tile.HILLS + 4, Tile.HILLS + 8, Tile.HILLS + 12};

  private final List<Picture> blocks;

  LandColours(GameData gameData) {
    blocks = gameData.getBlocks();
  }

  ColorRGBA getSea() {
    return average(Tile.WATER);
  }

  ColorRGBA getGrass() {
    return average(Tile.GRASS);
  }

  ColorRGBA getCoast() {
    return average(COAST_BLOCKS);
  }

  ColorRGBA getHill() {
    return average(HILL_BLOCKS);
  }

  /**
   * The average colour of the blocks' visible points, in linear light.
   */
  private ColorRGBA average(int... numbers) {
    final ColorRGBA sum = new ColorRGBA(0, 0, 0, 0);
    IntStream.of(numbers)
        .flatMap(number -> IntStream.of(blocks.get(number).getPixels()))
        .filter(pixel -> Colour.alphaOf(pixel) != 0)
        .forEach(pixel -> sum.addLocal(toLinear(pixel)));
    return sum.a == 0 ? ColorRGBA.BlackNoAlpha : sum.mult(1 / sum.a);
  }

  /**
   * A colour as it appears on the screen (its alpha dropped), in linear light.
   */
  static ColorRGBA toLinear(int colour) {
    return new ColorRGBA()
        .setAsSrgb(Colour.redOf(colour) / 255f, Colour.greenOf(colour) / 255f, Colour.blueOf(colour) / 255f, 1);
  }
}
