package pop2.land3d;

import com.jme3.renderer.Camera;
import com.jme3.renderer.queue.GeometryComparator;
import com.jme3.scene.Geometry;

/**
 * In which order the see-through things are drawn, the first one first. The engine would go by the distance of their
 * middles, which says nothing here.
 */
enum TransparentOrder {

  SEA,
  WAVES,
  FOOT_SHADES,
  FIGURES,
  SAND,
  MIASMAS,
  PUFFS,
  PUFF_DEPTHS,
  WHIRLWINDS,
  WHIRLWIND_DEPTHS,
  FIRE_BEAMS,
  FIRE_BEAM_DEPTHS,
  PAPAL_MAGNETS,
  PAPAL_MAGNET_DEPTHS,
  WINDS,
  CLOUDS,
  LIGHTNING;

  private static final String KEY = "order";

  void applyTo(Geometry geometry) {
    geometry.setUserData(KEY, ordinal());
  }

  /**
   * Orders the things by applyTo.
   */
  static final class Comparator implements GeometryComparator {

    @Override
    public int compare(Geometry first, Geometry second) {
      return Integer.compare(first.getUserData(KEY), second.getUserData(KEY));
    }

    @Override
    public void setCamera(Camera camera) {
      // (the order does not depend on it)
    }
  }
}
