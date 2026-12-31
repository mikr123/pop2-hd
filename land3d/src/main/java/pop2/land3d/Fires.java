package pop2.land3d;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState.FaceCullMode;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.texture.Texture2D;
import pop2.gfx.LandScene;

/**
 * Fire, smoke, rain and haze: soft puffs that rise, grow and vanish. A puff has no memory: where it is follows from the
 * time and its number, so a fire can be added for each picture anew.
 */
final class Fires {

  /**
   * What a puff looks like; the numbers are those of Puff.frag.
   */
  private enum Kind {

    FIRE,
    SMOKE,
    RAIN,
    HAZE,
    ASH,
    SPARK,
    STEAM,
    SPRAY,
    METEOR,
    GLOW,
    WIND,
    CREST,
    FOAM,
    FLY,
    SPORE,
    GLIMMER,
    WISP,
    MARSH_LIGHT,
    DROP,
    DUST,
    MOTE,
    BLESSING,
    BURST,
    PASSING
  }

  private static final int FLAMES = 11;
  private static final int SMOKE_PUFFS = 9;
  private static final int DUST_PUFFS = 7;
  private static final int CREEPING_VAPOUR = 10;
  private static final int RISING_VAPOUR = 6;
  private static final int FLIES = 15;
  private static final int RAIN_DROPS = 36;
  private static final float RAIN_SPEED = 6.5f;
  private static final int PLUME_PUFFS = 34;
  private static final int SPARKS = 46;
  private static final int BURST_SPARKS = 26;
  private static final float SMALLEST_DEEP = 0.5f;
  private static final int METEOR_FLAMES = 15;
  private static final int METEOR_SMOKE = 13;
  private static final int METEOR_SPARKS = 7;
  private static final int BLAST_FLAMES = 15;
  private static final int BLAST_SPARKS = 34;
  private static final float BLAST_SECONDS = 0.8f;
  private static final int BOMB_SMOKE = 5;
  private static final int EMBERS = 34;
  private static final int FIGHT_LUMPS = 34;
  private static final int FIGHT_SPARKS = 14;
  private static final int CREST_FLAMES = 16;
  private static final int CREST_SPARKS = 6;

  /**
   * height of the middle and half the width, both as a part of the height of the creature
   */
  private static final float[][] WIND_CIRCLES = {{0.46f, 0.58f}, {0.80f, 0.74f}};

  private final InstanceGroup group;

  /**
   * Tells the shadow filter how near dense flames and clouds are: it would draw the shadows on the land over them.
   */
  private final InstanceGroup depths;

  private final Node node = new Node("fires");
  private float time;

  Fires(AssetManager assets, Texture2D noise) {
    final Material material = createMaterial(assets, noise);
    SeeThrough.applyTo(material);
    material.getAdditionalRenderState().setDepthWrite(false);
    group = createGroup(material, TransparentOrder.PUFFS);
    final Material depthMaterial = createMaterial(assets, noise);
    depthMaterial.setBoolean("OnlyDepth", true);
    depthMaterial.getAdditionalRenderState().setColorWrite(false);
    depths = createGroup(depthMaterial, TransparentOrder.PUFF_DEPTHS);
    node.attachChild(group);
    node.attachChild(depths);
  }

  private static Material createMaterial(AssetManager assets, Texture2D noise) {
    final Material material = new Material(assets, "pop2/land3d/Puff.j3md");
    material.setTexture("Noise", noise);
    material.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
    return material;
  }

  private static InstanceGroup createGroup(Material material, TransparentOrder order) {
    final InstanceGroup created = new InstanceGroup("puffs", createSquare(), material);
    created.setQueueBucket(Bucket.Transparent);
    created.setShadowMode(ShadowMode.Off);
    order.applyTo(created);
    return created;
  }

  /**
   * A square from -1 to 1, to be turned to the eye by the shader.
   */
  static Mesh createSquare() {
    final Mesh mesh = new Mesh();
    mesh.setBuffer(Type.Position, 3, new float[] {-1, -1, 0, 1, -1, 0, 1, 1, 0, -1, 1, 0});
    mesh.setBuffer(Type.Index, 3, new int[] {0, 1, 2, 0, 2, 3});
    mesh.updateBound();
    return mesh;
  }

  Node getNode() {
    return node;
  }

  void begin(float seconds) {
    time += seconds;
    group.clear();
    depths.clear();
  }

