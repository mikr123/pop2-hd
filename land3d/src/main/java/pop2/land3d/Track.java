package pop2.land3d;

import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import pop2.gfx.LandScene;
import pop2.logic.ObjectState;

/**
 * What the presentation remembers of one thing from picture to picture, so that it walks and turns smoothly.
 */
final class Track {

  /**
   * Farther in one picture is no walking but another thing or place (cells).
   */
  private static final float LONGEST_STEP = 1.5f;

  /**
   * The way of two steps of a person (cells).
   */
  private static final float STRIDE = 0.95f;

  private static final float TURN_PER_SECOND = 9;

  /**
   * The game moves in ticks: so long after the last one a figure still counts as moving.
   */
  private static final float REST_SECONDS = 0.35f;

  /**
   * As long as one step of an animation may last, and what it is taken for as long as it is not known (seconds).
   */
  private static final float LONGEST_ANIMATION_STEP = 0.6f;

  private static final float FIRST_STEP_SECONDS = 0.1f;

  /**
   * The bytes of a step of the original's animations.
   */
  private static final int BYTES_PER_STEP = 4;

  private static final float SLOWEST_WALK = 0.02f;

  /**
   * Turns 0 to 1: tells things of the same kind apart.
   */
  private final float share;

  private final Vector3f place = new Vector3f();
  private LandScene.Body body;
  private ObjectState state;
  private float stateSeconds;
  private float heading;
  private float phase;
  private float pace;
  private float restSeconds;
  private int sequence;
  private float stillSeconds;
  private int sequenceBefore;
  private float sinceStep;
  private float stepSeconds = FIRST_STEP_SECONDS;
  private boolean seen;
  private TreeSpecies tree;
  private float treeSize;

  Track(LandScene.Body body, Vector3f firstPlace) {
    this.body = body;
    share = Scatter.get(body.id());
    phase = share * FastMath.TWO_PI;
    heading = (float) body.heading();
    state = body.state();
    sequence = body.sequence();
    sequenceBefore = sequence;
    restSeconds = REST_SECONDS;
    place.set(firstPlace);
  }

  void update(LandScene.Body body, Vector3f newPlace, float seconds) {
    this.body = body;
    seen = true;
    final float way = FastMath.sqrt(FastMath.sqr(newPlace.x - place.x) + FastMath.sqr(newPlace.z - place.z));
    place.set(newPlace);
    if (way < LONGEST_STEP) {
      phase += way * FastMath.TWO_PI / STRIDE;
    }
    restSeconds = way > SLOWEST_WALK * seconds && way < LONGEST_STEP ? 0 : restSeconds + seconds;
    final float wanted = restSeconds < REST_SECONDS ? 1 : 0;
    pace += (wanted - pace) * Math.min(1, 8 * seconds);
    final float turn = FastMath.normalize((float) body.heading() - heading, -FastMath.PI, FastMath.PI);
    heading += FastMath.clamp(turn, -TURN_PER_SECOND * seconds, TURN_PER_SECOND * seconds);
    sinceStep += seconds;
    if (body.sequence() != sequence) {
      if (body.sequence() - sequence == BYTES_PER_STEP) {
        stepSeconds = Math.min(sinceStep, LONGEST_ANIMATION_STEP);
        sequenceBefore = sequence;
      } else {
        sequenceBefore = body.sequence();
      }
      sinceStep = 0;
    }
    stillSeconds = body.sequence() == sequence ? stillSeconds + seconds : 0;
    sequence = body.sequence();
    if (body.state() != state) {
      state = body.state();
      stateSeconds = 0;
    }
    stateSeconds += stillSeconds < REST_SECONDS ? seconds : 0;
  }

  boolean isSeen() {
    return seen;
  }

  /**
   * Whether it was there since the last call.
   */
  boolean takeSeen() {
    final boolean was = seen;
    seen = false;
    return was;
  }

  /**
   * As it was last seen.
   */
  LandScene.Body getBody() {
    return body;
  }

  float getShare() {
    return share;
  }

  /**
   * What tree it is: the game no longer tells once it burns.
   */
  TreeSpecies getTree() {
    return tree;
  }

  float getTreeSize() {
    return treeSize;
  }

  void setTree(TreeSpecies newTree, float size) {
    tree = newTree;
    treeSize = size;
  }

  /**
   * Where it was last seen.
   */
  Vector3f getPlace() {
    return place;
  }

  float getHeading() {
    return heading;
  }

  float getPhase() {
    return phase;
  }

  /**
   * How far it has walked (cells), from a start that tells people apart.
   */
  float getWay() {
    return phase * STRIDE / FastMath.TWO_PI;
  }

  /**
   * 1 while it walks, 0 when it stands.
   */
  float getPace() {
    return pace;
  }

  /**
   * How many steps of its animation it is past the given one, evenly between the ticks of the game (one step behind).
   */
  float getStep(int firstSequence) {
    final float part = Math.min(1, sinceStep / stepSeconds);
    return (sequenceBefore + (sequence - sequenceBefore) * part - firstSequence) / BYTES_PER_STEP;
  }

  /**
   * How long the game has been showing it in its state; stops with the game.
   */
  float getStateSeconds() {
    return stateSeconds;
  }
}
