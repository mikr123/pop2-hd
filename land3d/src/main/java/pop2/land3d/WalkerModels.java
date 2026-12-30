package pop2.land3d;

import com.jme3.anim.AnimComposer;
import com.jme3.anim.Armature;
import com.jme3.anim.SkinningControl;
import com.jme3.anim.tween.action.BlendableAction;
import com.jme3.asset.AssetManager;
import com.jme3.asset.ModelKey;
import com.jme3.asset.plugins.FileLocator;
import com.jme3.material.Material;
import com.jme3.math.Matrix4f;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.scene.control.AbstractControl;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import pop2.gfx.LandScene;
import pop2.install.ProgramFolder;
import pop2.logic.HeroType;
import pop2.logic.NeutralType;
import pop2.logic.ObjectKind;

/**
 * Walkers, heroes and neutral creatures from model files with a skeleton (glTF), in the folder of the figures
 * (ProgramFolder.findFigures): walkerCLASS_blue_near.glb, hero_perseus_red_far.glb, creature_plants_trees_near.glb and
 * so on. They look towards z, are one length high and know the movements of Clip. A graphics class without files looks
 * like class 0, the second blond man like the first; without those, for a hero without files or for people without a
 * deity, PeopleModels are shown, for a creature without files the original's picture.
 *
 * <p>The poses of all joints are worked out once and lie in a small picture, a row for each moment. So the graphics
 * card draws all walkers of a kind at once, each in its own pose.
 */
final class WalkerModels {

  /**
   * The movements, by their names in the files; each repeats itself, except for the fall.
   */
  enum Clip {

    STAND("Stand"),
    WALK("Walk"),
    FIGHT("Fight"),
    CHEER("Cheer"),
    PANIC("Panic"),
    FALL("Fall");

    private final String fileName;

    Clip(String fileName) {
      this.fileName = fileName;
    }

    /**
     * The row of the joints' picture for a moment of this movement (one time through: 0 to 1).
     */
    private int getRow(float moment) {
      final float part = this == FALL ? moment : moment - (float) Math.floor(moment);
      return ordinal() * MOMENTS + Math.min(MOMENTS - 1, (int) (part * MOMENTS));
    }

    private String getFileName() {
      return fileName;
    }
  }

  private static final int CLASSES = 8;
  private static final int BLOND_MAN = 3;
  private static final int SECOND_BLOND_MAN = 4;
  private static final int MOMENTS = 48;

  /**
   * The top of the head as seen from its joint.
   */
  private static final Vector3f CROWN = new Vector3f(0, 0.21f, 0.02f);

  /**
   * How much the feathers of the phoenix shine by themselves, compared with the light of the sky.
   */
  private static final float BURNING_GLOW = 0.8f;

  /**
   * Whose top of the head is below this lies on the ground (lengths).
   */
  private static final float LYING = 0.5f;

  /**
   * A joint is a matrix of three rows with four numbers.
   */
  private static final int PIXELS_PER_JOINT = 3;

  /**
   * Below so many pixels per point of the original the simple models do: a person is less than 50 pixels high then.
   */
  private static final double NEAR = 1.5;

  /**
   * owner: 0 for a creature, which belongs to no deity.
   */
  private record Key(String figure, int owner, boolean near) {

    private String getFileName() {
      final String colour = owner == 0 ? "" : owner == 1 ? "_blue" : "_red";
      return figure + colour + (near ? "_near" : "_far") + ".glb";
    }
  }

  /**
   * The poses of a model.
   *
   * @param seconds how long each movement takes, by its ordinal
   * @param stride how far it gets with two steps, so that its feet do not slide (its heights)
   * @param crowns where the top of the head is, by the rows of the joints' picture
   */
  private record Poses(Texture2D joints, float[] seconds, float stride, Vector3f[] crowns) {

    /**
     * Some models lie on the ground at the end of their fall, others only move their limbs and have to be laid down.
     */
    private boolean isLyingAfterFall() {
      return crowns[Clip.FALL.getRow(1)].y < LYING;
    }
  }

  private record Model(InstanceGroup group, Poses poses) {
  }

  /**
   * The creatures with usable files; the game asks for them from its own thread.
   */
  private static final Set<NeutralType> CREATURES = ConcurrentHashMap.newKeySet();

