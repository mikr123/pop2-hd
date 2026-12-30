package pop2.land3d;

import com.jme3.asset.AssetManager;
import com.jme3.asset.ModelKey;
import com.jme3.bounding.BoundingBox;
import com.jme3.material.Material;
import com.jme3.material.RenderState.FaceCullMode;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.texture.Texture2D;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import pop2.install.ProgramFolder;

/**
 * Buildings from model files (glTF) in the same folder as those of WalkerModels, each as NAME_near.glb and
 * NAME_far.glb: houseSIZE (or houseSIZE_blue and houseSIZE_red), ringSIZE with what stands around a settlement from
 * this size on, ruinSIZE of the settlements from RUINS, and the pieces of the city wall. One cell is one length wide,
 * the front looks towards z.
 *
 * <p>A file has a mesh called cellPLACE for each cell it covers (places 0 to 8 of a square of 3 x 3 cells, row by row).
 * So every piece stands on the ground of its own cell. What has no file is shown with BuildingModels or the original's
 * picture.
 */
final class HouseModels {

  static final String TOWER = "wall_tower";
  static final String STRAIGHT_WALL = "wall_straight";
  static final String GATE = "wall_gate";
  static final String RUBBLE = "wall_rubble";

  /**
   * Half a wall towards x, from a tower to the border of its cell.
   */
  static final String STUB = "wall_stub";

  private static final int MIDDLE = 4;

  /**
   * The file with the ruin of each size: burnt down huts, houses, temples, the castle.
   */
  private static final int[] RUINS = {0, 0, 0, 0, 0, 5, 5, 5, 8, 9, 5, 8, 12, 13, 14, 13, 13, 17, 17};

  private static final int[] RINGS = {18, 14, 13, 10};
  private static final String FILES = "{house,ring,ruin,wall_}*_{near,far}.glb";

  private record Key(String name, int place, boolean near) {
  }

  private final Map<Key, InstanceGroup> groups = new ConcurrentHashMap<>();
  private final List<Material> materials = new ArrayList<>();
  private final Node node = new Node("houses");
  private final AssetManager assets;
  private final Texture2D noise;
  private final Vector3f toSun;
  private boolean near;

  /**
   * After WalkerModels, which tells the engine about the folder.
   */
  HouseModels(AssetManager assets, Texture2D noise, Vector3f toSun) {
    this.assets = assets;
    this.noise = noise;
    this.toSun = toSun;
    findFiles().parallelStream().forEach(this::load);
    groups
        .values()
        .forEach(
            group -> {
              node.attachChild(group);
              materials.add(group.getMaterial());
            });
  }

  private static List<String> findFiles() {
    final List<String> files = new ArrayList<>();
    if (Files.isDirectory(ProgramFolder.findFigures())) {
      try (DirectoryStream<Path> found = Files.newDirectoryStream(ProgramFolder.findFigures(), FILES)) {
        found.forEach(file -> files.add(file.getFileName().toString()));
      } catch (IOException failure) {
        System.err.println("houses not found: " + failure);
      }
    }
    return files;
  }

  /**
   * Whether there are models of the city wall; without them the original's pictures are shown.
   */
  static boolean isWallAvailable() {
    return WallFiles.FOUND;
  }

  private static final class WallFiles {

    private static final boolean FOUND =
        List.of(TOWER, STRAIGHT_WALL, GATE, RUBBLE, STUB).stream()
            .allMatch(
                name ->
                    Files.exists(ProgramFolder.findFigures().resolve(name + "_near.glb"))
                        && Files.exists(ProgramFolder.findFigures().resolve(name + "_far.glb")));
  }

  private void load(String file) {
    final int end = file.lastIndexOf('_');
    final boolean forNear = file.startsWith("_near", end);
    try {
      final List<Geometry> meshes = new ArrayList<>();
      assets
          .loadModel(new ModelKey(file))
          .depthFirstTraversal(
              part -> {
                if (part instanceof Geometry geometry) {
                  meshes.add(geometry);
                }
              });
      if (meshes.isEmpty()) {
        throw new IllegalArgumentException("no mesh");
      }
      final Material material = createMaterial(meshes.get(0));
      for (final Geometry mesh : meshes) {
        groups.put(new Key(file.substring(0, end), getPlace(mesh), forNear), createGroup(file, mesh, material));
      }
    } catch (RuntimeException failure) { // (a file that does not fit must not stop the land)
      System.err.println("house not usable: " + file + ": " + failure);
    }
  }

