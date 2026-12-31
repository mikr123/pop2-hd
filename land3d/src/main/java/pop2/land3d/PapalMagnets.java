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
import pop2.gfx.LandScene;
import pop2.logic.ObjectKind;
import pop2.logic.ObjectState;

/**
 * The papal magnets, where the people of a deity gather: a ball of light with its rays for the good one, a glowing red
 * whirl with lightning for the evil one.
 */
final class PapalMagnets {

  private static final int EVIL = 2;

  private static final float GROWING_SECONDS = 0.6f;

  /**
   * How high the middle of a magnet floats above the ground, above somebody who stands below, and above the roof of a
   * house.
   */
  private static final float LOW = 0.95f;

  private static final float ABOVE_PEOPLE = 1.75f;
  private static final float ABOVE_ROOF = 0.60f;

  private static final float SUN_SIZE = 1.0f;
  private static final float WHIRL_SIZE = 0.76f;

  /**
   * What the presentation remembers of the magnet of a deity.
   */
  private static final class Hovering {

    private int cellX = -1;
    private int cellY = -1;
    private float height;
    private float age;

    private int getCellX() {
      return cellX;
    }

    private void setCellX(int cellX) {
      this.cellX = cellX;
    }

    private int getCellY() {
      return cellY;
    }

    private void setCellY(int cellY) {
      this.cellY = cellY;
    }

    private float getHeight() {
      return height;
    }

    private void setHeight(float height) {
      this.height = height;
    }

    private float getAge() {
      return age;
    }

    private void setAge(float age) {
      this.age = age;
    }
  }

  private final LandSurface surface;
  private final HouseModels houses;
  private final InstanceGroup suns;
  private final InstanceGroup whirls;

  /**
   * Tell the shadow filter how near the magnets are: it would draw the shadows on the land over them.
   */
  private final InstanceGroup sunDepths;

  private final InstanceGroup whirlDepths;
  private final Node node = new Node("papal magnets");
  private final Hovering[] hovering = {new Hovering(), new Hovering()};
  private final List<Vector4f> lights = new ArrayList<>();
  private float time;
  private int picturesDrawn;

  PapalMagnets(LandSurface surface, AssetManager assets, Texture2D noise, HouseModels houses) {
    this.surface = surface;
    this.houses = houses;
    suns = createGroup(assets, noise, false, false);
    whirls = createGroup(assets, noise, true, false);
    sunDepths = createGroup(assets, noise, false, true);
    whirlDepths = createGroup(assets, noise, true, true);
  }

  private InstanceGroup createGroup(AssetManager assets, Texture2D noise, boolean evil, boolean onlyDepth) {
    final Material material = new Material(assets, "pop2/land3d/PapalMagnet.j3md");
    material.setTexture("Noise", noise);
    material.setBoolean("Evil", evil);
    material.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
    if (onlyDepth) {
      material.setBoolean("OnlyDepth", true);
      material.getAdditionalRenderState().setColorWrite(false);
    } else {
      SeeThrough.applyTo(material);
      material.getAdditionalRenderState().setDepthWrite(false);
    }
    final InstanceGroup group = new InstanceGroup("papal magnets", Fires.createSquare(), material);
    group.setQueueBucket(Bucket.Transparent);
    group.setShadowMode(ShadowMode.Off);
    (onlyDepth ? TransparentOrder.PAPAL_MAGNET_DEPTHS : TransparentOrder.PAPAL_MAGNETS).applyTo(group);
    node.attachChild(group);
    return group;
  }

  Node getNode() {
    return node;
  }

  /**
   * The light that the magnets throw on everything around: places and strengths.
   */
  List<Vector4f> getLights() {
    return lights;
  }

  static boolean isShown(LandScene.Body body) {
    return body.kind() == ObjectKind.PAPAL_MAGNET;
  }

