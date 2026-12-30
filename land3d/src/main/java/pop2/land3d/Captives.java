package pop2.land3d;

import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Node;
import com.jme3.shader.VarType;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import pop2.gfx.LandScene;
import pop2.logic.ObjectKind;
import pop2.logic.ObjectState;
import pop2.logic.Position;

/**
 * People whom the fungus has caught: its threads bind them, then a mouth full of teeth comes up and devours them, or a
 * pit opens under them and pulls them in. For the game they are dead at once and gone after two ticks; what is seen
 * here goes on without it.
 */
final class Captives {

  private static final int VARIANTS = 2;

  /**
   * When the threads have reached the body, and when it can no longer move its arms.
   */
  private static final float CAUGHT = 0.30f;

  private static final float BOUND = 1.0f;

  /**
   * The mouth: when it is up and open, when its victim has fallen into it with its legs still outside, when it pulls it
   * in and has snapped shut, and when it goes.
   */
  private static final float MOUTH_UP = 0.8f;

  private static final float MOUTH_OPEN = 1.15f;
  private static final float FALLEN = 1.55f;
  private static final float PULLED_IN = 1.95f;
  private static final float SNAPPED = 2.25f;
  private static final float SNAP_SECONDS = 0.11f;
  private static final float MOUTH_LEAVES = 3.0f;
  private static final float MOUTH_GONE = 3.6f;

  private static final float WIDE_OPEN = 1.10f;

  /**
   * How far it darts forward when it snaps, as a part of its size.
   */
  private static final float DART = 0.20f;

  /**
   * How far from its middle the victim stands, both for a person of the usual size.
   */
  private static final float MOUTH_REACH = 0.86f;

  private static final float MOUTH_SIZE = 1.12f;
  private static final float PIT_SIZE = 1.1f;
  private static final float USUAL_HEIGHT = 0.88f;

  /**
   * The pit: when it is open, pulls its victim down and has it, and when it is closed.
   */
  private static final float PIT_OPEN = 0.6f;

  private static final float PULLING = 1.3f;
  private static final float SWALLOWED = 2.6f;
  private static final float PIT_SHUT = 2.8f;
  private static final float PIT_GONE = 3.2f;

  private static final int PULLS = 2;

  /**
   * As many as the shader of the land can cut out, and how wide that hole is as a part of the size of the pit.
   */
  private static final int MOST_PITS = 24;

  private static final float HOLE = 0.40f;

  /**
   * How far around their middles no other plant can stand, as a part of their size.
   */
  private static final float PIT_FOOT = 0.52f;

  private static final float MOUTH_FOOT = 0.36f;

  /**
   * On ground that is less even a pit would stick out of the slope.
   */
  private static final float EVEN = 0.07f;

  /**
   * Who comes so soon after the first one falls into the same pit, so far beside its middle.
   */
  private static final float SHARING = 0.4f;

  private static final float SHARED = 0.16f;

  /**
   * Towards the camera.
   */
  private static final float FRONT = FastMath.QUARTER_PI;

  /**
   * How far a mouth looks past the camera, so that one sees its victim from the side.
   */
  private static final float PAST_CAMERA = 0.85f;

  /**
   * Between the traps for several victims in one cell.
   */
  private static final float APART = 0.45f;

  private static final float LONGEST_PULL = 1.2f;
  private static final float HALF_STEP = 0.5f;

  private final LandSurface surface;
  private final WalkerModels walkers;
  private final FootShades footShades;
  private final InstanceGroup[] tendrils = new InstanceGroup[VARIANTS];
  private final InstanceGroup maws;
  private final InstanceGroup pits;
  private final List<Captive> captives = new ArrayList<>();
  private final Vector4f[] holes = new Vector4f[MOST_PITS];
  private int holeCount;
  private int count;

  Captives(LandSurface surface, WalkerModels walkers, FootShades footShades, Material material, Node node) {
    this.surface = surface;
    this.walkers = walkers;
    this.footShades = footShades;
    for (int variant = 0; variant < VARIANTS; variant++) {
      tendrils[variant] = new InstanceGroup("tendrils", TendrilModels.create(variant), material);
    }
    Arrays.setAll(holes, index -> new Vector4f());
    maws = new InstanceGroup("maws", TrapModels.createMaw(), material);
    pits = new InstanceGroup("pits", TrapModels.createPit(), material);
    for (final InstanceGroup group : getGroups()) {
      group.setShadowMode(ShadowMode.CastAndReceive);
      node.attachChild(group);
    }
  }