  private static int getPlace(Geometry mesh) {
    if (!mesh.getName().matches("cell[0-8].*")) {
      throw new IllegalArgumentException("mesh " + mesh.getName() + " is not called after its cell");
    }
    return mesh.getName().charAt(4) - '0';
  }

  private Material createMaterial(Geometry mesh) {
    final Material material = new Material(assets, "pop2/land3d/House.j3md");
    material.setTexture("Noise", noise);
    material.setVector3("ToSun", toSun);
    material.setTexture("Skin", mesh.getMaterial().getTextureParam("BaseColorMap").getTextureValue());
    // (cloth is seen from both sides)
    material.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
    return material;
  }

  private static InstanceGroup createGroup(String file, Geometry mesh, Material material) {
    mesh.getMesh().updateBound();
    final InstanceGroup group = new InstanceGroup(file + " " + mesh.getName(), mesh.getMesh(), material);
    group.setShadowMode(ShadowMode.CastAndReceive);
    return group;
  }

  Node getNode() {
    return node;
  }

  List<Material> getMaterials() {
    return materials;
  }

  void clear(double pixelsPerPoint) {
    near = WalkerModels.isNear(pixelsPerPoint);
    groups.values().forEach(InstanceGroup::clear);
  }

  void finish() {
    groups.values().forEach(InstanceGroup::finish);
  }

  private InstanceGroup find(String name, int place) {
    return groups.get(new Key(name, place, near));
  }

  private InstanceGroup findSettlement(int size, int owner) {
    final InstanceGroup plain = find("house" + size, MIDDLE);
    return plain != null || owner == 0 ? plain : find("house" + size + (owner == 1 ? "_blue" : "_red"), MIDDLE);
  }

  boolean isSettlementAvailable(int size, int owner) {
    return findSettlement(size, owner) != null;
  }

  float getHeight(int size, int owner) {
    return findSettlement(size, owner).getMesh().getBound() instanceof BoundingBox box
        ? box.getCenter().y + box.getYExtent()
        : 1;
  }

  void addSettlement(int size, int owner, Vector3f middle, float charred) {
    add(findSettlement(size, owner), middle, 0, charred);
  }

  /**
   * What stands on one of the cells around a settlement; false without a model of it.
   */
  boolean addSurrounding(int size, int place, Vector3f middle) {
    for (final int ring : RINGS) {
      if (size >= ring) {
        if (find("house" + size, MIDDLE) == null || !isRingAvailable(ring)) {
          return false;
        }
        final InstanceGroup group = find("ring" + ring, place);
        if (group != null) { // (nothing may stand there)
          add(group, middle, 0, 0);
        }
        return true;
      }
    }
    return false;
  }

  private boolean isRingAvailable(int ring) {
    for (int place = 0; place < 9; place++) {
      if (find("ring" + ring, place) != null) {
        return true;
      }
    }
    return false;
  }

  /**
   * False without a model of it.
   */
  boolean addRuin(int size, Vector3f middle) {
    final InstanceGroup group = find("ruin" + RUINS[Math.min(size, RUINS.length - 1)], MIDDLE);
    if (group != null) {
      add(group, middle, 0, 0);
    }
    return group != null;
  }

  /**
   * A piece of the city wall by its name, turned from x towards z.
   */
  void addWall(String name, Vector3f middle, int quarterTurns) {
    add(find(name, MIDDLE), middle, quarterTurns * FastMath.HALF_PI, 0);
  }

  private static void add(InstanceGroup group, Vector3f place, float turned, float charred) {
    group.add(
        place.x, place.y, place.z, charred, FastMath.cos(turned), FastMath.sin(turned), 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
  }
}
