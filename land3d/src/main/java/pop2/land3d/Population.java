package pop2.land3d;

import com.jme3.asset.AssetManager;
import com.jme3.bounding.BoundingBox;
import com.jme3.material.Material;
import com.jme3.material.RenderState.FaceCullMode;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import pop2.gfx.LandScene;
import pop2.logic.HeroType;
import pop2.logic.NeutralType;
import pop2.logic.ObjectKind;
import pop2.logic.ObjectState;
import pop2.logic.Position;
import pop2.logic.Sequence;

/**
 * People, settlements, trees and rocks as models on the land as it is shown.
 */
final class Population {

  /**
   * The highest number of a wall or outbuilding (BuildingModels.createPart).
   */
  private static final int LAST_PART = 34;

  private static final int LAST_SIZE = 18;

  /**
   * From this size on a settlement has walls and outbuildings on the cells around it; the smaller ones fill their own.
   */
  private static final int FIRST_WITH_PARTS = 10;

  private static final float SINGLE_HOUSE_SIZE = 1.28f;

  private static final float PERSON_HEIGHT = 0.88f;
  private static final float CREATURE_HEIGHT = 2.2f;

  /**
   * How deep the giant that cracks the land is in the water (its heights).
   */
  private static final float SWIMMING_DEPTH = 0.5f;

  private static final float HERO_HEIGHT = 1.10f;

  /**
   * So far away from the edges of the layers trees and rocks stand, in cells.
   */
  private static final float ROOM_FOR_TREE = 0.14f;

  private static final float ROOM_FOR_ROCK = 0.36f;

  private static final int BURNT = 1;

  private static final float POLE = 1.05f;
  private static final float LOWEST_FLAG = 0.34f;

  /**
   * The flag stands beside the house, to the right as seen by the camera.
   */
  private static final float FLAG_ASIDE = 0.56f;

  private static final float FLAG_ASIDE_OF_BIG = 0.86f;
  private static final float BIG_POLE = 1.45f;

  /**
   * A piece of the city wall goes through the steps of its animation while it is being built and stays at the last one.
   */
  private static final int WALL_ANIMATION_LENGTH = 16;

  /**
   * So far in front of the middle of a house one passes it.
   */
  private static final float HOUSE_FRONT = 0.52f;

  /**
   * How far the vapour of the plague reaches.
   */
  private static final float PLAGUED_PERSON = 0.36f;

  private static final float PLAGUED_HOUSE = 0.58f;
  private static final float PLAGUED_BIG_HOUSE = 0.85f;
  private static final float PLAGUED_CASTLE = 1.02f;

  /**
   * The middle of the cloud around two who fight, and how high it is in front of a house.
   */
  private static final float FIGHT_ABOVE = 0.42f;

  private static final float HOUSE_FIGHT_ABOVE = 0.50f;
  private static final float MARK_ABOVE = 0.30f;

  /**
   * Whoever leans over farther falls or whirls through the air.
   */
  private static final float UPRIGHT = 0.5f;

  /**
   * Towards the camera.
   */
  private static final float FACING_EYE = FastMath.QUARTER_PI;

  /**
   * Where flags blow to as long as there is no storm: to the right of the picture.
   */
  private static final float TO_THE_RIGHT = 2.2f;

  private static final ColorRGBA[] DEITY = {
    new ColorRGBA(0.45f, 0.40f, 0.33f, 1),
    new ColorRGBA(0.020f, 0.105f, 0.46f, 1),
    new ColorRGBA(0.44f, 0.024f, 0.016f, 1)
  };

  private enum Sort {

    SETTLEMENT,
    RUIN,
    PART,
    WALKER,
    HERO,
    TREE,
    POLE,
    FLAG,
    SUN,
    MEDUSA,
    QUERY_MARK
  }

  /**
   * Which model: numbers of BuildingModels and the like.
   */
  private record Key(Sort sort, int number, int owner) {
  }

