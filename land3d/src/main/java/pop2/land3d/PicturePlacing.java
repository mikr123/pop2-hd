package pop2.land3d;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import pop2.gfx.GameData;
import pop2.gfx.HighRes;
import pop2.gfx.LandScene;
import pop2.gfx.Picture;
import pop2.gfx.Scaling;
import pop2.gfx.TextureShrinking;

/**
 * Puts the pictures a scene needs into the atlases, each in the size it has on the screen: so they are as sharp as in
 * the picture without the 3D land. Used by the thread of the window, which also loads the hi-res pictures.
 */
final class PicturePlacing {

  private static final int ATLAS_SIZE = 4096;

  /**
   * Points of a block of the original.
   */
  private static final int BLOCK_WIDTH = 64;

  private static final int BLOCK_HEIGHT = 48;

  /**
   * (Also in Blocks.glsllib.)
   */
  private static final int BLOCKS_PER_ROW = 16;

  private static final int BLOCK_ROWS = 16;

  /**
   * The hi-res blocks have so many points per point of the original.
   */
  private static final int FINEST_BLOCKS = 4;

  private GameData gameData;
  private HighRes highRes;
  private double pixelsPerPoint;
  private Atlas figures;
  private Atlas blocks;
  private int blockScale;
  private final Map<Picture, Atlas.Place> places = new IdentityHashMap<>();
  private final boolean[] blocksPlaced = new boolean[BLOCKS_PER_ROW * BLOCK_ROWS];

  SceneJob place(LandScene scene, HighRes newHighRes, double newPixelsPerPoint) {
    if (scene.gameData() != gameData || newHighRes != highRes || newPixelsPerPoint != pixelsPerPoint) {
      gameData = scene.gameData();
      highRes = newHighRes;
      pixelsPerPoint = newPixelsPerPoint;
      blockScale = Math.max(1, Math.min(FINEST_BLOCKS, (int) Math.ceil(pixelsPerPoint)));
      blocks = new Atlas(BLOCKS_PER_ROW * BLOCK_WIDTH * blockScale, BLOCK_ROWS * BLOCK_HEIGHT * blockScale);
      Arrays.fill(blocksPlaced, false);
      clearFigures();
    }
    placeBlocks(scene);
    List<Atlas.Place> pictures = placeFigures(scene);
    if (pictures == null) { // (full: only those of this scene)
      clearFigures();
      pictures = placeFigures(scene);
    }
    return new SceneJob(
        scene, Frame.of(scene, pixelsPerPoint), pictures == null ? List.of() : pictures, figures, blocks);
  }

  private void clearFigures() {
    figures = new Atlas(ATLAS_SIZE, ATLAS_SIZE);
    places.clear();
  }

  private void placeBlocks(LandScene scene) {
    final List<Picture> all = gameData.getBlocks();
    for (final int tile : scene.tiles()) {
      if (CellTexture.isSpecial(tile) && tile < all.size() && !blocksPlaced[tile]) {
        blocksPlaced[tile] = true;
        final int width = BLOCK_WIDTH * blockScale;
        final int height = BLOCK_HEIGHT * blockScale;
        blocks.put(
            getPixels(all.get(tile), width, height, true),
            new Atlas.Place(tile % BLOCKS_PER_ROW * width, tile / BLOCKS_PER_ROW * height, width, height));
      }
    }
  }

  /**
   * Null when the atlas is full.
   */
  private List<Atlas.Place> placeFigures(LandScene scene) {
    final List<Atlas.Place> found = new ArrayList<>(scene.pictures().size());
    for (final LandScene.Standing standing : scene.pictures()) {
      final Picture picture = standing.picture();
      Atlas.Place place = places.get(picture);
      if (place == null) {
        final int width = Math.max(1, (int) Math.round(picture.getWidth() * pixelsPerPoint));
        final int height = Math.max(1, (int) Math.round(picture.getHeight() * pixelsPerPoint));
        place = figures.add(getPixels(picture, width, height, false), width, height);
        if (place == null) {
          return null;
        }
        places.put(picture, place);
      }
      found.add(place);
    }
    return found;
  }

  /**
   * The picture in this size: its hi-res version, or the original's points enlarged.
   */
  private int[] getPixels(Picture picture, int width, int height, boolean hardEdges) {
    final Picture fine = highRes == null ? null : highRes.getTexture(picture);
    final Picture source = fine == null ? picture : fine;
    final int sourceWidth = source.getInnerWidth();
    final int sourceHeight = source.getInnerHeight();
    if (width <= sourceWidth && height <= sourceHeight) {
      return TextureShrinking.shrink(source.getPixels(), sourceWidth, sourceHeight, width, height, hardEdges);
    }
    return fine == null
        ? Scaling.scalePointwise(source.getPixels(), sourceWidth, sourceHeight, width, height)
        : Scaling.scaleSmoothly(source.getPixels(), sourceWidth, sourceHeight, width, height);
  }
}