  void finish() {
    group.finish();
    depths.finish();
  }

  void addFire(Vector3f place, float size, float share) {
    for (int puff = 0; puff < FLAMES; puff++) {
      final float age = getAge(1.5f, share, puff, FLAMES);
      final float number = share * 91 + puff * 7.31f;
      final float aside = size * 0.55f * (1 - 0.6f * age);
      add(
          place.x + aside * FastMath.sin(number * 5.1f),
          place.y + size * (2.6f * age - 0.15f),
          place.z + aside * FastMath.sin(number * 3.7f),
          size * (0.75f - 0.45f * age),
          age,
          number,
          1.45f,
          Kind.FIRE);
    }
  }

  /**
   * The flames of a burning helmet, given its crown and the height of the figure: narrow and pointed, with a few
   * sparks.
   */
  void addCrest(Vector3f crown, float height, float share) {
    for (int puff = 0; puff < CREST_FLAMES; puff++) {
      final float age = getAge(1.35f, share, puff, CREST_FLAMES);
      final float number = share * 91 + puff * 7.31f;
      final float aside = height * 0.052f * (1 - 0.9f * age);
      add(
          crown.x + aside * FastMath.sin(number * 5.1f),
          crown.y + height * (0.28f * age - 0.06f),
          crown.z + aside * FastMath.sin(number * 3.7f),
          height * (0.068f - 0.043f * age),
          0.15f + 0.65f * age,
          number,
          1.9f,
          Kind.CREST);
    }
    for (int spark = 0; spark < CREST_SPARKS; spark++) {
      final float age = getAge(0.6f, share, spark, CREST_SPARKS);
      final float number = share * 57 + spark * 12.9898f;
      final float aside = height * (0.05f + 0.09f * age);
      add(
          crown.x + aside * FastMath.sin(number * 3.1f + 2 * age),
          crown.y + height * (0.08f + 0.34f * age),
          crown.z + aside * FastMath.cos(number * 2.3f),
          0.011f * height,
          age,
          number,
          1.4f,
          Kind.SPARK);
    }
  }

  /**
   * The glow around a burning creature and the embers that fly off it, given its middle and half its width.
   */
  void addEmbers(Vector3f place, float size, float share) {
    add(place.x, place.y, place.z, 1.10f * size, 0.5f, share * 91, 1, Kind.GLOW);
    for (int ember = 0; ember < EMBERS; ember++) {
      final float passed = time * 0.55f + share * 13 + ember * 0.618034f;
      final float age = passed - FastMath.floor(passed);
      final float number = share * 57 + ember * 12.9898f + FastMath.floor(passed) % 1000 * 4.1414f;
      final float angle = 43.7f * FastMath.sin(number);
      final float away = size * (0.35f + 0.60f * FastMath.abs(FastMath.sin(number * 7.3f)) + 0.12f * age);
      add(
          place.x + away * FastMath.cos(angle),
          place.y + size * (0.45f * FastMath.sin(number * 3.1f) + 0.75f * age),
          place.z + away * FastMath.sin(angle),
          0.024f + 0.012f * FastMath.sin(number * 5.3f),
          age,
          number,
          1.5f,
          Kind.SPARK);
    }
  }

  /**
   * The wind that circles around a creature, given its foot and its height. Each circle has one half in front of the
   * creature and one behind it.
   */
  void addWind(Vector3f foot, float height, float share) {
    for (int circle = 0; circle < WIND_CIRCLES.length; circle++) {
      final float[] at = WIND_CIRCLES[circle];
      for (int half = 0; half < 2; half++) {
        add(
            foot.x,
            foot.y + at[0] * height,
            foot.z,
            at[1] * height,
            half,
            share * 91 + circle * 2.1f,
            0.42f,
            Kind.WIND);
      }
    }
  }

  void addSmoke(Vector3f place, float size, float share) {
    for (int puff = 0; puff < SMOKE_PUFFS; puff++) {
      final float age = getAge(0.32f, share, puff, SMOKE_PUFFS);
      final float number = share * 57 + puff * 5.13f;
      add(
          place.x + size * (0.3f * FastMath.sin(number * 4.1f) - 1.1f * age),
          place.y + size * 4.6f * age,
          place.z + size * (0.3f * FastMath.sin(number * 2.9f) + 0.5f * age),
          size * (0.45f + 1.2f * age),
          age,
          number,
          1,
          Kind.SMOKE);
    }
  }

