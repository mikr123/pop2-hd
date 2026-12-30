package pop2.land3d;

import pop2.land3d.LandSurface.Phase;

/**
 * A part of a triangle of the smooth shape, cut along the edges of layers. Its corners go round against the clock.
 */
final class LayerPart {

  /**
   * Each of the at most four cuts, two at either end of the movement, adds no more than one corner to the triangle.
   */
  private static final int MOST_CORNERS = 7;

  private LayerPoint[] corners = new LayerPoint[MOST_CORNERS];
  private LayerPoint[] spare = new LayerPoint[MOST_CORNERS];
  private int size;

  void set(LayerPoint first, LayerPoint second, LayerPoint third) {
    corners[0] = first;
    corners[1] = second;
    corners[2] = third;
    size = 3;
  }

  void set(LayerPart other) {
    System.arraycopy(other.corners, 0, corners, 0, other.size);
    size = other.size;
  }

  int getSize() {
    return size;
  }

  LayerPoint getCorner(int index) {
    return corners[index];
  }

  int getLowestLayer(Phase end) {
    float lowest = Float.MAX_VALUE;
    for (int index = 0; index < size; index++) {
      lowest = Math.min(lowest, corners[index].getLayers(end));
    }
    return Math.round(lowest);
  }

  int getHighestLayer(Phase end) {
    float highest = -Float.MAX_VALUE;
    for (int index = 0; index < size; index++) {
      highest = Math.max(highest, corners[index].getLayers(end));
    }
    return Math.round(highest);
  }

  /**
   * Leaves only what is above or below the lower edge of a layer.
   */
  void cut(int layer, boolean above, Phase end) {
    final float limit = getLimit(layer);
    int kept = 0;
    for (int index = 0; index < size; index++) {
      final LayerPoint from = corners[index];
      final LayerPoint to = corners[(index + 1) % size];
      final boolean fromKept = from.getLayers(end) >= limit == above;
      if (fromKept) {
        spare[kept++] = from;
      }
      if (fromKept != (to.getLayers(end) >= limit == above)) {
        spare[kept++] = LayerPoint.between(from, to, limit, end);
      }
    }
    final LayerPoint[] uncut = corners;
    corners = spare;
    spare = uncut;
    size = kept;
  }

  /**
   * The left end of the lower edge of a layer, seen from below, or null when the edge does not run through the part.
   */
  LayerPoint findLeft(int layer, Phase end) {
    return findCrossing(layer, end, true);
  }

  LayerPoint findRight(int layer, Phase end) {
    return findCrossing(layer, end, false);
  }

  private LayerPoint findCrossing(int layer, Phase end, boolean downwards) {
    final float limit = getLimit(layer);
    for (int index = 0; index < size; index++) {
      final LayerPoint from = corners[index];
      final LayerPoint to = corners[(index + 1) % size];
      if (from.getLayers(end) >= limit == downwards && to.getLayers(end) >= limit != downwards) {
        return LayerPoint.between(from, to, limit, end);
      }
    }
    return null;
  }

  static float getLimit(int layer) {
    return layer - 0.5f;
  }
}
