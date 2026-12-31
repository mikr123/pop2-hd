package pop2.land3d;

import com.jme3.material.Material;
import com.jme3.math.FastMath;
import com.jme3.math.Vector2f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Node;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import pop2.gfx.LandScene;

/**
 * What a tidal wave tears away and carries along: pieces of houses, trees, boats. They drift behind it until they sink.
 */
final class Flotsam {

  private static final int MOST = 110;
  private static final float SINK_SECONDS = 1.6f;

  private static final List<DebrisModels> FROM_HOUSES =
      List.of(
          DebrisModels.BEAM,
          DebrisModels.ROOF,
          DebrisModels.BOAT,
          DebrisModels.TILE,
          DebrisModels.DRUM,
          DebrisModels.BEAM,
          DebrisModels.FENCE,
          DebrisModels.BOAT,
          DebrisModels.TILE,
          DebrisModels.BEAM);

  private static final List<DebrisModels> FROM_LAND =
      List.of(
          DebrisModels.TREE,
          DebrisModels.BEAM,
          DebrisModels.BOAT,
          DebrisModels.FENCE,
          DebrisModels.TREE,
          DebrisModels.STRAW,
          DebrisModels.BEAM);

  private final LandSurface surface;
  private final Map<DebrisModels, InstanceGroup> groups = new EnumMap<>(DebrisModels.class);
  private final Node node = new Node("flotsam");
  private final Deque<Item> items = new ArrayDeque<>();
  private final Chance chance = new Chance(7);
  private float time;

  Flotsam(LandSurface surface, Material material) {
    this.surface = surface;
    for (final DebrisModels model : DebrisModels.values()) {
      final InstanceGroup group = new InstanceGroup("flotsam " + model, model.create(), material);
      group.setShadowMode(ShadowMode.CastAndReceive);
      groups.put(model, group);
      node.attachChild(group);
    }
  }

  Node getNode() {
    return node;
  }

  void clear() {
    items.clear();
  }

  /**
   * The wave reaches another cell of land.
   *
   * @param speed how fast it runs (cells in a second)
   */
  void tearAway(LandScene scene, float x, float z, Vector2f speed, boolean housesNear) {
    final int count = housesNear ? 2 : chance.nextIndex(5) < 2 ? 1 : 0;
    for (int number = 0; number < count; number++) {
      final List<DebrisModels> source = housesNear ? FROM_HOUSES : FROM_LAND;
      final DebrisModels model = source.get(chance.nextIndex(source.size())).in(scene.worldType());
      if (items.size() == MOST) {
        items.removeFirst();
      }
      final Item item = new Item(model, chance.between(7, 13));
      item.getPlace().set(x + chance.between(-0.5f, 0.5f), z + chance.between(-0.5f, 0.5f));
      item.getSpeed().set(speed).multLocal(chance.between(0.45f, 1.0f));
      item.getSpeed().addLocal(chance.between(-0.15f, 0.15f), chance.between(-0.15f, 0.15f));
      item.setTurned(chance.between(0, FastMath.TWO_PI));
      item.setTurning(chance.between(-0.8f, 0.8f));
      item.setNumber(chance.between(0, 50));
      items.addLast(item);
    }
  }

  void update(LandScene.Area area, TidalWaves waves, float seconds) {
    time += seconds;
    groups.values().forEach(InstanceGroup::clear);
    items.removeIf(item -> item.getAge() > item.getLasting());
    for (final Item item : items) {
      item.setAge(item.getAge() + (seconds));
      final float ground = surface.getHeight(item.getPlace().x, item.getPlace().y);
      final boolean stranded = ground > 0.04f;
      item.getSpeed().multLocal((float) Math.exp(-(stranded ? 4 : 0.45f) * seconds));
      item.getPlace().addLocal(item.getSpeed().x * seconds, item.getSpeed().y * seconds);
      item.setTurned(item.getTurned() + (item.getTurning() * seconds * (stranded ? 0.1f : 1)));
      if (item.getPlace().x > area.left()
          && item.getPlace().x < area.right()
          && item.getPlace().y > area.top()
          && item.getPlace().y < area.bottom()) {
        final float carried = waves.getWaterHeight(item.getPlace().x, item.getPlace().y);
        final float bobbing = stranded ? 0 : 0.025f * FastMath.sin(2.3f * time + item.getNumber());
        final float left = Math.min(1, (item.getLasting() - item.getAge()) / SINK_SECONDS);
        final float height = Math.max(ground, carried) + bobbing + 0.02f - 0.35f * (1 - left);
        final float rocking = (stranded ? 0.08f : 0.16f) * FastMath.sin(1.7f * time + 3 * item.getNumber());
        final float lean = item.getModel().getFloatingLean() + rocking + 0.5f * carried;
        final float scale = item.getModel().getFloatingSize() * Math.min(1, 5 * item.getAge());
        groups
            .get(item.getModel())
            .add(
                item.getPlace().x,
                height,
                item.getPlace().y,
                item.getTurned(),
                scale,
                scale,
                lean,
                0,
                1,
                1,
                1,
                0,
                0,
                0,
                0,
                0);
      }
    }
    groups.values().forEach(InstanceGroup::finish);
  }

  private static final class Item {

    private final DebrisModels model;
    private final float lasting;

    /**
     * On the map: x and z.
     */
    private final Vector2f place = new Vector2f();

    private final Vector2f speed = new Vector2f();
    private float turned;
    private float turning;
    private float number;
    private float age;

    Item(DebrisModels model, float lasting) {
      this.model = model;
      this.lasting = lasting;
    }

    private DebrisModels getModel() {
      return model;
    }

    private float getLasting() {
      return lasting;
    }

    private Vector2f getPlace() {
      return place;
    }

    private Vector2f getSpeed() {
      return speed;
    }

    private float getTurned() {
      return turned;
    }

    private void setTurned(float turned) {
      this.turned = turned;
    }

    private float getTurning() {
      return turning;
    }

    private void setTurning(float turning) {
      this.turning = turning;
    }

    private float getNumber() {
      return number;
    }

    private void setNumber(float number) {
      this.number = number;
    }

    private float getAge() {
      return age;
    }

    private void setAge(float age) {
      this.age = age;
    }
  }
}