  private List<InstanceGroup> getGroups() {
    final List<InstanceGroup> groups = new ArrayList<>(Arrays.asList(tendrils));
    groups.add(maws);
    groups.add(pits);
    return groups;
  }

  /**
   * Whether the game has just let somebody die in the fungus. (In a swamp they die in the same way.)
   */
  private static boolean isCaught(LandScene scene, LandScene.Foot foot) {
    final LandScene.Body body = foot.body();
    final int cell = Position.MAP_CELLS * (int) foot.y() + (int) foot.x();
    return (body.kind() == ObjectKind.SWAMP_VICTIM || body.state() == ObjectState.SWAMP_DEATH)
        && Overgrowth.isFungus(scene.tiles()[cell]);
  }

  /**
   * Takes over somebody who dies in the fungus; false for everybody else. before: where it has been until now, or null.
   */
  boolean take(LandScene scene, LandScene.Foot foot, Track before, float height) {
    final LandScene.Body body = foot.body();
    if (!isCaught(scene, foot) || !walkers.isModelled(body)) {
      return false;
    }
    for (final Captive captive : captives) {
      if (captive.isInGame() && captive.getBody().id() == body.id()) {
        captive.setSeen(true);
        return true;
      }
    }
    add(body, foot.x(), foot.y(), before, height);
    return true;
  }

  /**
   * Somebody is no longer in the game. If it was about to walk through the fungus, it has died there: that takes so few
   * ticks that no picture may show it.
   */
  void takeVanished(LandScene scene, Track track, float height) {
    final LandScene.Body body = track.getBody();
    final Vector3f place = track.getPlace();
    if (body.kind() != ObjectKind.WALKER
        || !walkers.isModelled(body)
        || captives.stream().anyMatch(captive -> captive.isInGame() && captive.getBody().id() == body.id())) {
      return;
    }
    final float heading = (float) body.heading();
    for (final float ahead : new float[] {0, HALF_STEP}) {
      final float x = place.x + ahead * FastMath.sin(heading);
      final float z = place.z + ahead * FastMath.cos(heading);
      if (isInside(scene.area(), x, z) && Overgrowth.isDeadly(scene.tiles()[Position.MAP_CELLS * (int) z + (int) x])) {
        add(body, x, z, track, height).setSeen(false);
        return;
      }
    }
  }

  private Captive add(LandScene.Body body, double x, double z, Track before, float height) {
    final int cell = Position.MAP_CELLS * (int) z + (int) x;
    final List<Captive> beside = captives.stream().filter(captive -> captive.getCell() == cell).toList();
    final boolean inMouth = beside.isEmpty() ? count % 2 == 0 || !isEven(cell) : beside.get(0).isInMouth();
    final boolean sharing = !inMouth && beside.size() == 1 && beside.get(0).getAge() < SHARING;
    final Captive captive = new Captive(body, cell, inMouth, beside.size(), sharing, before, height, count++);
    captives.add(captive);
    return captive;
  }

  private boolean isEven(int cell) {
    float lowest = Float.MAX_VALUE;
    float highest = -Float.MAX_VALUE;
    for (final float[] corner : new float[][] {{0.1f, 0.1f}, {0.9f, 0.1f}, {0.1f, 0.9f}, {0.9f, 0.9f}, {0.5f, 0.5f}}) {
      final float height = getGround(cell % Position.MAP_CELLS + corner[0], cell / Position.MAP_CELLS + corner[1]);
      lowest = Math.min(lowest, height);
      highest = Math.max(highest, height);
    }
    return highest - lowest < EVEN;
  }

  private static boolean isInside(LandScene.Area area, float x, float z) {
    return x >= Math.max(0, area.left())
        && x < Math.min(Position.MAP_CELLS, area.right())
        && z >= Math.max(0, area.top())
        && z < Math.min(Position.MAP_CELLS, area.bottom());
  }

  /**
   * How much of the room of a cell the fungus needs to swallow somebody (0 to 1).
   */
  float getFeeding(int cell) {
    float feeding = 0;
    for (final Captive captive : captives) {
      if (captive.getCell() == cell) {
        feeding = Math.max(feeding, captive.getFeeding());
      }
    }
    return feeding;
  }

  /**
   * The same for a plant at this place: whether a mouth or a pit is where it stands, of whatever cell.
   */
  float getFeeding(float x, float z) {
    float feeding = 0;
    for (final Captive captive : captives) {
      final float reach = (captive.isInMouth() ? MOUTH_FOOT : PIT_FOOT) * captive.getTrapSize();
      if (FastMath.sqr(x - captive.getTrap().x) + FastMath.sqr(z - captive.getTrap().z) < reach * reach) {
        feeding = Math.max(feeding, captive.getFeeding());
      }
    }
    return feeding;
  }