  /**
   * Earth thrown up where the ground bursts.
   */
  void addDust(Vector3f place, float size, float share) {
    for (int puff = 0; puff < SMOKE_PUFFS; puff++) {
      final float age = getAge(1.1f, share, puff, SMOKE_PUFFS);
      final float number = share * 57 + puff * 5.13f;
      add(
          place.x + 0.22f * FastMath.sin(number * 4.1f) * (1 + age),
          place.y + 0.55f * age,
          place.z + 0.22f * FastMath.sin(number * 2.9f) * (1 + age),
          size * (0.5f + 1.1f * age),
          0.35f + 0.65f * age,
          number,
          1,
          Kind.SMOKE);
    }
  }

  /**
   * Dust that rises around something that breaks through the ground.
   */
  void addGroundDust(Vector3f place, float size, float share) {
    for (int puff = 0; puff < DUST_PUFFS; puff++) {
      final float age = getAge(0.65f, share, puff, DUST_PUFFS);
      final float number = share * 57 + puff * 5.13f;
      final float angle = number * 4.1f;
      final float away = 0.20f + 0.22f * age;
      add(
          place.x + away * FastMath.cos(angle),
          place.y + 0.04f + 0.26f * age,
          place.z + away * FastMath.sin(angle),
          size * (0.5f + 0.9f * age),
          age,
          number,
          1,
          Kind.DUST);
    }
  }

  /**
   * The cloud over a crater, given the middle of its lava.
   */
  void addPlume(Vector3f place) {
    // (the oldest puffs first: they are the farthest away)
    final float first = time * 0.11f * PLUME_PUFFS;
    for (int puff = 0; puff < PLUME_PUFFS; puff++) {
      final int born = (int) first - PLUME_PUFFS + 1 + puff;
      final float age = (first - born) / PLUME_PUFFS;
      final float number = 7.31f * (born % 997);
      final float aside = 0.20f + 0.75f * age;
      add(
          place.x + aside * FastMath.sin(number * 4.1f) + 1.5f * age * age,
          place.y + 0.35f + 6.0f * age,
          place.z + aside * FastMath.sin(number * 2.9f) - 1.3f * age * age,
          0.42f + 1.35f * age * (1.6f - 0.6f * age),
          age,
          number,
          1,
          Kind.ASH);
    }
  }

  /**
   * Glowing drops that a crater throws up.
   */
  void addSparks(Vector3f place) {
    for (int spark = 0; spark < SPARKS; spark++) {
      final float passed = time * (0.45f + 0.25f * (spark % 5) / 5f) + spark * 0.618034f;
      final float age = passed - FastMath.floor(passed);
      // (every one flies elsewhere the next time)
      final float number = spark * 12.9898f + FastMath.floor(passed) % 1000 * 4.1414f;
      final float angle = 43.7f * FastMath.sin(number);
      final float away = (0.3f + 1.7f * FastMath.abs(FastMath.sin(number * 7.3f))) * age;
      final float speed = 3.4f + 2.6f * FastMath.sin(number * 3.1f);
      add(
          place.x + away * FastMath.cos(angle),
          place.y + 0.2f + speed * age - 4.2f * age * age,
          place.z + away * FastMath.sin(angle),
          0.040f + 0.022f * FastMath.sin(number * 5.3f),
          age,
          number,
          1,
          Kind.SPARK);
    }
  }

  /**
   * What flies up where lightning strikes, given the time since its last moment there.
   */
  void addBurst(Vector3f place, float sinceStroke, float share) {
    if (sinceStroke < 0.12f) {
      add(place.x, place.y, place.z, 0.42f, 0.25f, share, 1, Kind.SPARK);
      add(place.x, place.y, place.z, 0.20f, 0, share, 1, Kind.SPARK);
    }
    for (int spark = 0; spark < BURST_SPARKS; spark++) {
      final float passed = time * 1.9f + share + spark * 0.618034f;
      final float age = passed - FastMath.floor(passed);
      // (those that would have left after the lightning do not fly)
      if (age / 1.9f < sinceStroke) {
        continue;
      }
      final float number = spark * 12.9898f + FastMath.floor(passed) % 1000 * 4.1414f;
      final float angle = 43.7f * FastMath.sin(number);
      final float away = (0.25f + 0.75f * FastMath.abs(FastMath.sin(number * 7.3f))) * age;
      final float speed = 1.5f + 0.8f * FastMath.sin(number * 3.1f);
      add(
          place.x + away * FastMath.cos(angle),
          place.y + 0.05f + speed * age - 1.7f * age * age,
          place.z + away * FastMath.sin(angle),
          0.030f + 0.014f * FastMath.sin(number * 5.3f),
          age,
          number,
          1,
          Kind.SPARK);
    }
  }

