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
 * Tells the shaders which cells have special ground (farmland and the like), which the original's blocks show, and
 * which have paths: red the number of the tile, green the level of the cell, blue the number from Paths.findCells,
 * alpha 1 for special ground.
 */
final class CellTexture {

  private static final int BYTES_PER_CELL = 4;

  private final ByteBuffer cells =
      BufferUtils.createByteBuffer(BYTES_PER_CELL * Position.MAP_CELLS * Position.MAP_CELLS);
  private final Image image =
      new Image(Image.Format.RGBA8, Position.MAP_CELLS, Position.MAP_CELLS, cells, ColorSpace.Linear);
  private final Texture2D texture = new Texture2D(image);

  CellTexture() {
    texture.setMagFilter(Texture.MagFilter.Nearest);
    texture.setMinFilter(Texture.MinFilter.NearestNoMipMaps);
  }

  /**
   * Whether the tile is not drawn by the engine in its own way, as the sea, the slopes and flat grass are.
   */
  static boolean isSpecial(int tile) {
    return tile > Tile.HILLS_LAST
        && !VolcanicGround.isDrawn(tile)
        && !Whirlpools.isDrawn(tile)
        && !Overgrowth.isDrawn(tile)
        && !Faults.isDrawn(tile)
        && !Roads.isDrawn(tile)
        && !Marshes.isDrawn(tile);
  }

  Texture2D getTexture() {
    return texture;
  }

  void update(LandScene scene, byte[] paths) {
    final int blocks = scene.gameData().getBlocks().size();
    cells.clear();
    for (int number = 0; number < scene.tiles().length; number++) {
      final int tile = Fonts.getGroundTile(scene.tiles(), number);
      final boolean special = isSpecial(tile) && tile < blocks;
      cells.put((byte) tile).put((byte) scene.levels()[number]).put(paths[number]).put((byte) (special ? 255 : 0));
    }
    cells.flip();
    image.setUpdateNeeded();
  }
}
