package pop2.land3d;

import com.jme3.asset.AssetManager;
import com.jme3.bounding.BoundingBox;
import com.jme3.material.Material;
import com.jme3.material.RenderState.FaceCullMode;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.VertexBuffer.Type;
import com.jme3.texture.Image;
import com.jme3.texture.Texture2D;
import com.jme3.texture.image.ColorSpace;
import com.jme3.util.BufferUtils;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import pop2.logic.Position;

/**
 * The sand that runs down where the land moves: grains that hop off the ground and roll down the slope, and a little
 * dust above them. Grains that reach the water are gone.
 */
final class SandGrains {

  private static final int MOST_GRAINS = 16000;
  private static final int POINTS_PER_GRAIN = 4;
  private static final int NUMBERS_PER_COLOUR = 4;
  private static final int NUMBERS_PER_PLACE = 3;

  private static final float GRAINS_PER_SECOND = 1500;
  private static final float DUST_PER_SECOND = 45;

  private static final float SPREAD = 0.95f;
  private static final float GRAVITY = 5;
  private static final float ROLL = 7;
  private static final float FRICTION = 2.2f;
  private static final float SLOPE_STEP = 0.08f;

  /**
   * A rolling grain is drawn as long as its way in this time.
   */
  private static final float STREAK_SECONDS = 0.045f;

  private static final float LONGEST_STREAK = 0.11f;

  /**
   * The part of the light on flat ground that comes from the sky, not from the sun.
   */
  private static final float SKY_SHARE = 0.3f;

  private static final int SPOT_SIZE = 32;

  private final LandSurface surface;
  private final VolcanicGround volcanic;
  private final Vector3f toSun;
  private final Chance chance = new Chance();
  private final List<Grain> grains = new ArrayList<>();
  private final Deque<Grain> free = new ArrayDeque<>();
  private final FloatBuffer places = BufferUtils.createFloatBuffer(NUMBERS_PER_PLACE * POINTS_PER_GRAIN * MOST_GRAINS);
  private final FloatBuffer colours =
      BufferUtils.createFloatBuffer(NUMBERS_PER_COLOUR * POINTS_PER_GRAIN * MOST_GRAINS);
  private final Mesh mesh = new Mesh();
  private final Geometry geometry = new Geometry("sand", mesh);

  /**
   * Whether the mesh still holds grains.
   */
  private boolean shown = true;

  private ColorRGBA colour = ColorRGBA.White;

  SandGrains(LandSurface surface, VolcanicGround volcanic, Vector3f toSun, AssetManager assets) {
    this.surface = surface;
    this.volcanic = volcanic;
    this.toSun = toSun;
    mesh.setBuffer(Type.Position, NUMBERS_PER_PLACE, places);
    mesh.setBuffer(Type.Color, NUMBERS_PER_COLOUR, colours);
    mesh.setBuffer(Type.TexCoord, 2, createSpotCorners());
    mesh.setBuffer(Type.Index, 3, createTriangles());
    mesh.getBuffer(Type.Position).setUsage(VertexBuffer.Usage.Stream);
    mesh.getBuffer(Type.Color).setUsage(VertexBuffer.Usage.Stream);
    mesh.setBound(new BoundingBox(Vector3f.ZERO, new Vector3f(Position.MAP_CELLS, 9, Position.MAP_CELLS)));
    final Material material = new Material(assets, "Common/MatDefs/Misc/Unshaded.j3md");
    material.setTexture("ColorMap", createSpot());
    material.setBoolean("VertexColor", true);
    SeeThrough.applyTo(material);
    material.getAdditionalRenderState().setDepthWrite(false);
    material.getAdditionalRenderState().setFaceCullMode(FaceCullMode.Off);
    geometry.setMaterial(material);
    geometry.setQueueBucket(Bucket.Transparent);
    geometry.setShadowMode(ShadowMode.Off);
    TransparentOrder.SAND.applyTo(geometry);
  }

  void setColour(ColorRGBA newColour) {
    colour = newColour;
  }

  Geometry getGeometry() {
    return geometry;
  }

  void clear() {
    grains.clear();
  }

  /**
   * moving: where sand may run now, or null.
   */
  void update(float seconds, CornerArea moving, Camera camera) {
    if (moving != null) {
      for (int y = moving.top(); y <= moving.bottom(); y++) {
        for (int x = moving.left(); x <= moving.right(); x++) {
          if (surface.isPouring(x, y)) {
            loosen(x, y, seconds);
          }
        }
      }
    }
    // (each grain by itself; thousands of them where a mountain rises)
    grains.parallelStream().forEach(grain -> move(grain, seconds));
    for (int index = grains.size() - 1; index >= 0; index--) {
      final Grain grain = grains.get(index);
      if (grain.getAge() >= grain.getLife() || grain.getPlace().y < 0) {
        final Grain last = grains.removeLast();
        if (index < grains.size()) {
          grains.set(index, last);
        }
        free.push(grain);
      }
    }
    fillMesh(camera);
  }

