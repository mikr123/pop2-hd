package pop2.land3d;

import com.jme3.bounding.BoundingBox;
import com.jme3.material.Material;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial.CullHint;
import com.jme3.scene.VertexBuffer;
import java.util.ArrayList;
import java.util.List;
import pop2.logic.Position;

/**
 * The surface of the land as triangles, in pieces of 8 x 8 cells, so that a change of the land rebuilds little. The sea
 * is drawn with the same triangles, which its shader lays flat: so it knows how deep the water is everywhere.
 */
final class LandMesh {

  /**
   * No land is shown higher (a volcano is higher than any level).
   */
  private static final float HIGHEST = LandSurface.toHeight(18);

  /**
   * (Also in Sea.vert.)
   */
  static final float BOARD_BOTTOM = -1.5f;

  /**
   * How far a corner point changes the look of the surface, in cells: two by its shape, and the crooked places and the
   * shade.
   */
  private static final int REACH = 3;

  /**
   * How far away land may throw a shadow into the picture, in cells.
   */
  private static final int SHADOW_REACH = 6;

  private final VertexBuffer fineTriangles = SmoothGround.createTriangles(1);
  private final VertexBuffer coarseTriangles = SmoothGround.createTriangles(2);

  private final LandSurface surface;
  private final Faults faults;
  private final List<Piece> pieces = new ArrayList<>();
  private final Node node = new Node("land");

  LandMesh(LandSurface surface, Faults faults, Material landMaterial, Material seaMaterial, Material faultMaterial) {
    this.surface = surface;
    this.faults = faults;
    for (int z = 0; z < Position.MAP_CELLS; z += PieceShape.CELLS) {
      for (int x = 0; x < Position.MAP_CELLS; x += PieceShape.CELLS) {
        final Piece piece =
            new Piece(new CornerArea(x, z, x + PieceShape.CELLS, z + PieceShape.CELLS), surface, fineTriangles);
        pieces.add(piece);
        piece.addTo(node, landMaterial, seaMaterial, faultMaterial);
      }
    }
  }

  Node getNode() {
    return node;
  }

  /**
   * With fewer triangles the graphics card is done sooner; light and colours stay as fine as before. (The layered look
   * has few anyway.)
   */
  void setCoarse(boolean isCoarse) {
    pieces.forEach(piece -> piece.setTriangles(isCoarse ? coarseTriangles : fineTriangles));
  }

  /**
   * After the look of the surface has changed.
   */
  void followLook() {
    pieces.forEach(piece -> piece.setLayered(surface.isLayered()));
    markAllChanged();
  }

  /**
   * All of the land looks different now.
   */
  void markAllChanged() {
    pieces.forEach(piece -> piece.setChanged(true));
  }

  /**
   * What the last update of the surface changed, all of it inside this area. Both deities may build at the same time
   * far from each other: the pieces between them stay as they are.
   */
  void markChanged(CornerArea area) {
    for (int y = area.top(); y <= area.bottom(); y++) {
      for (int x = area.left(); x <= area.right(); x++) {
        if (surface.isMoved(x, y)) {
          final CornerArea reached = new CornerArea(x, y, x, y).grownBy(REACH);
          pieces.stream().filter(piece -> piece.getArea().isTouching(reached)).forEach(piece -> piece.setChanged(true));
        }
        if (surface.isSandChanged(x, y) && !surface.isLayered()) {
          final CornerArea reached = new CornerArea(x, y, x, y).grownBy(1);
          pieces.stream()
              .filter(piece -> piece.getArea().isTouching(reached))
              .forEach(piece -> piece.setSandChanged(true));
        }
      }
    }
  }

  /**
   * The ground of these cells has another shape, though no corner point moved.
   */
  void markReshaped(CornerArea area) {
    final CornerArea reached = area.grownBy(1);
    pieces.stream().filter(piece -> piece.getArea().isTouching(reached)).forEach(piece -> piece.setChanged(true));
  }

  /**
   * Brings the pieces that can be seen, or whose shadow can, up to date.
   */
  void rebuild(CornerArea visible) {
    final CornerArea needed = visible.grownBy(SHADOW_REACH);
    final List<Piece> changed =
        pieces.stream()
            .filter(piece -> (piece.isChanged() || piece.isSandChanged()) && piece.getArea().isTouching(needed))
            .toList();
    changed.parallelStream().forEach(Piece::calculate);
    changed.forEach(Piece::upload);
    pieces.forEach(piece -> piece.showCracks(faults.isAnyIn(piece.getArea())));
  }

  private static final class Piece {

    private final PieceShape shape;
    private final SmoothGround smooth;
    private final LayeredGround layered;
    private GroundMesh ground;
    private boolean changed = true;

    /**
     * Fresh sand fades for seconds after the land has come to rest.
     */
    private boolean sandChanged;

    private boolean wet;
    private final Geometry land;
    private final Geometry sea;

    /**
     * What is inside the cracks of earthquakes. (With the same triangles it fits the holes in the ground exactly.)
     */
    private final Geometry cracks;

    Piece(CornerArea area, LandSurface surface, VertexBuffer triangles) {
      shape = new PieceShape(surface, area);
      smooth = new SmoothGround(shape, triangles);
      layered = new LayeredGround(shape);
      ground = smooth;
      land = new Geometry("land " + area.left() + " " + area.top(), ground.getMesh());
      sea = new Geometry("sea", ground.getMesh());
      cracks = new Geometry("cracks", ground.getMesh());
      for (final GroundMesh each : List.of(smooth, layered)) {
        each.getMesh()
            .setBound(
                new BoundingBox(
                    new Vector3f(area.left(), BOARD_BOTTOM, area.top()),
                    new Vector3f(area.right(), HIGHEST, area.bottom())));
      }
    }

    private void addTo(Node node, Material landMaterial, Material seaMaterial, Material faultMaterial) {
      land.setMaterial(landMaterial);
      land.setShadowMode(ShadowMode.CastAndReceive);
      node.attachChild(land);
      sea.setMaterial(seaMaterial);
      sea.setQueueBucket(Bucket.Transparent);
      sea.setShadowMode(ShadowMode.Off);
      TransparentOrder.SEA.applyTo(sea);
      node.attachChild(sea);
      cracks.setMaterial(faultMaterial);
      cracks.setShadowMode(ShadowMode.Off);
      node.attachChild(cracks);
    }

    private void setTriangles(VertexBuffer triangles) {
      smooth.setTriangles(triangles);
    }

    private void setLayered(boolean isLayered) {
      ground = isLayered ? layered : smooth;
      for (final Geometry geometry : List.of(land, sea, cracks)) {
        geometry.setMesh(ground.getMesh());
      }
    }

    private void calculate() {
      if (changed) {
        shape.calculate();
        wet = shape.isWet();
        ground.calculate();
      } else {
        ground.calculateSand();
      }
    }

    private void upload() {
      if (changed) {
        sea.setCullHint(wet ? CullHint.Inherit : CullHint.Always);
      }
      ground.upload();
      changed = false;
      sandChanged = false;
    }

    private CornerArea getArea() {
      return shape.getArea();
    }

    private boolean isChanged() {
      return changed;
    }

    private void setChanged(boolean changed) {
      this.changed = changed;
    }

    private boolean isSandChanged() {
      return sandChanged;
    }

    private void setSandChanged(boolean sandChanged) {
      this.sandChanged = sandChanged;
    }

    private void showCracks(boolean isShown) {
      cracks.setCullHint(isShown ? CullHint.Inherit : CullHint.Always);
    }
  }
}