  private final LandSurface surface;
  private final Material material;
  private final Material treeMaterial;
  private final Fires fires;
  private final Winds winds;
  private final Plagues plagues;
  private final WalkerModels walkers;
  private final HouseModels houses;
  private final Whirlpools whirlpools;
  private final Faults faults;
  private final FootShades footShades;
  private final Rocks rocks;
  private final Node node = new Node("population");
  private final Captives captives;
  private final Duels duels;
  private final Map<Key, InstanceGroup> groups = new HashMap<>();
  private final Map<Integer, Track> tracks = new HashMap<>();

  /**
   * The numbers of the cells with a settlement.
   */
  private final Set<Integer> builtCells = new HashSet<>();

  private final Set<Integer> wallCells = new HashSet<>();

  private float time;

  Population(
      LandSurface surface,
      Material material,
      Material treeMaterial,
      Fires fires,
      Winds winds,
      Plagues plagues,
      WalkerModels walkers,
      HouseModels houses,
      Whirlpools whirlpools,
      Faults faults,
      FootShades footShades,
      Rocks rocks) {
    this.surface = surface;
    this.material = material;
    this.treeMaterial = treeMaterial;
    this.fires = fires;
    this.winds = winds;
    this.plagues = plagues;
    this.walkers = walkers;
    this.houses = houses;
    this.whirlpools = whirlpools;
    this.faults = faults;
    this.footShades = footShades;
    this.rocks = rocks;
    node.attachChild(walkers.getNode());
    node.attachChild(houses.getNode());
    node.attachChild(plagues.getNode());
    node.attachChild(footShades.getGeometry());
    node.attachChild(rocks.getNode());
    captives = new Captives(surface, walkers, footShades, material, node);
    duels = new Duels(fires);
  }

  /**
   * bends: whether the wind bends the models.
   */
  static Material createMaterial(AssetManager assets, boolean bends) {
    final Material created = new Material(assets, "pop2/land3d/Model.j3md");
    created.setBoolean("Bends", bends);
    // (leaves and cloth are seen from both sides)
    created.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
    return created;
  }

  Node getNode() {
    return node;
  }

  Captives getCaptives() {
    return captives;
  }

  Duels getDuels() {
    return duels;
  }

  static boolean isModelled(LandScene.Body body) {
    return switch (body.kind()) {
      case NONE -> body.form() > 0 && body.form() <= LAST_PART;
      case SETTLEMENT -> body.form() <= LAST_SIZE;
      case TREE,
          ROCK,
          BURNING_TREE,
          WALKER,
          BURNING_PERSON,
          WHIRLED_PERSON,
          DROWNING_PERSON,
          CRACK_VICTIM,
          SWAMP_VICTIM,
          CORPSE,
          CONVERTED ->
          true;
      case WALL_PIECE, WALL_RUBBLE -> HouseModels.isWallAvailable();
      case NEUTRAL ->
          WalkerModels.isCreatureAvailable(
              isTrailingPart(body) ? NeutralType.LOWERS_LAND : NeutralType.values()[body.form()]);
      default -> false;
    };
  }

  /**
   * The model of the creature shows it as a whole.
   */
  private static boolean isTrailingPart(LandScene.Body body) {
    return body.kind() == ObjectKind.NEUTRAL && body.form() == 0;
  }

  void update(LandScene scene, double pixelsPerPoint, boolean otherMap, float seconds) {
    time += seconds;
    if (otherMap) {
      captives.clear();
    }
    groups.values().forEach(InstanceGroup::clear);
    walkers.clear(pixelsPerPoint);
    houses.clear(pixelsPerPoint);
    footShades.clear();
    plagues.begin(otherMap, seconds);
    rocks.begin(otherMap, seconds);
    duels.begin(scene, surface, otherMap);
    builtCells.clear();
    wallCells.clear();
    for (final LandScene.Foot foot : scene.bodies()) {
      if (foot.body().kind() == ObjectKind.SETTLEMENT && foot.body().state() != ObjectState.RUIN) {
        builtCells.add(getCell(foot.x(), foot.y()));
      } else if (foot.body().kind() == ObjectKind.WALL_PIECE) {
        wallCells.add(getCell(foot.x(), foot.y()));
      }
    }
    for (final LandScene.Foot foot : scene.bodies()) {
      if (isModelled(foot.body()) && !isTrailingPart(foot.body())) {
        add(scene, foot, seconds);
      }
    }
    if (!otherMap) {
      findVanished(scene);
    }
    captives.update(scene.area(), seconds);
    duels.finish(seconds);
    groups.values().forEach(InstanceGroup::finish);
    walkers.finish();
    houses.finish();
    footShades.finish();
    plagues.finish();
    rocks.finish();
    tracks.values().removeIf(track -> !track.takeSeen());
  }

