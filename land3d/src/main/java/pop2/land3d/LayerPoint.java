package pop2.land3d;

import com.jme3.math.FastMath;
import pop2.land3d.LandSurface.Phase;

/**
 * A point of the smooth shape that the layers are cut from.
 *
 * @param layers its height in layers, at the upper end of the movement
 * @param riseX how many layers the land rises per cell to the right
 * @param riseZ the same downwards on the map
 * @param light from the sky (0 to 1)
 * @param slant how much it belongs to a slope (0 to 1); with one layer to a level the share of land around it that is
 *     not level
 * @param lower its height in layers at the lower end of the movement
 * @param risen how far it has come from the lower to the upper end (0 to 1)
 */
record LayerPoint(
    float x, float z, float layers, float riseX, float riseZ, float light, float slant, float lower, float risen) {

  /**
   * Where the line between two points passes a height at one end of the movement.
   */
  static LayerPoint between(LayerPoint from, LayerPoint to, float height, Phase end) {
    final float fromHeight = from.getLayers(end);
    final float toHeight = to.getLayers(end);
    if (fromHeight > toHeight) { // (exactly the same point for both triangles beside the line)
      return between(to, from, height, end);
    }
    final float share = (height - fromHeight) / (toHeight - fromHeight);
    return new LayerPoint(
        Blend.mix(from.x, to.x, share),
        Blend.mix(from.z, to.z, share),
        Blend.mix(from.layers, to.layers, share),
        Blend.mix(from.riseX, to.riseX, share),
        Blend.mix(from.riseZ, to.riseZ, share),
        Blend.mix(from.light, to.light, share),
        Blend.mix(from.slant, to.slant, share),
        Blend.mix(from.lower, to.lower, share),
        Blend.mix(from.risen, to.risen, share));
  }

  float getLayers(Phase end) {
    return end == Phase.LOWER ? lower : layers;
  }

  /**
   * How high the ground is here just now, on its way from one layer to another.
   */
  float getTop(int from, int to) {
    return Blend.mix(Layers.getTop(Math.min(from, to)), Layers.getTop(to), risen);
  }

  /**
   * How much the slope is turned away from the viewer, 0 to 1.
   */
  float getAverted() {
    final float rise = getRise();
    return rise == 0 ? 0 : Math.max(0, (riseX + riseZ) * FastMath.sqrt(0.5f) / rise);
  }

  float getRise() {
    return (float) Math.sqrt(riseX * riseX + riseZ * riseZ);
  }
}