  void update(LandScene scene, float seconds) {
    time += seconds;
    lights.clear();
    final List<InstanceGroup> groups = List.of(suns, whirls, sunDepths, whirlDepths);
    groups.forEach(InstanceGroup::clear);
    if (picturesDrawn < JmeLandEngine.PREPARED) {
      picturesDrawn++;
      addUnseen(scene.area(), groups);
    }
    for (final LandScene.Foot foot : scene.bodies()) {
      if (isShown(foot.body())) {
        add(scene, foot, seconds);
      }
    }
    groups.forEach(InstanceGroup::finish);
  }

  /**
   * The graphics card translates a shader when it first has to colour points with it, and for these the picture would
   * stop for seconds: so both are drawn in the middle of the pictures that nobody sees yet, wholly see-through.
   */
  private void addUnseen(LandScene.Area area, List<InstanceGroup> groups) {
    final float x = 0.5f * (area.left() + area.right());
    final float z = 0.5f * (area.top() + area.bottom());
    groups.forEach(group -> group.add(x, surface.getHeight(x, z) + 1, z, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0));
  }

  private void add(LandScene scene, LandScene.Foot foot, float seconds) {
    final boolean evil = foot.body().owner() == EVIL;
    final Hovering own = hovering[evil ? 1 : 0];
    final float wanted = findHeight(scene, foot);
    if (own.getCellX() != (int) foot.x() || own.getCellY() != (int) foot.y()) {
      own.setCellX((int) foot.x());
      own.setCellY((int) foot.y());
      own.setHeight(wanted);
      own.setAge(0);
    }
    own.setAge(own.getAge() + (seconds));
    own.setHeight(own.getHeight() + ((wanted - own.getHeight()) * Math.min(1, 4 * seconds)));
    final float x = (float) foot.x();
    final float y = (float) foot.y();
    final Vector3f ground = new Vector3f(x, Math.max(0, surface.getHeight(x, y)), y);
    final float grown = Blend.smoothStep(0, 1, own.getAge() / GROWING_SECONDS);
    final float size = (evil ? WHIRL_SIZE : SUN_SIZE) * (0.3f + 0.7f * grown);
    final float sway = 0.03f * FastMath.sin(1.6f * time + (evil ? FastMath.PI : 0));
    for (final InstanceGroup group : evil ? List.of(whirls, whirlDepths) : List.of(suns, sunDepths)) {
      group.add(
          ground.x,
          ground.y + own.getHeight() + sway,
          ground.z,
          size,
          own.getHeight() / size,
          grown,
          0,
          0,
          0,
          0,
          0,
          0,
          0,
          0,
          0,
          0);
    }
    final float flicker =
        evil
            ? 0.64f + 0.16f * FastMath.sin(17 * time) * FastMath.sin(11 * time)
            : 0.95f + 0.05f * FastMath.sin(2.1f * time);
    lights.add(new Vector4f(ground.x, ground.y + own.getHeight(), ground.z, grown * flicker));
  }

  /**
   * High enough that neither the house on its cell hides it nor it hides who waits there.
   */
  private float findHeight(LandScene scene, LandScene.Foot magnet) {
    final boolean awaited =
        scene.bodies().stream().anyMatch(foot -> foot.body().kind() == ObjectKind.WALKER && isOnSameCell(foot, magnet));
    final float height = awaited ? ABOVE_PEOPLE : LOW;
    final float roof = findRoof(scene, magnet);
    return roof == 0 ? height : Math.max(height, roof + ABOVE_ROOF);
  }

  /**
   * The height of the house on the cell of the magnet, 0 if there is none.
   */
  private float findRoof(LandScene scene, LandScene.Foot magnet) {
    float roof = 0;
    for (final LandScene.Foot foot : scene.bodies()) {
      final LandScene.Body body = foot.body();
      final int owner = Math.min(body.owner(), 2);
      if (body.kind() == ObjectKind.SETTLEMENT
          && body.state() != ObjectState.RUIN
          && isOnSameCell(foot, magnet)
          && houses.isSettlementAvailable(body.form(), owner)) {
        roof = houses.getHeight(body.form(), owner);
      }
    }
    return roof;
  }

  private static boolean isOnSameCell(LandScene.Foot first, LandScene.Foot second) {
    return (int) first.x() == (int) second.x() && (int) first.y() == (int) second.y();
  }
}