  /**
   * Who builds a house or goes into one is no longer to be seen either, but has not died.
   */
  private void findVanished(LandScene scene) {
    final Set<Integer> present = new HashSet<>();
    for (final LandScene.Foot foot : scene.bodies()) {
      if (foot.body().kind() != ObjectKind.NONE) {
        present.add(foot.body().id());
      }
    }
    for (final Map.Entry<Integer, Track> entry : tracks.entrySet()) {
      final Track track = entry.getValue();
      final Vector3f place = track.getPlace();
      if (!track.isSeen() && !present.contains(entry.getKey()) && !builtCells.contains(getCell(place.x, place.z))) {
        captives.takeVanished(scene, track, getHeight(track.getBody()));
      }
    }
  }

  private void add(LandScene scene, LandScene.Foot foot, float seconds) {
    final LandScene.Body body = foot.body();
    if (body.kind() == ObjectKind.NONE) {
      final Vector3f middle = findPlace(body.id() % Position.MAP_CELLS + 0.5, body.id() / Position.MAP_CELLS + 0.5);
      if (!houses.addSurrounding(body.sequence() / 9, body.sequence() % 9, middle)) {
        put(new Key(Sort.PART, body.form(), 0), new Stand(middle, 0, 1, 1, 0, 0), ColorRGBA.White);
      }
      return;
    }
    if (body.kind() == ObjectKind.SETTLEMENT) {
      addSettlement(foot, seconds);
      return;
    }
    if (captives.take(scene, foot, tracks.get(body.id()), getHeight(body))) {
      return;
    }
    final Vector3f place =
        switch (body.kind()) {
          case ROCK -> findPlace(foot, ROOM_FOR_ROCK);
          case TREE, BURNING_TREE -> findPlace(foot, ROOM_FOR_TREE);
          default -> findPlace(foot.x(), foot.y());
        };
    final Track track = follow(body, place, seconds);
    switch (body.kind()) {
      case WALL_PIECE -> addWall(body, foot, place);
      case WALL_RUBBLE -> houses.addWall(HouseModels.RUBBLE, place, 0);
      case ROCK -> rocks.add(body, place, track.getShare());
      case TREE, BURNING_TREE -> addTree(scene.worldType(), body, place, track);
      default -> addPerson(body, keepOutOfHouse(place), track);
    }
  }

  private Vector3f findPlace(LandScene.Foot foot, float room) {
    final Vector3f place = surface.keepOffEdge((float) foot.x(), (float) foot.y(), room);
    place.y = Math.max(0, place.y);
    return place;
  }

  private Vector3f findPlace(double x, double y) {
    return new Vector3f((float) x, Math.max(0, surface.getHeight((float) x, (float) y)), (float) y);
  }

  private Track follow(LandScene.Body body, Vector3f place, float seconds) {
    final Track track = tracks.computeIfAbsent(body.id(), id -> new Track(body, place));
    track.update(body, place, seconds);
    return track;
  }

  // -- settlements ---------------------------------------------------------------------------------------------------

