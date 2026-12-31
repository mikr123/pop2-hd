package pop2.land3d;

import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.nio.ByteBuffer;
import pop2.gfx.LandScene;
import pop2.logic.Position;
import pop2.logic.Tile;

/**
 * The roads a deity builds: which way they lead through a cell, for Paths.glsllib, which draws them in the look of the
 * paved paths. New ones are laid and old ones overgrown little by little.
 */
final class Roads {

  private static final int[] SIDES_OF_SLOPE = {5, 10, 10, 5};
  private static final int FLAT_TILES = 16;

  /**
   * The steps in x and z to the cells back, right, front and left.
   */
  private static final int[][] STEPS = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};

  private static final int CELLS = Position.MAP_CELLS;
  private static final float LAY_SECONDS = 1.2f;
  private static final float VANISH_SECONDS = 0.6f;

  private final float[] laid = new float[CELLS * CELLS];
  private final byte[] sides = new byte[CELLS * CELLS];
  private final ByteBuffer pixels = BufferUtils.createByteBuffer(2 * CELLS * CELLS);
  private final Image image = new Image(Image.Format.Luminance8Alpha8, CELLS, CELLS, pixels, ColorSpace.Linear);
  private final Texture2D texture = new Texture2D(image);

  Roads() {
    texture.setMagFilter(Texture.MagFilter.Nearest);
    texture.setMinFilter(Texture.MinFilter.NearestNoMipMaps);
  }

  /**
   * Whether the shader of the land draws this tile, not the original's picture.
   */
  static boolean isDrawn(int tile) {
    return tile >= Tile.ROAD_FIRST && tile < Tile.ROAD_FIRST + SIDES_OF_SLOPE.length + FLAT_TILES;
  }

  /**
   * Its brightness how far the road of a cell is laid, alpha the sides it leads to.
   */
  Texture2D getTexture() {
    return texture;
  }

  /**
   * On which sides of a cell a road goes on. (The game leaves a tile as it is when a house replaces the road beside
   * it.)
   */
  private static int findRoadsBeside(LandScene scene, int cell) {
    final int x = cell % CELLS;
    final int z = cell / CELLS;
    int found = 0;
    for (int side = 0; side < STEPS.length; side++) {
      final int besideX = x + STEPS[side][0];
      final int besideZ = z + STEPS[side][1];
      if (besideX >= 0
          && besideZ >= 0
          && besideX < CELLS
          && besideZ < CELLS
          && isDrawn(scene.tiles()[CELLS * besideZ + besideX])) {
        found |= 1 << side;
      }
    }
    return found;
  }

  /**
   * otherMap: all of them are to be there at once.
   */
  void update(LandScene scene, boolean otherMap, float seconds) {
    boolean changed = otherMap;
    for (int cell = 0; cell < CELLS * CELLS; cell++) {
      final int tile = scene.tiles()[cell];
      final boolean road = isDrawn(tile);
      final float before = laid[cell];
      final byte sidesBefore = sides[cell];
      if (road) {
        final int number = tile - Tile.ROAD_FIRST;
        final int given = number < SIDES_OF_SLOPE.length ? SIDES_OF_SLOPE[number] : number - SIDES_OF_SLOPE.length;
        sides[cell] = (byte) (given & findRoadsBeside(scene, cell));
        laid[cell] = otherMap ? 1 : Math.min(1, before + seconds / LAY_SECONDS);
      } else {
        laid[cell] = otherMap ? 0 : Math.max(0, before - seconds / VANISH_SECONDS);
      }
      changed |= laid[cell] != before || sides[cell] != sidesBefore;
    }
    if (changed) {
      pixels.clear();
      for (int cell = 0; cell < CELLS * CELLS; cell++) {
        pixels.put((byte) Math.round(255 * laid[cell])).put(sides[cell]);
      }
      pixels.flip();
      image.setUpdateNeeded();
    }
  }
}