  private void move(Grain grain, float seconds) {
    grain.setAge(grain.getAge() + (seconds));
    if (grain.isDust()) {
      grain
          .getPlace()
          .addLocal(grain.getSpeed().x * seconds, grain.getSpeed().y * seconds, grain.getSpeed().z * seconds);
    } else {
      roll(grain, seconds);
    }
  }

  private void loosen(int cornerX, int cornerZ, float seconds) {
    for (int count = chooseCount(GRAINS_PER_SECOND * seconds); count > 0; count--) {
      add(cornerX, cornerZ, false);
    }
    for (int count = chooseCount(DUST_PER_SECOND * seconds); count > 0; count--) {
      add(cornerX, cornerZ, true);
    }
  }

  /**
   * A whole number that is `expected` on average.
   */
  private int chooseCount(float expected) {
    return (int) (expected + chance.nextShare());
  }

  private void add(int cornerX, int cornerZ, boolean dust) {
    final float x = cornerX + chance.between(-SPREAD, SPREAD);
    final float z = cornerZ + chance.between(-SPREAD, SPREAD);
    if (grains.size() == MOST_GRAINS || x < 0 || z < 0 || x > Position.MAP_CELLS || z > Position.MAP_CELLS) {
      return;
    }
    final float ground = surface.getHeight(x, z);
    if (ground < 0) {
      return;
    }
    final Grain grain = free.isEmpty() ? new Grain() : free.pop();
    grain.setDust(dust);
    grain.setAge(0);
    grain.setLight(1);
    grain.getPlace().set(x, ground, z);
    if (dust) {
      grain.setLife(chance.between(0.9f, 2.2f));
      grain.setSize(chance.between(0.16f, 0.42f));
      grain.getSpeed().set(chance.between(0.05f, 0.35f), chance.between(0.06f, 0.24f), chance.between(-0.25f, 0));
      grain.setBrightness(chance.between(0.8f, 1));
    } else {
      grain.setLife(chance.between(0.4f, 1.2f));
      grain.setSize(chance.between(0.005f, 0.013f));
      grain.getSpeed().set(chance.between(-0.2f, 0.2f), chance.between(0, 0.45f), chance.between(-0.2f, 0.2f));
      grain.setBrightness(chance.between(0.4f, 1.15f));
    }
    // (on a volcano it is ash that runs)
    grain.setBrightness(grain.getBrightness() * (1 - 0.85f * volcanic.getRock(x, z)));
    grains.add(grain);
  }

  private void roll(Grain grain, float seconds) {
    final Vector3f place = grain.getPlace();
    final Vector3f speed = grain.getSpeed();
    final float ground = surface.getHeight(place.x, place.z);
    if (place.y <= ground + grain.getSize()) {
      final float fallX =
          surface.getHeight(place.x - SLOPE_STEP, place.z) - surface.getHeight(place.x + SLOPE_STEP, place.z);
      final float fallZ =
          surface.getHeight(place.x, place.z - SLOPE_STEP) - surface.getHeight(place.x, place.z + SLOPE_STEP);
      final float slowing = Math.max(0, 1 - FRICTION * seconds);
      final float slopeX = fallX / (2 * SLOPE_STEP);
      final float slopeZ = fallZ / (2 * SLOPE_STEP);
      grain.setLight(getLight(slopeX, slopeZ));
      speed.x = speed.x * slowing + ROLL * slopeX * seconds;
      speed.z = speed.z * slowing + ROLL * slopeZ * seconds;
    }
    speed.y -= GRAVITY * seconds;
    place.addLocal(speed.x * seconds, speed.y * seconds, speed.z * seconds);
    final float newGround = surface.getHeight(place.x, place.z) + grain.getSize() / 2;
    if (place.y < newGround) {
      place.y = newGround;
      speed.y = 0;
    }
  }

  /**
   * How bright the ground of this slope is, 1 when it is flat.
   */
  private float getLight(float slopeX, float slopeZ) {
    final float towardsSun = toSun.x * slopeX + toSun.y + toSun.z * slopeZ;
    final float direct = Math.max(0, towardsSun) / FastMath.sqrt(slopeX * slopeX + 1 + slopeZ * slopeZ) / toSun.y;
    return SKY_SHARE + (1 - SKY_SHARE) * direct;
  }

