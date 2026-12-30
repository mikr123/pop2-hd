package pop2.land3d;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState.FaceCullMode;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;

/**
 * The dark spot on the ground under everybody who stands there: the shadows of the sun are too soft near the feet, and
 * without it people seem to float.
 */
final class FootShades {

  private static final float RADIUS = 0.21f;

  /**
   * Above the ground, which is not quite even between the points where its rise is measured.
   */
  private static final float ABOVE = 0.018f;

  private final LandSurface surface;
  private final InstanceGroup group;

  FootShades(LandSurface surface, AssetManager assets) {
    this.surface = surface;
    final Material material = new Material(assets, "pop2/land3d/FootShade.j3md");
    SeeThrough.applyTo(material);
    material.getAdditionalRenderState().setDepthWrite(false);
    material.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
    material.getAdditionalRenderState().setPolyOffset(-2, -2);
    group = new InstanceGroup("foot shades", Fires.createSquare(), material);
    group.setQueueBucket(Bucket.Transparent);
    group.setShadowMode(ShadowMode.Off);
    TransparentOrder.FOOT_SHADES.applyTo(group);
  }

  InstanceGroup getGeometry() {
    return group;
  }

  void clear() {
    group.clear();
  }

  void add(Vector3f foot) {
    final float riseX = surface.getRise(foot.x, foot.z, RADIUS, 0) / (2 * RADIUS);
    final float riseZ = surface.getRise(foot.x, foot.z, 0, RADIUS) / (2 * RADIUS);
    group.add(foot.x, foot.y + ABOVE, foot.z, RADIUS, riseX, riseZ, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
  }

  void finish() {
    group.finish();
  }
}