  /**
   * A burning rock that falls, with its tail. wayBack: where it comes from.
   */
  void addMeteor(Vector3f place, Vector3f wayBack, float size, float share) {
    final Vector3f back = wayBack.normalize();
    // (the farthest first: they lie behind the others)
    for (int puff = METEOR_SMOKE - 1; puff >= 0; puff--) {
      final float age = (puff + share) / METEOR_SMOKE;
      final float number = share * 57 + puff * 5.13f;
      final float far = size * (5 + 13 * age);
      final float aside = size * (0.25f + 0.8f * age);
      add(
          place.x + far * back.x + aside * FastMath.sin(4.1f * number + time),
          place.y + far * back.y,
          place.z + far * back.z + aside * FastMath.sin(2.9f * number + 1.3f * time),
          size * (1.0f + 1.5f * age),
          0.28f + 0.66f * age,
          number,
          1,
          Kind.ASH);
    }
    for (int puff = METEOR_FLAMES - 1; puff >= 0; puff--) {
      final float age = getAge(2.6f, share, puff, METEOR_FLAMES);
      final float number = share * 91 + puff * 7.31f;
      final float far = size * (0.3f + 7.5f * age);
      final float aside = size * 0.38f * (1 - age);
      add(
          place.x + far * back.x + aside * FastMath.sin(5.1f * number),
          place.y + far * back.y + aside * FastMath.sin(6.7f * number),
          place.z + far * back.z + aside * FastMath.sin(3.7f * number),
          size * (1.30f - 0.85f * age),
          0.30f + 0.62f * age,
          number,
          1.2f,
          Kind.FIRE);
    }
    for (int spark = 0; spark < METEOR_SPARKS; spark++) {
      final float age = getAge(1.7f, share, spark, METEOR_SPARKS);
      final float number = share * 77 + spark * 3.7f;
      final float far = size * (1 + 11 * age);
      final float aside = size * (0.6f + 1.6f * age);
      add(
          place.x + far * back.x + aside * FastMath.sin(5.1f * number),
          place.y + far * back.y,
          place.z + far * back.z + aside * FastMath.sin(3.7f * number),
          0.022f + 0.010f * FastMath.sin(number),
          0.7f * age,
          number,
          1,
          Kind.SPARK);
    }
    add(place.x, place.y, place.z, 1.75f * size, share, share * 91 + 2.2f * time, 1, Kind.METEOR);
  }

  /**
   * Dense smoke that a fire beneath it lights, given how much is left of it (0 to 1).
   */
  void addDarkSmoke(Vector3f place, float size, float left, float share) {
    for (int puff = 0; puff < SMOKE_PUFFS; puff++) {
      final float age = getAge(0.30f, share, puff, SMOKE_PUFFS);
      if (age > 0.25f + left) {
        continue;
      }
      final float number = share * 57 + puff * 5.13f;
      add(
          place.x + size * (0.3f * FastMath.sin(number * 4.1f) + 1.3f * age),
          place.y + size * (0.4f + 4.6f * age),
          place.z + size * (0.3f * FastMath.sin(number * 2.9f) - 1.0f * age),
          size * (0.40f + 1.0f * age),
          0.26f + 0.72f * age,
          number,
          1,
          Kind.ASH);
    }
  }

