package pop2.land3d;

import com.jme3.math.FastMath;
import pop2.gfx.LandScene;

/**
 * How a person holds itself: the angles of its limbs, as Pose.glsllib takes them.
 *
 * @param swing how far the left leg is in front (the right one behind)
 * @param change how fast that grows; the leg that moves forward bends its knee
 * @param leftArm forwards and up, PI: straight up
 * @param lean how far the whole body leans over forwards
 * @param sunk how deep it is in the ground or water (lengths)
 * @param charred 0 to 1
 */
record Pose(float swing, float change, float leftArm, float rightArm, float lean, float sunk, float charred) {

  private static final float FALL_SECONDS = 0.5f;

  /**
   * How deep somebody stands in the water of a baptismal font (as a part of his height).
   */
  private static final float IN_FONT = 0.22f;

  /**
   * From here on a walker walks and does not stand a little as well.
   */
  private static final float FULL_PACE = 0.97f;

  static Pose of(LandScene.Body body, Track track) {
    final float time = track.getStateSeconds() + 7 * track.getShare();
    return switch (body.kind()) {
      case DROWNING_PERSON, SWAMP_VICTIM, CRACK_VICTIM -> sink(track, time);
      case CORPSE -> fall(track);
      case WHIRLED_PERSON -> tumble(time);
      case CONVERTED -> bathe(track, time);
      default ->
          switch (body.state()) {
            case STRUCK -> fight(time);
            case STARVED, PLAGUE_DEATH -> fall(track);
            case CHARRED -> new Pose(0.15f, 0, 0.5f, 0.5f, 0, 0, 1);
            case DROWNING, WHIRLPOOL_DEATH, SWAMP_DEATH, CRACK_DEATH -> sink(track, time);
            case WHIRLED, DROPPED, BOUNCED -> tumble(time);
            case BURNING, LAVA -> panic(track, time);
            case AT_MAGNET -> cheer(time, 0);
            default -> walk(track, time);
          };
    };
  }

  /**
   * The movement of a walker with a skeleton; leaning, sinking and charring it has in common with the others.
   */
  static WalkerModels.Movement getMovement(LandScene.Body body, Track track) {
    final float time = track.getStateSeconds() + 7 * track.getShare();
    return switch (body.kind()) {
      case DROWNING_PERSON, SWAMP_VICTIM, CRACK_VICTIM, WHIRLED_PERSON ->
          WalkerModels.Movement.of(WalkerModels.Clip.PANIC, time);
      case CORPSE -> WalkerModels.Movement.of(WalkerModels.Clip.FALL, track.getStateSeconds());
      case CONVERTED -> WalkerModels.Movement.of(WalkerModels.Clip.CHEER, time);
      default ->
          switch (body.state()) {
            case STRUCK -> WalkerModels.Movement.of(WalkerModels.Clip.FIGHT, time);
            case STARVED, PLAGUE_DEATH -> WalkerModels.Movement.of(WalkerModels.Clip.FALL, track.getStateSeconds());
            case CHARRED -> WalkerModels.Movement.of(WalkerModels.Clip.STAND, 0);
            case DROWNING, WHIRLPOOL_DEATH, SWAMP_DEATH, CRACK_DEATH, WHIRLED, DROPPED, BOUNCED, BURNING, LAVA ->
                WalkerModels.Movement.of(WalkerModels.Clip.PANIC, time);
            case AT_MAGNET -> WalkerModels.Movement.of(WalkerModels.Clip.CHEER, time);
            default ->
                new WalkerModels.Movement(
                    WalkerModels.Clip.STAND, time, track.getWay(), track.getPace() > FULL_PACE ? 1 : track.getPace());
          };
    };
  }

  private static Pose walk(Track track, float time) {
    final float swing = FastMath.sin(track.getPhase()) * track.getPace();
    final float change = FastMath.cos(track.getPhase()) * track.getPace();
    final float breath = 0.05f * FastMath.sin(2 * time) * (1 - track.getPace());
    final float arms = 0.65f * swing;
    return new Pose(0.62f * swing, change, breath - arms, breath + arms, 0.09f * track.getPace(), 0, 0);
  }

  private static Pose fight(float time) {
    final float strike = FastMath.sin(9 * time);
    return new Pose(0.42f, 0.2f, 1.1f - 0.25f * strike, 1.35f + 1.15f * strike, 0.12f + 0.10f * strike, 0, 0);
  }

  static Pose cheer(float time, float lean) {
    final float wave = 0.25f * FastMath.sin(6 * time);
    return new Pose(0, 0, 2.7f + wave, 2.7f - wave, lean, 0, 0);
  }

  private static Pose bathe(Track track, float time) {
    final float wave = 0.15f * FastMath.sin(4 * time);
    return new Pose(0, 0, 2.5f + wave, 2.5f - wave, 0, IN_FONT * Math.min(1, 4 * track.getStateSeconds()), 0);
  }

  private static Pose panic(Track track, float time) {
    final float swing = FastMath.sin(track.getPhase() + 6 * time);
    return new Pose(0.6f * swing, 0.8f, 2.6f + 0.4f * swing, 2.6f - 0.4f * swing, 0.15f, 0, 0.55f);
  }

  /**
   * Thrown through the air with waving arms and legs.
   */
  static Pose fly(float time, float lean) {
    final float swing = FastMath.sin(9 * time);
    return new Pose(0.5f * swing, 0.6f, 2.2f + 0.4f * swing, 2.2f - 0.4f * swing, lean, 0, 0);
  }

  private static Pose tumble(float time) {
    return new Pose(0.6f * FastMath.sin(5 * time), 0.4f, 2.2f, 1.6f, 7 * time, 0, 0);
  }

  private static Pose fall(Track track) {
    final float part = Math.min(1, track.getStateSeconds() / FALL_SECONDS);
    return new Pose(0.12f, 0, 0.9f * part, 2.2f * part, -FastMath.HALF_PI * part * part, -0.07f * part, 0);
  }

  private static Pose sink(Track track, float time) {
    final float wave = 0.5f * FastMath.sin(7 * time);
    final float deep = Math.min(0.9f, 0.45f + 0.15f * track.getStateSeconds());
    return new Pose(0, 0, 2.6f + wave, 2.6f - wave, 0.1f * wave, deep, 0);
  }
}