  static {
    for (final NeutralType type : NeutralType.values()) {
      if (Files.exists(ProgramFolder.findFigures().resolve(new Key(getName(type), 0, true).getFileName()))
          && Files.exists(ProgramFolder.findFigures().resolve(new Key(getName(type), 0, false).getFileName()))) {
        CREATURES.add(type);
      }
    }
  }

  private final Map<Key, Model> models = new ConcurrentHashMap<>();
  private final List<Material> materials = new ArrayList<>();
  private final Node node = new Node("walkers");
  private final AssetManager assets;
  private final Texture2D noise;
  private final Vector3f toSun;
  private boolean near;

  WalkerModels(AssetManager assets, Texture2D noise, Vector3f toSun) {
    this.assets = assets;
    this.noise = noise;
    this.toSun = toSun;
    final Path folder = ProgramFolder.findFigures();
    if (!Files.isDirectory(folder)) {
      return;
    }
    assets.registerLocator(folder.toString(), FileLocator.class);
    final List<Key> keys = new ArrayList<>();
    for (int graphicsClass = 0; graphicsClass < CLASSES; graphicsClass++) {
      addKeys(keys, getName(graphicsClass));
    }
    for (final HeroType hero : HeroType.values()) {
      addKeys(keys, getName(hero));
    }
    for (final NeutralType type : CREATURES) {
      keys.add(new Key(getName(type), 0, true));
      keys.add(new Key(getName(type), 0, false));
    }
    keys.removeIf(key -> !Files.exists(folder.resolve(key.getFileName())));
    // (one after the other the many files would hold up the start for seconds)
    keys.parallelStream().forEach(this::load);
    models
        .values()
        .forEach(
            model -> {
              node.attachChild(model.group());
              materials.add(model.group().getMaterial());
            });
  }

  static boolean isCreatureAvailable(NeutralType type) {
    return CREATURES.contains(type);
  }

  private static String getName(int graphicsClass) {
    return "walker" + graphicsClass;
  }

  private static String getName(HeroType hero) {
    return "hero_" + hero.name().toLowerCase(Locale.ROOT);
  }

  private static String getName(NeutralType type) {
    return "creature_" + type.name().toLowerCase(Locale.ROOT);
  }

  private static void addKeys(List<Key> keys, String figure) {
    for (int owner = 1; owner <= 2; owner++) {
      keys.add(new Key(figure, owner, true));
      keys.add(new Key(figure, owner, false));
    }
  }

  private void load(Key key) {
    try {
      models.put(key, createModel(key.getFileName()));
    } catch (RuntimeException failure) { // (a file that does not fit must not stop the land)
      System.err.println("figure not usable: " + key.getFileName() + ": " + failure);
      CREATURES.removeIf(type -> getName(type).equals(key.figure()));
    }
  }

  private Model createModel(String name) {
    final Spatial model = assets.loadModel(new ModelKey(name));
    final Geometry geometry = findGeometry(model);
    final Material material = new Material(assets, "pop2/land3d/Walker.j3md");
    material.setTexture("Noise", noise);
    material.setVector3("ToSun", toSun);
    material.setTexture("Skin", geometry.getMaterial().getTextureParam("BaseColorMap").getTextureValue());
    if (name.startsWith(getName(NeutralType.RAISES_FIRE))) {
      material.setFloat("Glow", BURNING_GLOW);
    }
    final Poses poses = createPoses(model);
    material.setTexture("Joints", poses.joints());
    final InstanceGroup group = new InstanceGroup(name, createMesh(geometry.getMesh()), material);
    group.setShadowMode(ShadowMode.CastAndReceive);
    return new Model(group, poses);
  }

  private Model findWalker(int graphicsClass, int owner) {
    final Model model = models.get(new Key(getName(graphicsClass), owner, near));
    if (model != null || graphicsClass == 0) {
      return model;
    }
    return findWalker(graphicsClass == SECOND_BLOND_MAN ? BLOND_MAN : 0, owner);
  }

  static Geometry findGeometry(Spatial model) {
    final List<Geometry> found = new ArrayList<>();
    model.depthFirstTraversal(
        part -> {
          if (part instanceof Geometry geometry) {
            found.add(geometry);
          }
        });
    if (found.size() != 1) {
      throw new IllegalArgumentException(found.size() + " meshes instead of one");
    }
    return found.get(0);
  }