  /**
   * Where a meteor hits: once, given the time since then.
   */
  void addBlast(Vector3f place, float seconds, float size, float share) {
    if (seconds > 1.6f * BLAST_SECONDS) {
      return;
    }
    final float age = seconds / BLAST_SECONDS;
    if (age < 1) {
      final float spread = FastMath.sqrt(age);
      for (int puff = 0; puff < BLAST_FLAMES; puff++) {
        final float number = share * 91 + puff * 7.31f;
        final float angle = 2.4f * puff + share;
        // (some flames shoot up, the others roll aside)
        final float up = (float) puff / BLAST_FLAMES;
        final float away = size * (0.15f + 0.55f * (1 - up) * spread);
        add(
            place.x + away * FastMath.cos(angle),
            place.y + size * (0.05f + 1.45f * up * spread),
            place.z + away * FastMath.sin(angle),
            size * (0.27f - 0.11f * up) * (0.6f + 0.6f * spread),
            Math.min(0.98f, 0.28f + 0.72f * age),
            number,
            1.35f,
            Kind.FIRE);
      }
    }
    if (seconds < 0.22f) {
      final float left = 1 - seconds / 0.22f;
      add(place.x, place.y + 0.1f, place.z, size * (0.7f + 0.5f * left), 0.5f - 0.5f * left, share, 1, Kind.SPARK);
    }
    final float flown = age / 1.6f;
    for (int spark = 0; spark < BLAST_SPARKS; spark++) {
      final float number = spark * 12.9898f + 97 * share;
      final float angle = 43.7f * FastMath.sin(number);
      final float away = size * (0.4f + 1.5f * FastMath.abs(FastMath.sin(7.3f * number))) * flown;
      final float speed = 2.6f + 1.4f * FastMath.sin(3.1f * number);
      add(
          place.x + away * FastMath.cos(angle),
          place.y + 0.05f + size * (speed * flown - 2.9f * flown * flown),
          place.z + away * FastMath.sin(angle),
          0.036f + 0.016f * FastMath.sin(5.3f * number),
          flown,
          number,
          1,
          Kind.SPARK);
    }
  }

  /**
   * A crack in the slope of a volcano that burns and smokes.
   */
  void addVent(Vector3f place, float share) {
    add(place.x, place.y + 0.1f, place.z, 0.95f, 0.5f, share * 91, 1, Kind.GLOW);
    addFire(place, 0.21f, share);
    addFire(place.add(0.22f, 0, -0.16f), 0.14f, share + 0.37f);
    addSmoke(place.add(0, 0.25f, 0), 0.42f, share);
  }

  void addEmber(Vector3f place, float size, float age) {
    add(place.x, place.y, place.z, size, age, 0, 1, Kind.SPARK);
  }

  /**
   * A falling volcanic bomb with its tail.
   */
  void addBomb(Vector3f place, float share) {
    for (int puff = BOMB_SMOKE; puff > 0; puff--) {
      final float age = (float) puff / (BOMB_SMOKE + 1);
      final float number = share * 57 + puff * 5.13f;
      final float aside = 0.10f * age * FastMath.sin(number * 4.1f);
      add(place.x + aside, place.y + 1.25f * age, place.z - aside, 0.09f + 0.14f * age, age, number, 1, Kind.SMOKE);
    }
    add(place.x, place.y + 0.10f, place.z, 0.10f, 0.35f, share * 91, 1.4f, Kind.FIRE);
    add(place.x, place.y, place.z, 0.10f + 0.09f * share, share, share * 91 + 2.2f * time, 1, Kind.METEOR);
  }

  /**
   * Where lava reaches the sea.
   */
  void addSteam(Vector3f place, float share) {
    for (int puff = 0; puff < SMOKE_PUFFS; puff++) {
      final float age = getAge(0.45f, share, puff, SMOKE_PUFFS);
      final float number = share * 57 + puff * 5.13f;
      add(
          place.x + 0.3f * FastMath.sin(number * 4.1f),
          place.y + 1.3f * age,
          place.z + 0.3f * FastMath.sin(number * 2.9f),
          0.18f + 0.45f * age,
          age,
          number,
          1,
          Kind.STEAM);
    }
  }

  /**
   * Water thrown up, given how far the throw has come (0 to 1).
   */
  void addSpray(Vector3f place, float size, float age, float number) {
    add(
        place.x,
        place.y + size * (7.5f * age * (1 - age) + 0.2f),
        place.z,
        size * (0.55f + 0.7f * age),
        age,
        number,
        1,
        Kind.SPRAY);
  }

  /**
   * A single drop of water, given how much of its flight is over (0 to 1).
   */
  void addDrop(Vector3f place, float size, float age) {
    add(place.x, place.y, place.z, size, age, 0, 1, Kind.DROP);
  }

  /**
   * A lump of foam, given its middle.
   */
  void addFoam(Vector3f place, float size, float age, float number) {
    add(place.x, place.y, place.z, size, age, number, 1, Kind.FOAM);
  }