  void clear() {
    captives.clear();
  }

  void update(LandScene.Area area, float seconds) {
    getGroups().forEach(InstanceGroup::clear);
    holeCount = 0;
    for (final Captive captive : captives) {
      captive.setInGame(captive.isSeen());
      captive.setSeen(false);
      if (captive.getAge() < captive.getGone() && isInside(area, captive.getTrap().x, captive.getTrap().z)) {
        show(captive);
      }
      captive.setAge(captive.getAge() + (seconds));
    }
    // (while the game stands still the dead stay in it, and must not be caught again)
    captives.removeIf(captive -> captive.getAge() > captive.getGone() + 0.5f && !captive.isInGame());
    getGroups().forEach(InstanceGroup::finish);
  }

  private void show(Captive captive) {
    final Vector3f foot =
        new Vector3f()
            .interpolateLocal(captive.getFrom(), captive.getTo(), Blend.smoothStep(0, 1.3f * CAUGHT, captive.getAge()));
    foot.y = getGround(foot.x, foot.z);
    if (captive.isInMouth()) {
      showMouth(captive, foot);
    } else {
      showPit(captive, foot);
    }
  }

  private void showMouth(Captive captive, Vector3f foot) {
    final float age = captive.getAge();
    final float height = captive.getHeight();
    final float sinceSnap = age - SNAPPED;
    final float rise = Blend.smoothStep(0.2f, MOUTH_UP, age) * (1 - Blend.smoothStep(MOUTH_LEAVES, MOUTH_GONE, age));
    final float gulp = sinceSnap < 0 ? 0 : 0.10f * FastMath.exp(-5 * sinceSnap) * FastMath.cos(13 * sinceSnap);
    final float dart =
        DART
            * FastMath.sqr(FastMath.saturate((age - PULLED_IN) / (SNAPPED - PULLED_IN)))
            * (1 - Blend.smoothStep(0.15f, 0.6f, sinceSnap));
    showTrap(maws, captive, dart, 1 - rise, 1 + gulp, getOpening(age));
    if (age >= SNAPPED) {
      return;
    }
    // (it stands bound, falls headlong into the mouth, kicks, and is pulled in at once)
    final float fallen = FastMath.sqr(FastMath.saturate((age - MOUTH_OPEN) / (FALLEN - MOUTH_OPEN)));
    final float inside = FastMath.sqr(FastMath.saturate((age - PULLED_IN) / (SNAPPED - PULLED_IN)));
    final float lift =
        height * (0.22f * fallen + 0.16f * FastMath.sin(FastMath.PI * inside) - 0.42f * FastMath.sqr(inside));
    final Vector3f place = foot.add(captive.getFalling().mult(0.98f * height * inside)).addLocal(0, lift, 0);
    final float strength = getStrength(age) * (1 - fallen) + 0.55f * fallen;
    final float lean = captive.getSide() * (FastMath.HALF_PI * fallen + 1.15f * inside) + getTearing(age, strength);
    final float turned = Blend.smoothStep(CAUGHT, MOUTH_OPEN, age);
    final float bound = Blend.smoothStep(BOUND - 0.5f, BOUND, age) * (1 - Blend.smoothStep(MOUTH_OPEN, FALLEN, age));
    showPerson(captive, place, turned, lean, strength, WalkerModels.Clip.STAND, bound);
    if (fallen < 0.5f) {
      footShades.add(foot);
    }
    final float grown = Blend.smoothStep(0, 1, age / BOUND) * (1 - Blend.smoothStep(FALLEN - 0.1f, SNAPPED, age));
    showTendrils(captive, foot, turned, lean, lift, strength, 1.12f * grown);
  }

  /**
   * It opens wide, waits, and snaps shut so hard that it springs back a little.
   */
  private static float getOpening(float age) {
    final float sinceSnap = age - SNAPPED;
    if (sinceSnap >= 0) {
      return 0.16f * FastMath.exp(-9 * sinceSnap) * FastMath.abs(FastMath.sin(17 * sinceSnap));
    }
    final float closing = FastMath.sqr(FastMath.saturate(1 + sinceSnap / SNAP_SECONDS));
    return WIDE_OPEN * Blend.smoothStep(MOUTH_UP - 0.2f, MOUTH_OPEN, age) * (1 - closing);
  }

