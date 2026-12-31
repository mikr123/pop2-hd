package pop2.land3d;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState.FaceCullMode;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Node;
import com.jme3.texture.Texture2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Beams of fire with flames winding around them, the rocks and sparks that they throw up, and their light.
 */
final class FireBeams {

  /**
   * The middle of the whirl of smoke. (Also in FireColumn.frag.)
   */
  private static final float SMOKE_HEIGHT = 3.35f;

  /**
   * A low one without smoke and rings: how large it is, and how high its embers fly.
   */
  private static final float LOW_SIZE = 0.80f;

  private static final float LOW_EMBERS = 1.6f;

  private static final int PIECES = 16;
  private static final int EMBERS = 30;
  private static final float LIGHT = 2.6f;
  private static final float LOW_LIGHT = 0.73f;

  private final Fires fires;
  private final InstanceGroup beams;

  /**
   * Tells the shadow filter how near the beams are: it would draw the shadows on the land over them.
   */
  private final InstanceGroup beamDepths;

  private final InstanceGroup pieces;
  private final Node node = new Node("fire beams");
  private final List<Vector4f> lights = new ArrayList<>();
  private float time;

  /**
   * pieceMaterial: that of the simple models.
   */
  FireBeams(Fires fires, AssetManager assets, Texture2D noise, Material pieceMaterial) {
    this.fires = fires;
    final Material material = createMaterial(assets, noise);
    SeeThrough.applyTo(material);
    material.getAdditionalRenderState().setDepthWrite(false);
    beams = createGroup(material, TransparentOrder.FIRE_BEAMS);
    final Material depthMaterial = createMaterial(assets, noise);
    depthMaterial.setBoolean("OnlyDepth", true);
    depthMaterial.getAdditionalRenderState().setColorWrite(false);
    beamDepths = createGroup(depthMaterial, TransparentOrder.FIRE_BEAM_DEPTHS);
    pieces = new InstanceGroup("thrown rocks", DebrisModels.CLOD.create(), pieceMaterial);
    pieces.setShadowMode(ShadowMode.CastAndReceive);
    node.attachChild(beams);
    node.attachChild(beamDepths);
    node.attachChild(pieces);
  }

  private static Material createMaterial(AssetManager assets, Texture2D noise) {
    final Material created = new Material(assets, "pop2/land3d/FireColumn.j3md");
    created.setTexture("Noise", noise);
    created.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
    return created;
  }

  private static InstanceGroup createGroup(Material material, TransparentOrder order) {
    final InstanceGroup group = new InstanceGroup("fire beams", Fires.createSquare(), material);
    group.setQueueBucket(Bucket.Transparent);
    group.setShadowMode(ShadowMode.Off);
    order.applyTo(group);
    return group;
  }

  Node getNode() {
    return node;
  }

  void begin(float seconds) {
    time += seconds;
    beams.clear();
    beamDepths.clear();
    pieces.clear();
    lights.clear();
  }

  void finish() {
    beams.finish();
    beamDepths.finish();
    pieces.finish();
  }

  /**
   * The light that the beams throw on everything around: places and strengths.
   */
  List<Vector4f> getLights() {
    return lights;
  }

  /**
   * share: tells it apart from others, 0 to 1. risen: how much of it has shot up. low: without smoke and rings.
   */
  void add(Vector3f place, float share, float risen, float strength, float size, boolean low) {
    final float shownSize = low ? LOW_SIZE * size : size;
    for (final InstanceGroup group : new InstanceGroup[] {beams, beamDepths}) {
      group.add(place.x, place.y, place.z, shownSize, 40 * share, risen, strength, low ? 0 : 1, 0, 0, 0, 0, 0, 0, 0, 0);
    }
    addPieces(place, share, strength, shownSize, low ? PIECES / 2 : PIECES);
    addEmbers(place, share, strength, shownSize, low ? LOW_EMBERS : SMOKE_HEIGHT * risen, low ? EMBERS / 2 : EMBERS);
    final float flicker = 0.88f + 0.12f * FastMath.sin(19 * time + 40 * share) * FastMath.sin(31 * time);
    final float light = (low ? LOW_LIGHT : LIGHT) * strength * flicker;
    lights.add(new Vector4f(place.x, place.y + 0.9f * shownSize, place.z, light));
  }

  /**
   * Rocks thrown out of the burst ground again and again. A piece has no memory: where it is follows from the time and
   * its number.
   */
  private void addPieces(Vector3f place, float share, float strength, float size, int count) {
    for (int piece = 0; piece < count; piece++) {
      final float passed = 0.85f * time + 0.618034f * piece + share;
      final float age = passed - FastMath.floor(passed);
      final int number = piece + 31 * (int) (passed % 1000);
      final float angle = FastMath.TWO_PI * Scatter.get(number, 1);
      final float away = size * (0.35f + (0.5f + 0.8f * Scatter.get(number, 2)) * age);
      final float up = size * (3.2f + 2.2f * Scatter.get(number, 3)) * age * (1 - age);
      final float scale = strength * (0.7f + 1.5f * FastMath.sqr(Scatter.get(number, 4))) * Math.min(1, 6 * (1 - age));
      final float dark = 0.34f + 0.2f * Scatter.get(number, 5);
      pieces.add(
          place.x + away * FastMath.cos(angle),
          place.y + 0.05f + up,
          place.z + away * FastMath.sin(angle),
          9 * age + number,
          scale,
          scale,
          7 * age * Scatter.get(number, 6),
          0,
          dark,
          0.85f * dark,
          0.8f * dark,
          0,
          0,
          0,
          0,
          0);
    }
  }

  private void addEmbers(Vector3f place, float share, float strength, float size, float height, int count) {
    for (int ember = 0; ember < count; ember++) {
      final float passed = 0.5f * time + 0.618034f * ember + share;
      final float age = passed - FastMath.floor(passed);
      final int number = ember + 37 * (int) (passed % 1000);
      final float angle = FastMath.TWO_PI * Scatter.get(number, 1) + 2.6f * age;
      final float away = size * (0.35f + 0.65f * Scatter.get(number, 2) * (0.4f + age));
      final Vector3f there =
          place.add(
              away * FastMath.cos(angle),
              size * height * age * (0.35f + 0.65f * Scatter.get(number, 3)),
              away * FastMath.sin(angle));
      fires.addEmber(there, strength * (0.020f + 0.022f * Scatter.get(number, 4)), age);
    }
  }
}