  /**
   * The colour of foam and drops in this world.
   */
  void setWaterColour(ColorRGBA colour) {
    group.getMaterial().setColor("Spume", colour);
  }

  void setDustColour(ColorRGBA colour) {
    group.getMaterial().setColor("Dust", colour);
  }

  /**
   * The plague: fog that creeps over the ground around a person or house, a little that rises, flies and moths.
   */
  void addPlague(Vector3f place, float radius, float height, float strength, float share) {
    for (int puff = 0; puff < CREEPING_VAPOUR; puff++) {
      final float age = getAge(0.13f, share, puff, CREEPING_VAPOUR);
      final float angle = puff * 2.4f + share * 40 + time * 0.22f;
      final float away = radius * (0.80f + 0.70f * age);
      add(
          place.x + away * FastMath.cos(angle),
          place.y + 0.05f + 0.06f * age,
          place.z + away * FastMath.sin(angle),
          strength * (0.05f + radius * (0.60f + 0.35f * age)),
          age,
          share * 31 + puff * 3.7f,
          0.46f,
          Kind.HAZE);
    }
    for (int puff = 0; puff < RISING_VAPOUR; puff++) {
      final float age = getAge(0.16f, share, puff, RISING_VAPOUR);
      final float angle = puff * 2.4f + share * 17 + 2.2f * age + time * 0.25f;
      final float away = radius * (1.05f - 0.35f * age);
      add(
          place.x + away * FastMath.cos(angle),
          place.y + 0.10f + 1.05f * height * age,
          place.z + away * FastMath.sin(angle),
          strength * (0.02f + radius * (0.30f + 0.32f * age)),
          age,
          share * 47 + puff * 5.3f,
          1.25f,
          Kind.HAZE);
    }
    for (int fly = 0; fly < FLIES; fly++) {
      final boolean moth = fly % 3 == 0;
      final float number = share * 57 + fly * 12.9898f;
      final float pace = (moth ? 0.7f : 1.8f) + (moth ? 0.3f : 1.1f) * FastMath.sin(3.1f * number);
      final float away = radius * (1.0f + 0.45f * FastMath.sin(1.3f * time + 5.1f * number));
      final float angle = pace * time + number;
      add(
          place.x + away * FastMath.cos(angle),
          place.y + height * ((moth ? 0.90f : 0.62f) + 0.35f * FastMath.sin(1.1f * time + 7.3f * number)),
          place.z + away * FastMath.sin(angle),
          moth ? 0.032f : 0.020f,
          moth ? 1 : 0,
          number,
          1,
          Kind.FLY);
    }
  }

  /**
   * Rain from the height of a cloud to the ground, only on the piece of the map that is shown.
   */
  void addRain(LandScene.Area area, Vector3f cloud, float radius, float ground, float strength, float share) {
    final float fall = cloud.y - ground;
    final int drops = (int) (RAIN_DROPS * strength);
    for (int drop = 0; drop < drops; drop++) {
      final float passed = time * RAIN_SPEED / fall + share + drop * 0.618034f;
      final float age = passed - FastMath.floor(passed);
      // (every drop falls somewhere else the next time)
      final float number = drop * 12.9898f + FastMath.floor(passed) * 4.1414f;
      final float angle = 43.7f * FastMath.sin(number);
      final float away = radius * 0.72f * FastMath.sqrt(FastMath.abs(FastMath.sin(number * 7.3f)));
      final float x = cloud.x + away * FastMath.cos(angle);
      final float z = cloud.z + away * FastMath.sin(angle);
      if (x > area.left() && x < area.right() && z > area.top() && z < area.bottom()) {
        add(x, cloud.y - fall * age, z, 0.011f, age, number, 17, Kind.RAIN);
      }
    }
  }

  /**
   * A glowing spore of the fungus. number: tells it apart, and decides its colour.
   */
  void addSpore(Vector3f place, float size, float age, float number) {
    add(place.x, place.y, place.z, size, age, number, 1, Kind.SPORE);
  }

  /**
   * The light around something that glows.
   */
  void addGlimmer(Vector3f place, float size, float strength, float number) {
    add(place.x, place.y, place.z, size, strength, number, 1, Kind.GLIMMER);
  }

  /**
   * A will-o'-the-wisp: a small pale flame in its own light. strength: how brightly it burns (0 to 1).
   */
  void addMarshLight(Vector3f place, float size, float strength, float number) {
    add(place.x, place.y, place.z, size, strength, number, 1.35f, Kind.MARSH_LIGHT);
  }

