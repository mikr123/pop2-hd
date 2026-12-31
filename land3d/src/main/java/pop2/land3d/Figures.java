package pop2.land3d;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState.FaceCullMode;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Spatial.CullHint;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.scene.VertexBuffer.Usage;
import com.jme3.util.BufferUtils;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import pop2.gfx.LandScene;

/**
 * Figures, houses, trees and effects: the original's pictures, upright on the land as it is shown. Land in front of
 * them hides them.
 */
final class Figures {

  private static final int POINTS_PER_PICTURE = 4;

  /**
   * To the right as seen by the camera.
   */
  private static final Vector3f RIGHT = new Vector3f(1, 0, -1).normalizeLocal();

  /**
   * A picture stands this much nearer to the eye than its foot (in cells), as the ground is a little uneven.
   */
  private static final float SMALLEST_NEARNESS = 0.3f;

  private static final float LARGEST_NEARNESS = 1.4f;

  private final LandSurface surface;
  private final Material material;
  private final Mesh mesh = new Mesh();
  private final Geometry geometry = new Geometry("figures", mesh);
  private int capacity;
  private LandScene.Foot lastFoot;
  private float lastGround;
  private FloatBuffer places;
  private FloatBuffer corners;

  Figures(LandSurface surface, AssetManager assets) {
    this.surface = surface;
    material = new Material(assets, "pop2/land3d/Figure.j3md");
    SeeThrough.applyTo(material);
    material.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
    geometry.setMaterial(material);
    geometry.setQueueBucket(Bucket.Transparent);
    geometry.setShadowMode(ShadowMode.Off);
    TransparentOrder.FIGURES.applyTo(geometry);
    // (all of them can be seen: the game only gives those of the cells shown)
    geometry.setCullHint(CullHint.Never);
    reserve(256);
  }

  Geometry getGeometry() {
    return geometry;
  }

  private void reserve(int pictures) {
    capacity = pictures;
    places = BufferUtils.createFloatBuffer(3 * POINTS_PER_PICTURE * pictures);
    corners = BufferUtils.createFloatBuffer(2 * POINTS_PER_PICTURE * pictures);
    final IntBuffer triangles = BufferUtils.createIntBuffer(6 * pictures);
    for (int point = 0; point < POINTS_PER_PICTURE * pictures; point += POINTS_PER_PICTURE) {
      triangles.put(point).put(point + 1).put(point + 2);
      triangles.put(point).put(point + 2).put(point + 3);
    }
    triangles.flip();
    mesh.clearBuffer(Type.Position);
    mesh.clearBuffer(Type.TexCoord);
    mesh.clearBuffer(Type.Index);
    mesh.setBuffer(Type.Position, 3, places);
    mesh.setBuffer(Type.TexCoord, 2, corners);
    mesh.setBuffer(Type.Index, 3, triangles);
    mesh.getBuffer(Type.Position).setUsage(Usage.Stream);
    mesh.getBuffer(Type.TexCoord).setUsage(Usage.Stream);
    mesh.updateCounts();
  }

  void update(SceneJob job) {
    final int count = job.pictures().size();
    if (count > capacity) {
      reserve(2 * count);
    }
    material.setTexture("Pictures", job.figures().getTexture());
    lastFoot = null;
    places.clear();
    corners.clear();
    for (int index = 0; index < count; index++) {
      put(job, job.scene().pictures().get(index), job.pictures().get(index));
    }
    // (the unused rest: triangles without a size)
    while (places.hasRemaining()) {
      places.put(0);
    }
    places.flip();
    corners.rewind();
    mesh.getBuffer(Type.Position).updateData(places);
    mesh.getBuffer(Type.TexCoord).updateData(corners);
  }

  private void put(SceneJob job, LandScene.Standing standing, Atlas.Place place) {
    final double pixels = job.frame().pixelsPerPoint();
    final LandScene.Foot foot = standing.foot();
    if (foot != lastFoot) { // (the parts of a house share it)
      lastFoot = foot;
      lastGround = Math.max(0, surface.getHeight((float) foot.x(), (float) foot.y()));
    }
    final float ground = lastGround;
    final double footRow = job.scene().getRow(foot.x(), foot.y(), ground / LandSurface.LEVEL_HEIGHT);
    final double footColumn = job.scene().getColumn(foot.x(), foot.y());
    final int height = (int) Math.round((double) place.height() * standing.rows() / standing.picture().getHeight());
    // whole points of the screen, so that the pictures stay sharp
    final double left = Math.round(standing.x() * pixels) / pixels;
    final double top = Math.round((standing.y() + footRow - foot.groundY()) * pixels) / pixels;
    final double right = left + place.width() / pixels;
    final double bottom = top + height / pixels;
    final float below = (float) Math.max(0, bottom - footRow) * SceneCamera.POINT;
    // nearer to the eye by so much that flat ground does not cut off what reaches below the foot
    final float nearness =
        Math.min(
            LARGEST_NEARNESS,
            SMALLEST_NEARNESS + (float) (below / Math.cos(SceneCamera.ELEVATION) / Math.sin(SceneCamera.ELEVATION)));
    final Vector3f middle =
        new Vector3f((float) foot.x(), ground, (float) foot.y()).addLocal(SceneCamera.getToEye().mult(nearness));
    putPoint(middle, left - footColumn, top - footRow);
    putPoint(middle, left - footColumn, bottom - footRow);
    putPoint(middle, right - footColumn, bottom - footRow);
    putPoint(middle, right - footColumn, top - footRow);
    final float atlasWidth = job.figures().getWidth();
    final float atlasHeight = job.figures().getHeight();
    final float leftPart = place.x() / atlasWidth;
    final float rightPart = (place.x() + place.width()) / atlasWidth;
    final float topPart = place.y() / atlasHeight;
    final float bottomPart = (place.y() + height) / atlasHeight;
    corners.put(leftPart).put(topPart).put(leftPart).put(bottomPart);
    corners.put(rightPart).put(bottomPart).put(rightPart).put(topPart);
  }

  /**
   * A corner of a picture, so many points of the original to the right of and below its foot.
   */
  private void putPoint(Vector3f middle, double right, double below) {
    final float aside = (float) right * SceneCamera.POINT;
    final float up = (float) (-below * SceneCamera.POINT / Math.cos(SceneCamera.ELEVATION));
    places.put(middle.x + RIGHT.x * aside).put(middle.y + up).put(middle.z + RIGHT.z * aside);
  }
}