  private void addSettlement(LandScene.Foot foot, float seconds) {
    final LandScene.Body body = foot.body();
    // (in the middle of its cell)
    final Vector3f place = findPlace(Math.floor(foot.x()) + 0.5, Math.floor(foot.y()) + 0.5);
    final Track track = follow(body, place, seconds);
    final int owner = Math.min(body.owner(), DEITY.length - 1);
    final float width = body.form() < FIRST_WITH_PARTS ? SINGLE_HOUSE_SIZE : 1;
    final Key key = new Key(Sort.SETTLEMENT, body.form(), owner);
    final float size = getHeight(key, width);
    final boolean ruin = body.state() == ObjectState.RUIN || body.state() == ObjectState.NEUTRAL_RUIN;
    final boolean burning =
        body.state() == ObjectState.BURNING_SETTLEMENT || body.state() == ObjectState.STRUCK_SETTLEMENT;
    if (ruin) {
      if (!houses.addRuin(body.form(), place)) {
        final float turned = FastMath.HALF_PI * (int) (4 * track.getShare());
        put(new Key(Sort.RUIN, 0, 0), new Stand(place, turned, width, 1, 0, 0.2f), ColorRGBA.White);
      }
      fires.addSmoke(place.add(0, 0.12f, 0), 0.16f, track.getShare());
      return;
    }
    final boolean lost = body.state() == ObjectState.BURNING_SETTLEMENT;
    final float charred = lost ? Math.min(0.85f, 0.25f * track.getStateSeconds()) : 0;
    if (houses.isSettlementAvailable(key.number(), owner)) {
      houses.addSettlement(key.number(), owner, place, charred);
    } else {
      put(key, new Stand(place, 0, width, width, 0, charred), ColorRGBA.White);
    }
    if (burning) {
      for (int fire = 0; fire < 5; fire++) {
        final float angle = fire * 1.2566f + 0.6f;
        final Vector3f corner =
            place.add(0.27f * FastMath.cos(angle), size * (0.15f + 0.13f * fire), 0.27f * FastMath.sin(angle));
        fires.addFire(corner, 0.27f, track.getShare() + 0.23f * fire);
      }
      fires.addSmoke(place.add(0, size, 0), 0.30f, track.getShare());
    }
    if (body.state() == ObjectState.ATTACK) {
      duels.addCloud(body, keepOutOfHouse(place).addLocal(0, HOUSE_FIGHT_ABOVE, 0));
    }
    if (!lost) {
      addFlag(body, place, track, owner);
    }
    if (body.marks().contains(LandScene.Mark.PLAGUED)) {
      final float radius =
          body.form() == LAST_SIZE
              ? PLAGUED_CASTLE
              : body.form() < FIRST_WITH_PARTS ? PLAGUED_HOUSE : PLAGUED_BIG_HOUSE;
      plagues.add(body.id(), place, radius, size, track.getShare());
    }
    addQueryMark(body, place.add(0, size + MARK_ABOVE, 0));
  }

  private float getHeight(Key key, float width) {
    if (houses.isSettlementAvailable(key.number(), key.owner())) {
      return houses.getHeight(key.number(), key.owner());
    }
    return getGroup(key).getMesh().getBound() instanceof BoundingBox box ? width * 2 * box.getYExtent() : 1;
  }

  private void addWall(LandScene.Body body, LandScene.Foot foot, Vector3f place) {
    final boolean alongX = isWallAt(foot, 1, 0) || isWallAt(foot, -1, 0);
    final boolean alongY = isWallAt(foot, 0, 1) || isWallAt(foot, 0, -1);
    final boolean crosswise = isInAnimation(body, Sequence.WALL_GATE_CROSSWISE);
    if (isInAnimation(body, Sequence.WALL_ALONG_X)) {
      houses.addWall(HouseModels.STRAIGHT_WALL, place, 0);
    } else if (isInAnimation(body, Sequence.WALL_ALONG_Y)) {
      houses.addWall(HouseModels.STRAIGHT_WALL, place, 1);
    } else if (crosswise || isInAnimation(body, Sequence.WALL_GATE)) {
      final boolean turned = alongX == alongY ? crosswise : alongY;
      houses.addWall(HouseModels.GATE, place, turned ? 1 : 0);
    } else {
      houses.addWall(HouseModels.TOWER, place, 0);
      for (int turns = 0; turns < 4; turns++) {
        if (isWallAt(foot, (1 - turns) % 2, (2 - turns) % 2)) {
          houses.addWall(HouseModels.STUB, place, turns);
        }
      }
    }
  }

  private static boolean isInAnimation(LandScene.Body body, int start) {
    return body.sequence() >= start && body.sequence() < start + WALL_ANIMATION_LENGTH;
  }

  private boolean isWallAt(LandScene.Foot foot, int stepX, int stepY) {
    return wallCells.contains(getCell(foot.x() + stepX, foot.y() + stepY));
  }