  /**
   * A point of light over the water of a baptismal font. strength: how bright it is (0 to 1).
   */
  void addMote(Vector3f place, float size, float strength, float number) {
    add(place.x, place.y, place.z, size, strength, number, 1, Kind.MOTE);
  }

  /**
   * A shaft of light that stands on the water of a baptismal font. radius: half its width.
   */
  void addBlessing(Vector3f foot, float radius, float height, float strength) {
    add(foot.x, foot.y + 0.5f * height, foot.z, radius, strength, 0, 0.5f * height / radius, Kind.BLESSING);
  }

  /**
   * The light in which a hero passes away. strength: 0 to 1.
   */
  void addPassing(Vector3f foot, float height, float strength, float share) {
    final float radius = 0.40f * height;
    add(foot.x, foot.y + 0.5f * height, foot.z, radius, strength, 91 * share, 0.5f * height / radius, Kind.PASSING);
  }

  /**
   * The cloud around two who fight: lumps of fire burst out of its white middle in all directions. strength: 0 to 1.
   */
  void addFightCloud(Vector3f middle, float strength, float share) {
    final float beat = 1 + 0.07f * FastMath.sin(31 * time + 9 * share);
    // (the oldest first: the young ones and the middle lie over them)
    final float turns = 2.3f * time + share;
    final int youngest = (int) Math.floor((turns - FastMath.floor(turns)) * FIGHT_LUMPS);
    for (int order = 1; order <= FIGHT_LUMPS; order++) {
      final int lump = Math.floorMod(-youngest - order, FIGHT_LUMPS);
      final float passed = turns + (float) lump / FIGHT_LUMPS;
      final float age = passed - FastMath.floor(passed);
      final float number = 2.4f * lump + 1.7f * (FastMath.floor(passed) % 50);
      final float up = FastMath.sin(5.3f * number);
      final float level = FastMath.sqrt(1 - up * up);
      final float away = strength * beat * (0.08f + 0.38f * FastMath.sqrt(age));
      add(
          middle.x + away * level * FastMath.cos(number),
          middle.y + away * up,
          middle.z + away * level * FastMath.sin(number),
          strength * (0.23f + 0.08f * FastMath.sin(3.1f * number)) * FastMath.sin(FastMath.PI * (0.18f + 0.70f * age)),
          age,
          number,
          1,
          Kind.BURST);
    }
    add(
        middle.x,
        middle.y,
        middle.z,
        0.30f * strength * beat,
        0,
        7 * share + FastMath.floor(8 * time) % 10,
        1,
        Kind.BURST);
    for (int spark = 0; spark < FIGHT_SPARKS; spark++) {
      final float age = getAge(1.9f, share, spark, FIGHT_SPARKS);
      final float number = spark * 12.9898f + 97 * share;
      final float angle = 43.7f * FastMath.sin(number);
      final float away = strength * (0.25f + 0.45f * age);
      add(
          middle.x + away * FastMath.cos(angle),
          middle.y + strength * (1.3f * age * FastMath.sin(7.3f * number) - 0.4f * age * age),
          middle.z + away * FastMath.sin(angle),
          0.030f,
          age,
          number,
          1,
          Kind.SPARK);
    }
  }

  /**
   * The thin smoke that rises from the fungus.
   */
  void addWisp(Vector3f place, float size, float age, float number) {
    add(place.x, place.y, place.z, size, age, number, 1.7f, Kind.WISP);
  }

  private float getAge(float perSecond, float share, int puff, int puffs) {
    final float age = time * perSecond + share * 13 + (float) puff / puffs;
    return age - FastMath.floor(age);
  }

  private void add(float x, float y, float z, float size, float age, float number, float stretch, Kind kind) {
    group.add(x, y, z, size, age, number % 100, stretch, kind.ordinal(), 0, 0, 0, 0, 0, 0, 0, 0);
    // (an old puff of a cloud is too thin, and in a small one the scattered points of its depth would be seen)
    if (kind == Kind.FIRE
        || kind == Kind.CREST
        || kind == Kind.BURST
        || kind == Kind.ASH && age < 0.75f && size >= SMALLEST_DEEP) {
      depths.add(x, y, z, size, age, number % 100, stretch, kind.ordinal(), 0, 0, 0, 0, 0, 0, 0, 0);
    }
  }
}