  private void showPit(Captive captive, Vector3f foot) {
    final float age = captive.getAge();
    final float height = captive.getHeight();
    final float pulls = PULLS * FastMath.saturate((age - PULLING) / (SWALLOWED - PULLING));
    final float open = Blend.smoothStep(0.05f, PIT_OPEN, age);
    if (!captive.isSharing()) {
      final float shut = FastMath.sqr(FastMath.saturate((age - SWALLOWED) / (PIT_SHUT - SWALLOWED)));
      final float width = open * (1 - 0.80f * shut) * (1 - Blend.smoothStep(PIT_SHUT, PIT_GONE, age));
      showTrap(pits, captive, 0, 0, width, 0);
      if (width > 0 && holeCount < MOST_PITS) {
        holes[holeCount++].set(captive.getTrap().x, captive.getTrap().z, HOLE * captive.getTrapSize() * width, 0);
      }
    }
    if (age >= SWALLOWED) {
      return;
    }
    final float sunk = 0.36f * open * open + 0.80f * getStepped(pulls) / PULLS;
    final float strength = getStrength(age) + 0.5f * Blend.smoothStep(BOUND, PULLING, age);
    final float lean = getTearing(age, 0.8f * strength);
    final float turned = Blend.smoothStep(CAUGHT, BOUND, age);
    showPerson(
        captive,
        foot.add(0, -sunk * height, 0),
        turned,
        lean,
        strength,
        WalkerModels.Clip.CHEER,
        Blend.smoothStep(0.5f * PIT_OPEN, BOUND, age));
    final float grown = Blend.smoothStep(0, 1, age / BOUND) * (1 - Blend.smoothStep(SWALLOWED - 0.7f, SWALLOWED, age));
    showTendrils(captive, foot, turned, lean, -sunk * height, strength, 0.80f * grown);
  }

  /**
   * Cuts the pits out of the land.
   */
  void showHoles(Material landMaterial) {
    landMaterial.setInt("PitCount", holeCount);
    landMaterial.setParam("Pits", VarType.Vector4Array, holes);
  }

  /**
   * forward: how far it is out of its place, below: how far under the ground, both as a part of its size; width:
   * against its usual one; opening: of the upper jaw.
   */
  private void showTrap(InstanceGroup group, Captive captive, float forward, float below, float width, float opening) {
    if (below >= 1 || width <= 0) {
      return;
    }
    final float size = captive.getTrapSize();
    final Vector3f place = captive.getTrap().subtract(captive.getFalling().mult(forward * size));
    group.add(
        place.x,
        getGround(captive.getTrap().x, captive.getTrap().z) - 0.75f * below * size,
        place.z,
        captive.getTrapHeading(),
        size * width,
        size,
        0,
        0,
        1,
        1,
        1,
        0,
        0,
        0,
        opening,
        0);
  }

  /**
   * It tears at its bonds, then only trembles.
   */
  private static float getStrength(float age) {
    return Blend.smoothStep(0.5f * CAUGHT, CAUGHT, age)
        * (1 - 0.6f * Blend.smoothStep(BOUND - 0.3f, BOUND + 0.3f, age));
  }

  private static float getTearing(float age, float strength) {
    return strength * (0.16f * FastMath.sin(8.5f * age) + 0.07f * FastMath.sin(19 * age));
  }

  /**
   * Grows by 1 with each step, but in jerks.
   */
  private static float getStepped(float steps) {
    return steps - 0.9f * FastMath.sin(FastMath.TWO_PI * steps) / FastMath.TWO_PI;
  }

  private void showPerson(
      Captive captive, Vector3f place, float turned, float lean, float strength, WalkerModels.Clip next, float part) {
    walkers.addChanging(
        captive.getBody(),
        place,
        captive.getHeading(turned, strength),
        captive.getHeight(),
        new Pose(0, 0, 0, 0, lean, 0, 0),
        WalkerModels.Movement.of(WalkerModels.Clip.PANIC, captive.getAge()),
        next,
        part);
  }

  private void showTendrils(
      Captive captive, Vector3f foot, float turned, float lean, float lift, float strength, float grown) {
    if (grown <= 0) {
      return;
    }
    final float height = captive.getHeight();
    final float loose = 1 - Blend.smoothStep(CAUGHT, BOUND, captive.getAge());
    tendrils[captive.getNumber() % VARIANTS].add(
        foot.x,
        foot.y,
        foot.z,
        captive.getHeading(turned, strength),
        height * (1 + 0.16f * loose),
        height,
        lean,
        0,
        1,
        1,
        1,
        0,
        grown,
        0.012f * (0.35f + strength),
        lift / height,
        0);
  }

  private float getGround(float x, float z) {
    return Math.max(0, surface.getHeight(x, z));
  }

