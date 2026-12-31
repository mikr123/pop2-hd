package pop2.land3d;

import com.jme3.renderer.Camera;
import com.jme3.renderer.queue.GeometryComparator;
import com.jme3.scene.Geometry;

/**
 * Draws the models before the land: the card then leaves out the land behind them, which takes it far longer than they
 * do.
 */
final class ModelsFirst implements GeometryComparator {

  @Override
  public int compare(Geometry first, Geometry second) {
    return Boolean.compare(second instanceof InstanceGroup, first instanceof InstanceGroup);
  }

  @Override
  public void setCamera(Camera camera) {
    // (the order does not depend on it)
  }
}