  private void addFlag(LandScene.Body body, Vector3f place, Track track, int owner) {
    final boolean big = body.form() >= FIRST_WITH_PARTS;
    final float aside = big ? FLAG_ASIDE_OF_BIG : FLAG_ASIDE;
    final float top = big ? BIG_POLE : POLE;
    final Vector3f foot = place.add(aside, 0, -aside);
    put(new Key(Sort.POLE, 0, 0), new Stand(foot, 0, 1, top / POLE, 0, 0), ColorRGBA.White);
    if (isLeader(body)) {
      addLeaderMark(body, foot.add(0, top, 0));
    }
    final float raised = LOWEST_FLAG + (top - 0.36f - LOWEST_FLAG) * (float) body.fullness();
    final ColorRGBA colour = DEITY[owner].mult(1.35f);
    colour.a = 40 * track.getShare();
    final float heading = winds.turnFlag(foot.x, foot.z, TO_THE_RIGHT);
    put(new Key(Sort.FLAG, 0, 0), new Stand(foot.add(0, raised, 0), heading, 1, 1, 0, 0), colour);
  }

  private static boolean isLeader(LandScene.Body body) {
    return body.marks().contains(LandScene.Mark.LEADER);
  }

  private void addLeaderMark(LandScene.Body body, Vector3f place) {
    final Sort sort = body.owner() == 2 ? Sort.MEDUSA : Sort.SUN;
    final float heading = FACING_EYE + 0.5f * FastMath.sin(1.3f * time);
    put(new Key(sort, 0, 0), new Stand(place, heading, 1.25f, 1.25f, 0, 0), ColorRGBA.White);
  }

  private void addQueryMark(LandScene.Body body, Vector3f place) {
    if (body.marks().contains(LandScene.Mark.QUERIED)) {
      final float heading = FACING_EYE + 0.6f * FastMath.sin(2 * time);
      final Vector3f floating = place.add(0, getFloating(), 0);
      put(new Key(Sort.QUERY_MARK, 0, 0), new Stand(floating, heading, 1.6f, 1.6f, 0, 0), ColorRGBA.White);
    }
  }

  private float getFloating() {
    return 0.03f * FastMath.sin(2.4f * time);
  }

  // -- trees ---------------------------------------------------------------------------------------------------------

  private static float getSize(TreeSpecies.Stage stage) {
    return switch (stage) {
      case SMALL -> 0.72f;
      case MIDDLE -> 0.88f;
      default -> 1;
    };
  }

  private void addTree(int worldType, LandScene.Body body, Vector3f place, Track track) {
    final float share = track.getShare();
    final boolean burning = body.kind() == ObjectKind.BURNING_TREE;
    final TreeSpecies.Stage stage =
        burning
            ? TreeSpecies.Stage.BIG
            : switch (body.sequence()) {
              case Sequence.TREE_GROWN -> TreeSpecies.Stage.BIG;
              case Sequence.TREE_ASH -> TreeSpecies.Stage.SMALL;
              case Sequence.TREE_EMBERS, Sequence.BURNING_TREE -> TreeSpecies.Stage.BARE;
              default -> TreeSpecies.Stage.MIDDLE;
            };
    if (!burning || track.getTree() == null) {
      track.setTree(TreeSpecies.choose(worldType, stage, share), (0.92f + 0.16f * share) * getSize(stage));
    }
    final int model = track.getTree().ordinal() * TreeSpecies.VARIANTS + (int) (share * TreeSpecies.VARIANTS);
    // (sinking: form is the depth in points)
    final Vector3f foot = place.add(0, -body.form() * SceneCamera.HEIGHT_OF_POINT, 0);
    final float size = track.getTreeSize();
    put(
        new Key(Sort.TREE, model, burning ? BURNT : 0),
        new Stand(foot, 17 * share, size, size, 0, burning ? 0.8f : 0),
        ColorRGBA.White);
    if (burning && body.form() == 0) {
      fires.addFire(place.add(0, 0.10f, 0), 0.22f, track.getShare());
      fires.addFire(place.add(0.05f, 0.45f, -0.03f), 0.30f, track.getShare() + 0.37f);
      fires.addSmoke(place.add(0, 0.9f, 0), 0.22f, track.getShare());
    }
  }

