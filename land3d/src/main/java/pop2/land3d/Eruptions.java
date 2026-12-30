package pop2.land3d;

import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import java.util.HashMap;
import java.util.Map;
import pop2.gfx.LandScene;
import pop2.logic.Sequence;

/**
 * What a volcano throws into the air: the cloud and the sparks above its crater, falling bombs, steam where lava
 * reaches the sea.
 */
final class Eruptions {

  /**
   * The steps of the original's animation of a falling bomb after the first, in which it waits: each is 4 long and one
   * tick. What comes after or lies elsewhere is its impact.
   */
  static final int BOMB_FALLS = Sequence.VOLCANO_BOMB + 4;

  static final int BOMB_TICKS = 24;

  /**
   * A bomb falls so far in a tick, in levels.
   */
  private static final float LEVELS_PER_TICK = 1 / 3f;

  private static final float FOLLOW_PER_SECOND = 14;

  private final LandSurface surface;
  private final VolcanicGround ground;
  private final Fires fires;
  private Map<Integer, Vector3f> places = new HashMap<>();

  Eruptions(LandSurface surface, VolcanicGround ground, Fires fires) {
    this.surface = surface;
    this.ground = ground;
    this.fires = fires;
  }

  static boolean isShown(LandScene.Body body) {
    return switch (body.kind()) {
      case LAVA, VOLCANO_BOMB, BASALT -> true;
      default -> false;
    };
  }

  void update(LandScene scene, float seconds) {
    for (final Crater crater : ground.getCraters()) {
      if (crater.open() && isIn(scene.area(), crater.middle())) {
        addCrater(crater);
      }
    }
    final Map<Integer, Vector3f> next = new HashMap<>();
    for (final LandScene.Foot foot : scene.bodies()) {
      if (isShown(foot.body()) && !Meteors.isMeteor(foot, ground)) {
        final Vector3f place = follow(foot, seconds);
        next.put(foot.body().id(), place);
        add(foot.body(), place);
      }
    }
    places = next;
  }

  private static boolean isIn(LandScene.Area area, Vector2f crater) {
    return crater.x > area.left() && crater.x < area.right() && crater.y > area.top() && crater.y < area.bottom();
  }

  /**
   * The game moves everything in steps: it follows softly.
   */
  private Vector3f follow(LandScene.Foot foot, float seconds) {
    final Vector3f target = findPlace((float) foot.x(), (float) foot.y());
    target.y += getFallHeight(foot.body());
    final Vector3f last = places.get(foot.body().id());
    if (last == null || last.distance(target) > 2) {
      return target;
    }
    return last.interpolateLocal(target, 1 - (float) Math.exp(-FOLLOW_PER_SECOND * seconds));
  }

  private Vector3f findPlace(float x, float z) {
    return new Vector3f(x, Math.max(0, surface.getHeight(x, z)), z);
  }

  private static float getFallHeight(LandScene.Body body) {
    return isFalling(body)
        ? (BOMB_TICKS - (body.sequence() - BOMB_FALLS) / 4) * LEVELS_PER_TICK * LandSurface.LEVEL_HEIGHT
        : 0;
  }

  private static boolean isFalling(LandScene.Body body) {
    return body.sequence() >= BOMB_FALLS && body.sequence() < BOMB_FALLS + 4 * BOMB_TICKS;
  }

  private void add(LandScene.Body body, Vector3f place) {
    final float share = Scatter.get(body.id());
    switch (body.kind()) {
      case VOLCANO_BOMB -> {
        if (isFalling(body)) {
          // (the game drops them on the middles of the cells)
          final float aside = 0.8f * (share * 31 % 1 - 0.5f);
          fires.addBomb(place.add(0.8f * (share - 0.5f), 0, aside), share);
        } else {
          fires.addFire(place, 0.17f, share);
          fires.addSmoke(place.add(0, 0.2f, 0), 0.17f, share);
        }
      }
      case BASALT -> fires.addSteam(place, share);
      default -> { // (the land shows the lava itself)
      }
    }
  }

  private void addCrater(Crater crater) {
    final Vector3f middle = findPlace(crater.middle().x, crater.middle().y);
    fires.addPlume(middle);
    fires.addSparks(middle);
    float share = 0;
    for (final Vector2f vent : crater.getVents()) {
      if (vent.x > 0
          && vent.y > 0
          && vent.x < LandScene.MAP_POINTS - 1
          && vent.y < LandScene.MAP_POINTS - 1
          && ground.getRock(vent.x, vent.y) > 0.9f) {
        fires.addSmoke(findPlace(vent.x, vent.y), 0.50f, share);
      }
      share += 0.17f;
    }
  }
}
