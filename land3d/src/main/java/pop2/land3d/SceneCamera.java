package pop2.land3d;

import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import pop2.gfx.LandScene;

/**
 * The view of the original: always from the same side and angle, without perspective, so that a cell appears twice as
 * wide as high. Places it so that every corner of the map appears exactly where the original draws it.
 */
final class SceneCamera {

  /**
   * How steeply the camera looks down: with 30 degrees the square of a cell becomes the original's 2 : 1 diamond.
   */
  static final double ELEVATION = Math.toRadians(30);

  /**
   * One point of the original in lengths of a cell: the diagonal of a cell has 64 points.
   */
  static final float POINT = (float) (Math.sqrt(2) / 64);

  /**
   * As much higher (in cells) is one point further up on the picture.
   */
  static final float HEIGHT_OF_POINT = (float) (POINT / Math.cos(ELEVATION));

  private static final Vector3f TO_EYE =
      new Vector3f(
          (float) (Math.cos(ELEVATION) / Math.sqrt(2)),
          (float) Math.sin(ELEVATION),
          (float) (Math.cos(ELEVATION) / Math.sqrt(2)));

  private static final float DISTANCE = 150;
  private static final float FAR = 2 * DISTANCE;

  private SceneCamera() {
  }

  static void place(Camera camera, LandScene scene, Frame frame) {
    final double column = (frame.left() + frame.width() / 2.0) / frame.pixelsPerPoint();
    final double row = (frame.top() + frame.height() / 2.0) / frame.pixelsPerPoint();
    // the place at height 0 in the middle of the frame
    final double difference = (column - scene.getColumn(0, 0)) / 32;
    final double sum = (row - scene.getRow(0, 0, 0)) / 16;
    final Vector3f middle = new Vector3f((float) (sum + difference) / 2, 0, (float) (sum - difference) / 2);
    final float halfWidth = (float) (frame.width() / 2.0 / frame.pixelsPerPoint()) * POINT;
    final float halfHeight = (float) (frame.height() / 2.0 / frame.pixelsPerPoint()) * POINT;
    camera.setParallelProjection(true);
    camera.setFrustum(1, FAR, -halfWidth, halfWidth, halfHeight, -halfHeight);
    camera.lookAtDirection(TO_EYE.negate(), Vector3f.UNIT_Y);
    camera.setLocation(middle.add(TO_EYE.mult(DISTANCE)));
  }

  static Vector3f getToEye() {
    return TO_EYE;
  }
}