  // -- people --------------------------------------------------------------------------------------------------------

  private static int getCell(double x, double y) {
    return (int) y * LandScene.MAP_POINTS + (int) x;
  }

  private boolean isBuilt(Vector3f place) {
    return builtCells.contains(getCell(place.x, place.z));
  }

  /**
   * Whoever is in the cell of a settlement passes in front of the house, as on the pictures of the original.
   */
  private Vector3f keepOutOfHouse(Vector3f place) {
    if (!isBuilt(place)) {
      return place;
    }
    final float fromMiddleX = Math.abs(place.x - (int) place.x - 0.5f);
    final float fromMiddleZ = Math.abs(place.z - (int) place.z - 0.5f);
    final float aside = HOUSE_FRONT * (1 - 2 * Math.max(fromMiddleX, fromMiddleZ));
    return findPlace(place.x + aside, place.z + aside);
  }

  private static float getHeight(LandScene.Body body) {
    if (body.kind() == ObjectKind.NEUTRAL) {
      return CREATURE_HEIGHT;
    }
    return body.hero() != null ? HERO_HEIGHT : PERSON_HEIGHT;
  }

  private void addPerson(LandScene.Body body, Vector3f given, Track track) {
    Vector3f place = given;
    final float heading = track.getHeading();
    if (body.state() == ObjectState.FIGHT_LOST) {
      add(body, duels.getLoser(track, given, getHeight(body)), track);
      return;
    }
    if (body.state() == ObjectState.HERO_DEATH) {
      final float top = duels.addPassingHero(track, given, getHeight(body));
      addMarks(body, given.add(0, top + MARK_ABOVE, 0));
      return;
    }
    if (Duels.isHidden(body)) {
      duels.addCloud(body, given.add(0, isBuilt(given) ? HOUSE_FIGHT_ABOVE : FIGHT_ABOVE, 0));
      addMarks(body, given.add(0, getHeight(body) + MARK_ABOVE, 0));
      return;
    }
    if (body.state() == ObjectState.FIGHT_WON) {
      add(body, Duels.getWinner(body, track, given, getHeight(body)), track);
      footShades.add(given);
      addMarks(body, given.add(0, getHeight(body) + MARK_ABOVE, 0));
      return;
    }
    if (body.state() == ObjectState.WHIRLED) {
      place = Whirlwinds.getCarriedPlace(given, track.getShare(), time);
    }
    if (body.state() == ObjectState.WHIRLPOOL_DEATH) {
      place = whirlpools.findSwallowed(given, track.getShare(), track.getStateSeconds());
    }
    final boolean inCrack = body.kind() == ObjectKind.CRACK_VICTIM || body.state() == ObjectState.CRACK_DEATH;
    if (inCrack) {
      place = faults.findInside(place);
    }
    final boolean creature = body.kind() == ObjectKind.NEUTRAL;
    final float height = getHeight(body);
    final Pose pose = Pose.of(body, track);
    final boolean swimming =
        creature && body.form() == NeutralType.CRACKS_LAND.ordinal() && surface.getHeight(place.x, place.z) <= 0;
    final Vector3f foot = place.add(0, -(swimming ? SWIMMING_DEPTH : pose.sunk()) * height, 0);
    final WalkerModels.Movement movement = Pose.getMovement(body, track);
    if (!walkers.add(body, foot, heading, height, pose, movement) && !creature) {
      addSimplePerson(body, foot, heading, height, pose, track);
    }
    if (pose.sunk() <= 0 && Math.abs(pose.lean()) < UPRIGHT) {
      footShades.add(place);
    }
    if (inCrack
        || body.kind() == ObjectKind.BURNING_PERSON
        || body.state() == ObjectState.BURNING
        || body.state() == ObjectState.LAVA) {
      fires.addFire(place.add(0, 0.25f, 0), 0.20f, track.getShare());
      fires.addFire(place.add(0, 0.55f, 0), 0.16f, track.getShare() + 0.4f);
    } else if (body.hero() == HeroType.ACHILLES) { // (his head burns)
      // (behind the helmet, or the flames would hide it)
      final Vector3f back = new Vector3f(-FastMath.sin(heading), 0, -FastMath.cos(heading)).multLocal(0.08f * height);
      fires.addCrest(walkers.findCrown(body, foot, heading, height, movement).addLocal(back), height, track.getShare());
    } else if (creature && body.form() == NeutralType.RAISES_FIRE.ordinal()) {
      fires.addEmbers(foot.add(0, 0.62f * height, 0), 0.55f * height, track.getShare());
    } else if (creature && body.form() == NeutralType.RAISES_WHIRLWINDS.ordinal()) {
      fires.addWind(foot, height, track.getShare());
    }
    if (body.marks().contains(LandScene.Mark.PLAGUED)) {
      plagues.add(body.id(), place, PLAGUED_PERSON, height, track.getShare());
    }
    addMarks(body, place.add(0, height + MARK_ABOVE, 0));
  }

