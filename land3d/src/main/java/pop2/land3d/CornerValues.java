package pop2.land3d;

import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.util.BufferUtils;
import java.nio.FloatBuffer;
import java.util.Arrays;

/**
 * The values of one type for all corners of a mesh whose size changes. They are gathered in an array and copied in one
 * go, as putting a few at a time into a buffer takes far longer.
 */
final class CornerValues {

  private static final int CORNERS_AT_START = 6000;

  /**
   * Room left when the buffer has to grow.
   */
  private static final float SPARE_ROOM = 1.25f;

  private final Type type;
  private final int perCorner;
  private float[] values;
  private int count;
  private FloatBuffer buffer = BufferUtils.createFloatBuffer(0);

  CornerValues(Type type, int perCorner) {
    this.type = type;
    this.perCorner = perCorner;
    values = new float[perCorner * CORNERS_AT_START];
  }

  void clear() {
    count = 0;
  }

  void put(float first, float second, float third) {
    if (count + perCorner > values.length) {
      values = Arrays.copyOf(values, 2 * values.length);
    }
    values[count++] = first;
    values[count++] = second;
    values[count++] = third;
  }

  void put(float first, float second, float third, float fourth) {
    put(first, second, third);
    values[count++] = fourth;
  }

  /**
   * After the last value: copies them for the graphics card. (Not in sendTo, as pieces of land do it at the same time.)
   */
  void finish() {
    if (buffer.capacity() < count) {
      buffer = BufferUtils.createFloatBuffer((int) (SPARE_ROOM * count));
    }
    buffer.clear();
    buffer.put(values, 0, count);
    buffer.flip();
  }

  void sendTo(Mesh mesh) {
    final VertexBuffer present = mesh.getBuffer(type);
    if (present == null) {
      mesh.setBuffer(type, perCorner, buffer);
      mesh.getBuffer(type).setUsage(VertexBuffer.Usage.Dynamic);
    } else {
      present.updateData(buffer);
    }
  }
}