  private static <T extends AbstractControl> T findControl(Spatial model, Class<T> type) {
    final List<T> found = new ArrayList<>();
    model.depthFirstTraversal(
        part -> {
          final T control = part.getControl(type);
          if (control != null) {
            found.add(control);
          }
        });
    if (found.isEmpty()) {
      throw new IllegalArgumentException("no " + type.getSimpleName());
    }
    return found.get(0);
  }

  /**
   * The mesh with joints and weights in buffers that the engine leaves alone.
   */
  private static Mesh createMesh(Mesh given) {
    final Mesh mesh = new Mesh();
    copy(given, Type.Position, mesh, Type.Position, 3);
    copy(given, Type.Normal, mesh, Type.Normal, 3);
    copy(given, Type.TexCoord, mesh, Type.TexCoord, 2);
    copy(given, Type.BoneIndex, mesh, Type.TexCoord2, 4);
    copy(given, Type.BoneWeight, mesh, Type.TexCoord3, 4);
    final int[] corners = new int[3 * given.getTriangleCount()];
    for (int index = 0; index < corners.length; index++) {
      corners[index] = given.getIndexBuffer().get(index);
    }
    mesh.setBuffer(Type.Index, 3, corners);
    mesh.updateBound();
    return mesh;
  }

  private static void copy(Mesh from, Type source, Mesh to, Type target, int components) {
    final VertexBuffer buffer = from.getBuffer(source);
    final float[] values = new float[components * from.getVertexCount()];
    for (int index = 0; index < values.length; index++) {
      values[index] = ((Number) buffer.getElementComponent(index / components, index % components)).floatValue();
    }
    to.setBuffer(target, components, values);
  }

  /**
   * One model at a time: jMonkeyEngine works out the moments of all animations in the same shared memory.
   */
  private static synchronized Poses createPoses(Spatial model) {
    final AnimComposer composer = findControl(model, AnimComposer.class);
    final Armature armature = findControl(model, SkinningControl.class).getArmature();
    final int width = PIXELS_PER_JOINT * armature.getJointCount();
    final int height = MOMENTS * Clip.values().length;
    final ByteBuffer pixels = BufferUtils.createByteBuffer(4 * Float.BYTES * width * height);
    final FloatBuffer numbers = pixels.asFloatBuffer();
    final float[] seconds = new float[Clip.values().length];
    final Vector3f[][] feet = new Vector3f[MOMENTS][];
    final Vector3f[] crowns = new Vector3f[height];
    composer.setGlobalSpeed(0);
    for (final Clip clip : Clip.values()) {
      // (else the first moments are mixed with the movement before)
      ((BlendableAction) composer.action(clip.getFileName())).setTransitionLength(0);
      final double length = composer.setCurrentAction(clip.getFileName()).getLength();
      seconds[clip.ordinal()] = (float) length;
      for (int moment = 0; moment < MOMENTS; moment++) {
        composer.setTime(length * moment / MOMENTS);
        model.updateLogicalState(0);
        armature.update();
        crowns[clip.ordinal() * MOMENTS + moment] =
            armature.getJoint("head").getModelTransform().transformVector(CROWN, new Vector3f());
        if (clip == Clip.WALK) {
          feet[moment] = new Vector3f[] {getPlace(armature, "footL"), getPlace(armature, "footR")};
        }
        for (final Matrix4f matrix : armature.computeSkinningMatrices()) {
          numbers.put(matrix.m00).put(matrix.m01).put(matrix.m02).put(matrix.m03);
          numbers.put(matrix.m10).put(matrix.m11).put(matrix.m12).put(matrix.m13);
          numbers.put(matrix.m20).put(matrix.m21).put(matrix.m22).put(matrix.m23);
        }
      }
    }
    final Texture2D texture = new Texture2D(new Image(Image.Format.RGBA32F, width, height, pixels, ColorSpace.Linear));
    texture.setMinFilter(Texture.MinFilter.NearestNoMipMaps);
    texture.setMagFilter(Texture.MagFilter.Nearest);
    return new Poses(texture, seconds, measureStride(feet), crowns);
  }

  private static Vector3f getPlace(Armature armature, String joint) {
    return armature.getJoint(joint).getModelTransform().getTranslation().clone();
  }