  private void add(LandScene.Body body, Duels.Stand stand, Track track) {
    if (!walkers.add(body, stand.foot(), stand.heading(), stand.height(), stand.pose(), stand.movement())) {
      addSimplePerson(body, stand.foot(), stand.heading(), stand.height(), stand.pose(), track);
    }
  }

  private void addMarks(LandScene.Body body, Vector3f above) {
    if (isLeader(body)) {
      addLeaderMark(body, above.add(0, getFloating(), 0));
      above.y += 0.45f;
    }
    addQueryMark(body, above);
  }

  private void addSimplePerson(
      LandScene.Body body, Vector3f foot, float heading, float height, Pose pose, Track track) {
    final Key key =
        body.hero() != null ? new Key(Sort.HERO, body.hero().ordinal(), 0) : new Key(Sort.WALKER, body.form() % 8, 0);
    final ColorRGBA colour = DEITY[Math.min(body.owner(), DEITY.length - 1)];
    getGroup(key)
        .add(
            foot.x,
            foot.y,
            foot.z,
            heading,
            height,
            height,
            pose.lean(),
            pose.charred(),
            colour.r,
            colour.g,
            colour.b,
            track.getShare(),
            pose.swing(),
            pose.change(),
            pose.leftArm(),
            pose.rightArm());
  }

  // -- instances -----------------------------------------------------------------------------------------------------

  /**
   * How a model without joints stands.
   */
  private record Stand(Vector3f place, float heading, float width, float height, float lean, float charred) {
  }

  private void put(Key key, Stand stand, ColorRGBA colour) {
    getGroup(key)
        .add(
            stand.place().x,
            stand.place().y,
            stand.place().z,
            stand.heading(),
            stand.width(),
            stand.height(),
            stand.lean(),
            stand.charred(),
            colour.r,
            colour.g,
            colour.b,
            colour.a,
            0,
            0,
            0,
            0);
  }

  private InstanceGroup getGroup(Key key) {
    return groups.computeIfAbsent(
        key,
        wanted -> {
          final InstanceGroup group =
              new InstanceGroup(
                  wanted.sort().name(), createMesh(wanted), wanted.sort() == Sort.TREE ? treeMaterial : material);
          group.setShadowMode(ShadowMode.CastAndReceive);
          node.attachChild(group);
          return group;
        });
  }

  private static Mesh createMesh(Key key) {
    return switch (key.sort()) {
      case SETTLEMENT -> BuildingModels.createSettlement(key.number(), key.owner());
      case RUIN -> BuildingModels.createRuin();
      case PART -> BuildingModels.createPart(key.number());
      case WALKER -> PeopleModels.createWalker(key.number());
      case HERO -> PeopleModels.createHero(HeroType.values()[key.number()]);
      case TREE ->
          TreeSpecies.values()[key.number() / TreeSpecies.VARIANTS].createMesh(
              key.number() % TreeSpecies.VARIANTS, key.owner() == BURNT);
      case POLE -> EmblemModels.createPole(POLE);
      case FLAG -> EmblemModels.createFlag();
      case SUN -> EmblemModels.createSun();
      case MEDUSA -> EmblemModels.createMedusaHead();
      case QUERY_MARK -> EmblemModels.createQueryMark();
    };
  }
}
