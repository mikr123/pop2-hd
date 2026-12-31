package pop2.land3d;

import com.jme3.bounding.BoundingBox;
import com.jme3.material.Material;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.instancing.InstancedGeometry;
import com.jme3.util.BufferUtils;
import java.nio.FloatBuffer;
import pop2.logic.Position;

/**
 * One mesh that the graphics card draws many times at once. What makes each of them different are 16 numbers of its
 * own, which the shader of the material knows how to use (inInstanceData).
 */
final class InstanceGroup extends InstancedGeometry {

  private static final int NUMBERS = 16;

  /**
   * (Clouds float above the highest land.)
   */
  private static final BoundingBox WHOLE_MAP =
      new BoundingBox(new Vector3f(-2, -2, -2), new Vector3f(Position.MAP_CELLS + 2, 16, Position.MAP_CELLS + 2));

  private FloatBuffer numbers = BufferUtils.createFloatBuffer(NUMBERS * 16);
  private VertexBuffer[] buffers;
  private int count;
  private boolean everFinished;

  InstanceGroup(String name, Mesh mesh, Material material) {
    super(name);
    setMesh(mesh);
    setMaterial(material);
    createBuffer();
  }

  private void createBuffer() {
    final VertexBuffer buffer = new VertexBuffer(VertexBuffer.Type.InstanceData);
    buffer.setInstanced(true);
    buffer.setupData(VertexBuffer.Usage.Stream, NUMBERS, VertexBuffer.Format.Float, numbers);
    buffers = new VertexBuffer[] {buffer};
  }

  void clear() {
    count = 0;
    numbers.clear();
  }

  /**
   * Adds one with its 16 numbers.
   */
  void add(float... given) {
    if (numbers.remaining() < NUMBERS) {
      final FloatBuffer larger = BufferUtils.createFloatBuffer(2 * numbers.capacity());
      numbers.flip();
      larger.put(numbers);
      numbers = larger;
      createBuffer();
    }
    numbers.put(given);
    count++;
  }

  /**
   * Hands over what was added since clear.
   */
  void finish() {
    if (!everFinished && count == 0) {
      // (of no size, so nobody sees it: the graphics card translates a shader when it first draws with it, and the
      // picture would stop for a moment at the first fire or storm)
      add(new float[NUMBERS]);
    }
    everFinished = true;
    if (count > 0) {
      final int end = numbers.position();
      numbers.rewind().limit(numbers.capacity());
      buffers[0].updateData(numbers);
      numbers.position(end);
    }
    setCullHint(count == 0 ? CullHint.Always : CullHint.Never);
  }

  @Override
  public int getNumVisibleInstances() {
    return count;
  }

  @Override
  public VertexBuffer[] getAllInstanceData() {
    return buffers;
  }

  @Override
  public boolean checkCulling(Camera camera) {
    return count > 0;
  }

  @Override
  protected void updateWorldBound() {
    refreshFlags &= ~RF_BOUND;
    worldBound = WHOLE_MAP;
  }
}
