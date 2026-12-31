package pop2.land3d;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.material.RenderState.BlendFunc;
import com.jme3.material.RenderState.FaceCullMode;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import java.util.SplittableRandom;

/**
 * Strokes of lightning: jagged paths with branches, each a chain of glowing pieces. The same number gives the same
 * path.
 */
final class Lightning {

  private static final int HALVINGS = 5;
  private static final int BRANCHES = 6;
  private static final int BRANCH_HALVINGS = 3;
  private static final int CRACKLE_HALVINGS = 4;
  private static final int CRACKLE_BRANCHES = 3;

  /**
   * How far a path is bent aside for each length of a piece.
   */
  private static final float JAGGEDNESS = 0.24f;

  private static final float MAIN_WIDTH = 0.030f;

  private final InstanceGroup group;

  Lightning(AssetManager assets) {
    final Material material = new Material(assets, "pop2/land3d/Bolt.j3md");
    final RenderState state = material.getAdditionalRenderState();
    state.setBlendMode(RenderState.BlendMode.Custom);
    state.setBlendEquation(RenderState.BlendEquation.Add);
    state.setBlendEquationAlpha(RenderState.BlendEquationAlpha.InheritColor);
    // (light adds up)
    state.setCustomBlendFactors(BlendFunc.One, BlendFunc.One, BlendFunc.One, BlendFunc.One_Minus_Src_Alpha);
    state.setDepthWrite(false);
    state.setFaceCullMode(FaceCullMode.Off);
    group = new InstanceGroup("lightning", Fires.createSquare(), material);
    group.setQueueBucket(Bucket.Transparent);
    group.setShadowMode(ShadowMode.Off);
    TransparentOrder.LIGHTNING.applyTo(group);
  }

  InstanceGroup getGeometry() {
    return group;
  }

  void clear() {
    group.clear();
  }

  void finish() {
    group.finish();
  }

  /**
   * A stroke within a cloud, without an end on the ground.
   */
  void addCrackle(Vector3f from, Vector3f to, long seed, float strength) {
    final SplittableRandom random = new SplittableRandom(seed);
    final Vector3f[] path = createPath(from, to, CRACKLE_HALVINGS, random);
    addPath(path, 0.6f * MAIN_WIDTH, strength, true, true);
    for (int branch = 0; branch < CRACKLE_BRANCHES; branch++) {
      final Vector3f start = path[random.nextInt(1, path.length * 3 / 4)];
      final Vector3f way = to.subtract(from).multLocal((float) random.nextDouble(0.2, 0.45));
      way.y += from.distance(to) * (float) random.nextDouble(-0.35, 0.25);
      addPath(createPath(start, start.add(way), 2, random), 0.3f * MAIN_WIDTH, 0.6f * strength, true, false);
    }
  }

  void add(Vector3f from, Vector3f to, long seed, float strength) {
    final SplittableRandom random = new SplittableRandom(seed);
    final Vector3f[] path = createPath(from, to, HALVINGS, random);
    addPath(path, MAIN_WIDTH, strength, false, true);
    for (int branch = 0; branch < BRANCHES; branch++) {
      final Vector3f start = path[random.nextInt(path.length / 8, path.length * 4 / 5)];
      final float length = from.distance(to) * (float) random.nextDouble(0.14, 0.36);
      final double angle = random.nextDouble(2 * Math.PI);
      final Vector3f way =
          new Vector3f((float) Math.cos(angle), (float) -random.nextDouble(0.5, 1.4), (float) Math.sin(angle));
      final Vector3f end = start.add(way.normalizeLocal().multLocal(length));
      addPath(createPath(start, end, BRANCH_HALVINGS, random), MAIN_WIDTH * 0.45f, strength * 0.6f, true, false);
    }
  }

  private static Vector3f[] createPath(Vector3f from, Vector3f to, int halvings, SplittableRandom random) {
    final int pieces = (int) Math.pow(2, halvings);
    final Vector3f[] path = new Vector3f[pieces + 1];
    path[0] = from;
    path[pieces] = to;
    for (int step = pieces; step > 1; step /= 2) {
      for (int middle = step / 2; middle < pieces; middle += step) {
        final Vector3f before = path[middle - step / 2];
        final Vector3f after = path[middle + step / 2];
        final float bend = JAGGEDNESS * before.distance(after);
        path[middle] =
            before
                .add(after)
                .multLocal(0.5f)
                .addLocal(
                    bend * (float) random.nextDouble(-1, 1),
                    0.35f * bend * (float) random.nextDouble(-1, 1),
                    bend * (float) random.nextDouble(-1, 1));
      }
    }
    return path;
  }

  /**
   * emerging: it comes out of a cloud and is faint at first.
   */
  private void addPath(Vector3f[] path, float width, float strength, boolean fading, boolean emerging) {
    for (int piece = 0; piece + 1 < path.length; piece++) {
      final float part = (float) piece / path.length;
      final float left = fading ? 1 - part : 1;
      final float seen = emerging ? Math.min(1, 0.1f + 5 * part) : 1;
      final Vector3f from = path[piece];
      final Vector3f to = path[piece + 1];
      group.add(
          from.x,
          from.y,
          from.z,
          width * (0.4f + 0.6f * left),
          to.x,
          to.y,
          to.z,
          strength * left * seen,
          0,
          0,
          0,
          0,
          0,
          0,
          0,
          0);
    }
  }
}