  private static final class Captive {

    private final LandScene.Body body;
    private final int cell;
    private final boolean inMouth;
    private final boolean sharing;
    private final int number;
    private final float height;
    private final float heading;
    private final Vector3f from;
    private final Vector3f to;
    private final Vector3f trap;
    private final float trapHeading;

    /**
     * Which way it falls (one length), how far it turns for that, and whether on its face (1) or its back (-1).
     */
    private final Vector3f falling;

    private final float turning;
    private final float side;
    private float age;

    /**
     * Whether the game still has it: later its number may belong to somebody else.
     */
    private boolean inGame = true;

    private boolean seen = true;

    /**
     * beside: how many are caught in the same cell already.
     */
    Captive(
        LandScene.Body body,
        int cell,
        boolean inMouth,
        int beside,
        boolean sharing,
        Track before,
        float height,
        int number) {
      this.body = body;
      this.cell = cell;
      this.inMouth = inMouth;
      this.sharing = sharing;
      this.number = number;
      this.height = height;
      heading = before == null ? (float) body.heading() : before.getHeading();
      trapHeading = !inMouth ? FRONT : FRONT + (beside % 2 == 0 ? PAST_CAMERA : -PAST_CAMERA);
      final float aside = sharing ? 0 : APART * ((beside + 1) / 2) * (beside % 2 == 0 ? 1 : -1);
      final Vector3f middle = new Vector3f(cell % Position.MAP_CELLS + 0.5f, 0, cell / Position.MAP_CELLS + 0.5f);
      final Vector3f mouthWay = getWay(trapHeading);
      trap =
          middle
              .add(getWay(FRONT + FastMath.HALF_PI).multLocal(aside))
              .addLocal(mouthWay.mult(inMouth ? -0.25f : 0.06f));
      to =
          inMouth
              ? trap.add(mouthWay.mult(MOUTH_REACH * getTrapSize() / MOUTH_SIZE))
              : trap.add(getWay(FRONT + FastMath.HALF_PI).multLocal(sharing ? SHARED : -0.5f * SHARED));
      falling = mouthWay.negate();
      final float forwards = getTurn(heading, trapHeading + (inMouth ? FastMath.PI : 0));
      final boolean near = !inMouth || FastMath.abs(forwards) <= FastMath.HALF_PI;
      turning = near ? forwards : getTurn(heading, trapHeading);
      side = near ? 1 : -1;
      final Vector3f last = before == null ? to : before.getPlace();
      from = FastMath.abs(last.x - to.x) + FastMath.abs(last.z - to.z) < LONGEST_PULL ? last.clone() : to;
    }

    private static Vector3f getWay(float heading) {
      return new Vector3f(FastMath.sin(heading), 0, FastMath.cos(heading));
    }

    private static float getTurn(float from, float to) {
      return FastMath.normalize(to - from, -FastMath.PI, FastMath.PI);
    }

    private float getFeeding() {
      final float gone = getGone();
      return Blend.smoothStep(0, 0.4f, age) * (1 - Blend.smoothStep(gone - 0.1f, gone + 0.7f, age));
    }

    private float getTrapSize() {
      return (inMouth ? MOUTH_SIZE : PIT_SIZE) * height / USUAL_HEIGHT;
    }

    private float getGone() {
      return inMouth ? MOUTH_GONE : PIT_GONE;
    }

    private float getHeading(float turned, float strength) {
      return heading + turned * turning + 0.35f * strength * (1 - turned) * FastMath.sin(5.3f * age + 1);
    }

    private LandScene.Body getBody() {
      return body;
    }

    private int getCell() {
      return cell;
    }

    private boolean isInMouth() {
      return inMouth;
    }

    private boolean isSharing() {
      return sharing;
    }

    private int getNumber() {
      return number;
    }

    private float getHeight() {
      return height;
    }

    private Vector3f getFrom() {
      return from;
    }

    private Vector3f getTo() {
      return to;
    }

    private Vector3f getTrap() {
      return trap;
    }

    private float getTrapHeading() {
      return trapHeading;
    }

    private Vector3f getFalling() {
      return falling;
    }

    private float getSide() {
      return side;
    }

    private float getAge() {
      return age;
    }

    private void setAge(float age) {
      this.age = age;
    }

    private boolean isInGame() {
      return inGame;
    }

    private void setInGame(boolean inGame) {
      this.inGame = inGame;
    }

    private boolean isSeen() {
      return seen;
    }

    private void setSeen(boolean seen) {
      this.seen = seen;
    }
  }
}