  private void fillMesh(Camera camera) {
    if (grains.isEmpty() && !shown) {
      return;
    }
    shown = !grains.isEmpty();
    places.clear();
    colours.clear();
    final Vector3f left = camera.getLeft();
    final Vector3f up = camera.getUp();
    final Vector3f along = new Vector3f();
    final Vector3f across = new Vector3f();
    for (final Grain grain : grains) {
      final float part = grain.getAge() / grain.getLife();
      final float brightness = grain.getBrightness() * grain.getLight();
      final float size = grain.isDust() ? grain.getSize() * (1 + 1.5f * part) : grain.getSize();
      final float alpha = grain.isDust() ? 0.13f * (1 - part) * Math.min(1, 5 * part) : Math.min(1, 4 * (1 - part));
      if (grain.isDust()) {
        along.set(up).multLocal(size);
        across.set(left).multLocal(size);
      } else {
        final float speed = Math.max(grain.getSpeed().length(), Float.MIN_NORMAL);
        along.set(grain.getSpeed()).multLocal(FastMath.clamp(speed * STREAK_SECONDS, size, LONGEST_STREAK) / speed);
        across.set(grain.getSpeed()).crossLocal(camera.getDirection()).normalizeLocal().multLocal(size);
      }
      putPlace(grain.getPlace(), across, along, 1, 1);
      putPlace(grain.getPlace(), across, along, -1, 1);
      putPlace(grain.getPlace(), across, along, -1, -1);
      putPlace(grain.getPlace(), across, along, 1, -1);
      for (int point = 0; point < POINTS_PER_GRAIN; point++) {
        colours.put(colour.r * brightness).put(colour.g * brightness).put(colour.b * brightness).put(alpha);
      }
    }
    // (the unused rest: triangles without a size)
    while (places.hasRemaining()) {
      places.put(0);
    }
    places.flip();
    colours.rewind();
    mesh.getBuffer(Type.Position).updateData(places);
    mesh.getBuffer(Type.Color).updateData(colours);
  }

  private void putPlace(Vector3f middle, Vector3f across, Vector3f along, int toSide, int toFront) {
    places
        .put(middle.x + across.x * toSide + along.x * toFront)
        .put(middle.y + across.y * toSide + along.y * toFront)
        .put(middle.z + across.z * toSide + along.z * toFront);
  }

  private static FloatBuffer createSpotCorners() {
    final FloatBuffer corners = BufferUtils.createFloatBuffer(2 * POINTS_PER_GRAIN * MOST_GRAINS);
    for (int grain = 0; grain < MOST_GRAINS; grain++) {
      corners.put(0).put(1).put(1).put(1).put(1).put(0).put(0).put(0);
    }
    corners.flip();
    return corners;
  }

  private static IntBuffer createTriangles() {
    final IntBuffer triangles = BufferUtils.createIntBuffer(6 * MOST_GRAINS);
    for (int point = 0; point < POINTS_PER_GRAIN * MOST_GRAINS; point += POINTS_PER_GRAIN) {
      triangles.put(point).put(point + 2).put(point + 1);
      triangles.put(point).put(point + 3).put(point + 2);
    }
    triangles.flip();
    return triangles;
  }

  /**
   * A round white spot with a soft edge.
   */
  private static Texture2D createSpot() {
    final ByteBuffer points = BufferUtils.createByteBuffer(4 * SPOT_SIZE * SPOT_SIZE);
    for (int y = 0; y < SPOT_SIZE; y++) {
      for (int x = 0; x < SPOT_SIZE; x++) {
        final double distance = Math.hypot(x + 0.5 - SPOT_SIZE / 2.0, y + 0.5 - SPOT_SIZE / 2.0) / (SPOT_SIZE / 2.0);
        final byte white = (byte) 255;
        points.put(white).put(white).put(white).put((byte) (255 * Math.pow(Math.max(0, 1 - distance), 1.4)));
      }
    }
    points.flip();
    return new Texture2D(new Image(Image.Format.RGBA8, SPOT_SIZE, SPOT_SIZE, points, ColorSpace.Linear));
  }

  private static final class Grain {

    private final Vector3f place = new Vector3f();
    private final Vector3f speed = new Vector3f();
    private boolean dust;
    private float age;
    private float life;
    private float size;
    private float brightness;
    private float light;

    private Vector3f getPlace() {
      return place;
    }

    private Vector3f getSpeed() {
      return speed;
    }

    private boolean isDust() {
      return dust;
    }

    private void setDust(boolean dust) {
      this.dust = dust;
    }

    private float getAge() {
      return age;
    }

    private void setAge(float age) {
      this.age = age;
    }

    private float getLife() {
      return life;
    }

    private void setLife(float life) {
      this.life = life;
    }

    private float getSize() {
      return size;
    }

    private void setSize(float size) {
      this.size = size;
    }

    private float getBrightness() {
      return brightness;
    }

    private void setBrightness(float brightness) {
      this.brightness = brightness;
    }

    private float getLight() {
      return light;
    }

    private void setLight(float light) {
      this.light = light;
    }
  }
}