  /**
   * One foot swings forwards, the other one stands on the ground: the body gets on as fast as that one moves backwards.
   */
  private static float measureStride(Vector3f[][] feet) {
    float way = 0;
    for (int moment = 0; moment < MOMENTS; moment++) {
      final Vector3f[] now = feet[moment];
      final Vector3f[] next = feet[(moment + 1) % MOMENTS];
      way += Math.max(now[0].z - next[0].z, now[1].z - next[1].z);
    }
    if (way <= 0) {
      throw new IllegalArgumentException("does not walk towards z");
    }
    return way;
  }

  private static int getRow(Poses poses, Movement movement) {
    return movement.clip().getRow(movement.seconds() / poses.seconds()[movement.clip().ordinal()]);
  }

  private static int getWalkRow(Poses poses, Movement movement, float height) {
    return Clip.WALK.getRow(movement.way() / (poses.stride() * height));
  }

  /**
   * The top of the head of a person that stands upright; as high as the person when there is no model for it.
   */
  Vector3f findCrown(LandScene.Body body, Vector3f foot, float heading, float height, Movement movement) {
    final Model model = findModel(body);
    if (model == null) {
      return foot.add(0, height, 0);
    }
    final Vector3f[] crowns = model.poses().crowns();
    final Vector3f crown =
        new Vector3f()
            .interpolateLocal(
                crowns[getRow(model.poses(), movement)],
                crowns[getWalkRow(model.poses(), movement, height)],
                movement.pace());
    return new Quaternion().fromAngles(0, heading, 0).mult(crown).multLocal(height).addLocal(foot);
  }

  private Model findModel(LandScene.Body body) {
    if (body.kind() == ObjectKind.NEUTRAL) {
      return models.get(new Key(getName(NeutralType.values()[body.form()]), 0, near));
    }
    if (body.hero() != null) {
      return models.get(new Key(getName(body.hero()), body.owner(), near));
    }
    return findWalker(body.form() % CLASSES, body.owner());
  }

  Node getNode() {
    return node;
  }

  List<Material> getMaterials() {
    return materials;
  }

  static boolean isNear(double pixelsPerPoint) {
    return pixelsPerPoint >= NEAR;
  }

  void clear(double pixelsPerPoint) {
    near = isNear(pixelsPerPoint);
    models.values().forEach(model -> model.group().clear());
  }

  void finish() {
    models.values().forEach(model -> model.group().finish());
  }

  /**
   * What a walker does.
   *
   * @param seconds for how long
   * @param way how far it has walked (cells)
   * @param pace 1: it only walks, 0: it only does what the clip shows
   */
  record Movement(Clip clip, float seconds, float way, float pace) {

    static Movement of(Clip clip, float seconds) {
      return new Movement(clip, seconds, 0, 0);
    }
  }

  /**
   * Shows a person; false when there is no model for it.
   */
  boolean add(LandScene.Body body, Vector3f foot, float heading, float height, Pose pose, Movement movement) {
    final Model model = findModel(body);
    if (model == null) {
      return false;
    }
    final boolean fallsByItself = movement.clip() == Clip.FALL && model.poses().isLyingAfterFall();
    final Vector3f place = fallsByItself ? foot.add(0, pose.sunk() * height, 0) : foot;
    final int walkRow = getWalkRow(model.poses(), movement, height);
    add(
        model,
        place,
        heading,
        height,
        fallsByItself ? 0 : pose.lean(),
        pose.charred(),
        getRow(model.poses(), movement),
        walkRow,
        movement.pace());
    return true;
  }

  boolean isModelled(LandScene.Body body) {
    return findModel(body) != null;
  }

  /**
   * Shows a person that has a model on its way from one movement to another. part: how far it is (0 to 1).
   */
  void addChanging(
      LandScene.Body body,
      Vector3f foot,
      float heading,
      float height,
      Pose pose,
      Movement movement,
      Clip next,
      float part) {
    final Model model = findModel(body);
    final int nextRow = getRow(model.poses(), Movement.of(next, movement.seconds()));
    add(model, foot, heading, height, pose.lean(), pose.charred(), getRow(model.poses(), movement), nextRow, part);
  }

  private static void add(
      Model model,
      Vector3f foot,
      float heading,
      float height,
      float lean,
      float charred,
      int row,
      int secondRow,
      float part) {
    model.group().add(foot.x, foot.y, foot.z, heading, height, lean, charred, 0, row, secondRow, part, 0, 0, 0, 0, 0);
  }
}
