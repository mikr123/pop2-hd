package pop2.land3d;

import com.jme3.app.SimpleApplication;
import com.jme3.app.state.AppState;
import com.jme3.light.DirectionalLight;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.math.Vector4f;
import com.jme3.post.FilterPostProcessor;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.TextureUnitException;
import com.jme3.renderer.queue.RenderQueue.Bucket;
import com.jme3.shadow.DirectionalLightShadowFilter;
import com.jme3.shadow.EdgeFilteringMode;
import com.jme3.texture.FrameBuffer;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import pop2.gfx.GameData;
import pop2.gfx.LandScene;

/**
 * The engine's side: draws one scene after the other into a picture in memory, and rests when there is none.
 */
final class SceneRenderer extends SimpleApplication {

  private static final Vector3f SUN_DIRECTION = new Vector3f(0.75f, -0.42f, -0.35f).normalizeLocal();

  /**
   * From this many points on the picture is drawn with less effort to keep up with the window.
   */
  private static final int LARGE_PICTURE = 1_100_000;

  /**
   * (With a coarser one the shadows of people vanish.)
   */
  private static final int SHADOW_MAP = 4096;

  private static final float SHADOW_STRENGTH = 0.55f;

  /**
   * Samples per point, for smooth edges.
   */
  private static final int MANY_SAMPLES = 4;

  private static final int FEW_SAMPLES = 2;
  private static final int BYTES_PER_PIXEL = 4;

  /**
   * After a rest (another screen was shown) the land goes on moving as if only this time had passed.
   */
  private static final float LONGEST_STEP_SECONDS = 0.1f;

  private final SceneExchange exchange;
  private final DirectionalLight sun = new DirectionalLight(SUN_DIRECTION);
  private SceneJob job;
  private GameData gameData;
  private int mapNumber;
  private int[] heights;
  private boolean[] reefs;
  private LandSurface surface;
  private LandMesh landMesh;
  private boolean coarse;
  private CutWalls walls;
  private Figures figures;
  private SandGrains grains;
  private Fires fires;
  private Population population;
  private Plants plants;
  private Overgrowth overgrowth;
  private Faults faults;
  private final Roads roads = new Roads();
  private Marshes marshes;
  private Fonts fonts;
  private WalkerModels walkers;
  private HouseModels houses;
  private Rocks rocks;
  private Weather weather;
  private final CellTexture cells = new CellTexture();
  private final Paths paths = new Paths();
  private final VolcanicGround volcanic = new VolcanicGround();
  private BasaltColumns basalt;
  private Eruptions eruptions;
  private FireBeams fireBeams;
  private ScorchedGround scorched;
  private FireColumns fireColumns;
  private FireBursts fireBursts;
  private Meteors meteors;
  private Whirlwinds whirlwinds;
  private Whirlpools whirlpools;
  private TidalWaves tidalWaves;
  private PapalMagnets papalMagnets;
  private Winds winds;
  private Material landMaterial;
  private Material seaMaterial;
  private Material faultMaterial;
  private Material modelMaterial;
  private Material plantMaterial;
  private Texture2D noise;
  private FilterPostProcessor filters;
  private FrameBuffer output;

  SceneRenderer(SceneExchange exchange) {
    super(new AppState[0]);
    this.exchange = exchange;
  }

  @Override
  public void simpleInitApp() {
    guiViewPort.setEnabled(false);
    viewPort.setBackgroundColor(ColorRGBA.BlackNoAlpha);
    viewPort.getQueue().setGeometryComparator(Bucket.Opaque, new ModelsFirst());
    viewPort.getQueue().setGeometryComparator(Bucket.Transparent, new TransparentOrder.Comparator());
    noise = NoiseTexture.create();
    landMaterial = createGroundMaterial("pop2/land3d/Land.j3md");
    landMaterial.setTexture("PathPlans", Paths.createPlans());
    landMaterial.setTexture("Roads", roads.getTexture());
    seaMaterial = createGroundMaterial("pop2/land3d/Sea.j3md");
    faultMaterial = new Material(assetManager, "pop2/land3d/Fault.j3md");
    faultMaterial.setTexture("Noise", noise);
    faultMaterial.setTexture("Volcanic", volcanic.getTexture());
    modelMaterial = createModelMaterial(false);
    plantMaterial = createModelMaterial(true);
    SeeThrough.applyTo(seaMaterial);
    seaMaterial.getAdditionalRenderState().setDepthWrite(false);
    rootNode.addLight(sun);
  }

  private Material createGroundMaterial(String definition) {
    final Material material = new Material(assetManager, definition);
    material.setTexture("Noise", noise);
    material.setTexture("Cells", cells.getTexture());
    material.setTexture("Volcanic", volcanic.getTexture());
    material.setVector3("ToSun", SUN_DIRECTION.negate());
    material.setFloat("LevelHeight", LandSurface.LEVEL_HEIGHT);
    return material;
  }

  private Material createModelMaterial(boolean bends) {
    final Material material = Population.createMaterial(assetManager, bends);
    material.setTexture("Noise", noise);
    material.setVector3("ToSun", SUN_DIRECTION.negate());
    return material;
  }

  private static boolean isLarge(Frame frame) {
    return frame.width() * frame.height() > LARGE_PICTURE;
  }

  /**
   * How much a frame has to be enlarged to count as large.
   */
  static double findLargeScale(Frame frame) {
    return 1.05 * Math.sqrt((double) LARGE_PICTURE / (frame.width() * frame.height()));
  }

  private FilterPostProcessor createFilters(Frame frame) {
    final boolean large = isLarge(frame);
    final DirectionalLightShadowFilter shadow = new DirectionalLightShadowFilter(assetManager, SHADOW_MAP, 1);
    shadow.setLight(sun);
    shadow.setShadowIntensity(SHADOW_STRENGTH);
    shadow.setEdgeFilteringMode(EdgeFilteringMode.PCFPOISSON);
    final FilterPostProcessor created = new FilterPostProcessor(assetManager);
    created.setNumSamples(large ? FEW_SAMPLES : MANY_SAMPLES);
    // (the usual format has no alpha)
    created.setFrameBufferFormat(Image.Format.RGBA16F);
    created.addFilter(shadow);
    created.addFilter(new ScreenColours());
    return created;
  }

  @Override
  public void simpleUpdate(float secondsPerFrame) {
    job = exchange.take();
    if (job == null) {
      stop();
      return;
    }
    final float seconds = Math.min(secondsPerFrame, LONGEST_STEP_SECONDS);
    setSize(job.frame());
    load(job.figures());
    load(job.blocks());
    final LandScene scene = job.scene();
    SceneCamera.place(cam, scene, job.frame());
    final boolean anotherMap = followLand(scene);
    final boolean otherMap = followLook(scene) || anotherMap;
    if (coarse != isLarge(job.frame())) {
      coarse = !coarse;
      landMesh.setCoarse(coarse);
    }
    if (scene.gameData() != gameData) {
      gameData = scene.gameData();
      showWorldType(scene);
    }
    final byte[] pathCells = paths.findCells(scene, houses);
    cells.update(scene, pathCells);
    final LandScene.Area area = scene.area();
    // (the whole map also shows its sides, which lie outside the cells)
    final Vector4f limits =
        area.isWholeMap()
            ? new Vector4f(-99, -99, 999, 999)
            : new Vector4f(area.left(), area.top(), area.right(), area.bottom());
    for (final Material material : new Material[] {landMaterial, seaMaterial}) {
      material.setTexture("Blocks", job.blocks().getTexture());
      material.setVector4("Area", limits);
    }
    tidalWaves.getMaterial().setVector4("Area", limits);
    faultMaterial.setVector4("Area", limits);
    basalt.getMaterial().setVector4("Area", limits);
    final CornerArea visible = new CornerArea(area.left(), area.top(), area.right(), area.bottom());
    final CornerArea changed = surface.update(seconds);
    if (changed != null) {
      landMesh.markChanged(changed);
    }
    final CornerArea reshaped = volcanic.update(scene, anotherMap, seconds);
    if (reshaped != null) {
      landMesh.markReshaped(reshaped);
    }
    volcanic.show(landMaterial);
    fires.begin(seconds);
    basalt.update(area);
    faults.update(scene, otherMap, seconds);
    roads.update(scene, otherMap, seconds);
    marshes.update(scene, otherMap, seconds);
    fonts.update(scene, otherMap, seconds);
    landMesh.rebuild(visible);
    walls.update(area);
    figures.update(job);
    whirlpools.update(scene, seconds);
    tidalWaves.update(scene, otherMap, seconds);
    winds.update(scene, otherMap, seconds);
    population.update(scene, job.frame().pixelsPerPoint(), otherMap, seconds);
    population.getCaptives().showHoles(landMaterial);
    papalMagnets.update(scene, seconds);
    eruptions.update(scene, seconds);
    meteors.update(scene, seconds);
    fireBeams.begin(seconds);
    fireColumns.update(scene, seconds);
    fireBursts.update(scene, seconds);
    fireBeams.finish();
    scorched.update(area, seconds);
    plants.update(scene, pathCells, scorched, otherMap, seconds);
    overgrowth.update(scene, scorched, otherMap, seconds);
    final List<Vector4f> lights = new ArrayList<>(fireBursts.getFlashes());
    lights.addAll(fireBeams.getLights());
    lights.addAll(meteors.getFlashes());
    lights.addAll(papalMagnets.getLights());
    lights.addAll(fonts.getLights());
    lights.addAll(population.getDuels().getLights());
    weather.update(scene, lights, seconds);
    whirlwinds.update(scene, seconds);
    fires.finish();
    grains.update(seconds, changed == null ? null : changed.within(visible), cam);
  }

  /**
   * Another size: a new picture to draw into.
   */
  private void setSize(Frame frame) {
    if (output != null && output.getWidth() == frame.width() && output.getHeight() == frame.height()) {
      return;
    }
    if (output != null) {
      viewPort.removeProcessor(filters);
      output.dispose();
    }
    output = new FrameBuffer(frame.width(), frame.height(), 1);
    output.addColorTarget(FrameBuffer.FrameBufferTarget.newTarget(Image.Format.RGBA8));
    cam.resize(frame.width(), frame.height(), false);
    viewPort.setOutputFrameBuffer(output);
    // (new ones, as they keep the picture they were first given)
    filters = createFilters(frame);
    viewPort.addProcessor(filters);
  }

  private void load(Atlas atlas) {
    for (final Atlas.Upload upload : atlas.takeUploads()) {
      renderer.modifyTexture(atlas.getTexture(), upload.image(), upload.place().x(), upload.place().y());
    }
  }

  /**
   * Returns whether another map is shown.
   */
  private boolean followLand(LandScene scene) {
    final boolean[] reefsNow = Reefs.find(scene);
    final boolean otherNumber = scene.mapNumber() != mapNumber;
    if (!otherNumber && Arrays.equals(heights, scene.heights()) && Arrays.equals(reefs, reefsNow)) {
      return false;
    }
    mapNumber = scene.mapNumber();
    heights = scene.heights();
    reefs = reefsNow;
    if (surface == null) {
      surface = new LandSurface(this::getLevel, reefs, volcanic);
      addLand();
      return true;
    }
    if (!surface.moveTo(this::getLevel, reefs, otherNumber)) {
      landMesh.markAllChanged();
      grains.clear();
      return true;
    }
    return false;
  }

  /**
   * Returns whether another look is shown: then everything has to find its place anew, as on another map.
   */
  private boolean followLook(LandScene scene) {
    if (scene.look() == surface.getLook()) {
      return false;
    }
    surface.setLook(scene.look());
    landMesh.followLook();
    grains.clear();
    final Layers layers = surface.getLayers();
    landMaterial.setFloat("LayersPerLevel", layers.getPerLevel());
    for (final Material material : List.of(landMaterial, seaMaterial)) {
      material.setBoolean("Layered", surface.isLayered());
      material.setFloat("LevelHeight", layers.getLevelHeight());
    }
    showWorldType(scene);
    return true;
  }

  private int getLevel(int x, int y) {
    return heights[y * LandScene.MAP_POINTS + x];
  }

  private void addLand() {
    fires = new Fires(assetManager, noise);
    basalt =
        new BasaltColumns(
            volcanic.getReefs(), fires, assetManager, noise, volcanic.getTexture(), SUN_DIRECTION.negate());
    faults = new Faults(surface, fires);
    landMaterial.setTexture("Faults", faults.getTexture());
    faultMaterial.setTexture("Faults", faults.getTexture());
    landMesh = new LandMesh(surface, faults, landMaterial, seaMaterial, faultMaterial);
    walls = new CutWalls(surface, landMaterial);
    figures = new Figures(surface, assetManager);
    grains = new SandGrains(surface, volcanic, SUN_DIRECTION.negate(), assetManager);
    eruptions = new Eruptions(surface, volcanic, fires);
    meteors = new Meteors(surface, volcanic, fires, landMaterial, modelMaterial);
    fireBeams = new FireBeams(fires, assetManager, noise, modelMaterial);
    scorched = new ScorchedGround(surface, fires, landMaterial);
    fireColumns = new FireColumns(surface, volcanic, fires, fireBeams, scorched);
    fireBursts = new FireBursts(surface, fires, fireBeams, scorched);
    whirlwinds = new Whirlwinds(surface, assetManager, noise, SUN_DIRECTION.negate(), landMaterial, modelMaterial);
    whirlpools = new Whirlpools(surface, fires, seaMaterial);
    tidalWaves =
        new TidalWaves(
            surface, fires, assetManager, noise, SUN_DIRECTION.negate(), landMaterial, seaMaterial, modelMaterial);
    walkers = new WalkerModels(assetManager, noise, SUN_DIRECTION.negate());
    houses = new HouseModels(assetManager, noise, SUN_DIRECTION.negate());
    rocks = new Rocks(surface, fires, assetManager, noise, SUN_DIRECTION.negate(), landMaterial);
    winds = new Winds(surface, assetManager, noise, List.of(landMaterial, seaMaterial, plantMaterial));
    population =
        new Population(
            surface,
            modelMaterial,
            plantMaterial,
            fires,
            winds,
            new Plagues(fires, assetManager, noise, modelMaterial),
            walkers,
            houses,
            whirlpools,
            faults,
            new FootShades(surface, assetManager),
            rocks);
    papalMagnets = new PapalMagnets(surface, assetManager, noise, houses);
    plants = new Plants(surface, plantMaterial);
    marshes = new Marshes(surface, fires, plantMaterial, landMaterial);
    fonts = new Fonts(surface, fires, plantMaterial, landMaterial);
    overgrowth = new Overgrowth(surface, fires, population.getCaptives(), plantMaterial, landMaterial);
    final List<Material> lit = new ArrayList<>(walkers.getMaterials());
    lit.addAll(houses.getMaterials());
    lit.forEach(this::sendSkin);
    // (reading the files leaves gigabytes of garbage, which Java would keep for itself)
    System.gc();
    Collections.addAll(
        lit,
        landMaterial,
        seaMaterial,
        modelMaterial,
        plantMaterial,
        tidalWaves.getMaterial(),
        basalt.getMaterial(),
        rocks.getMaterial());
    weather =
        new Weather(surface, fires, new Strikes(fires, landMaterial), assetManager, noise, SUN_DIRECTION.negate(), lit);
    rootNode.attachChild(landMesh.getNode());
    rootNode.attachChild(walls.getGeometry());
    rootNode.attachChild(basalt.getGeometry());
    rootNode.attachChild(figures.getGeometry());
    rootNode.attachChild(grains.getGeometry());
    rootNode.attachChild(population.getNode());
    rootNode.attachChild(papalMagnets.getNode());
    rootNode.attachChild(plants.getNode());
    rootNode.attachChild(overgrowth.getNode());
    rootNode.attachChild(marshes.getNode());
    rootNode.attachChild(fonts.getNode());
    rootNode.attachChild(winds.getNode());
    rootNode.attachChild(tidalWaves.getNode());
    rootNode.attachChild(fires.getNode());
    rootNode.attachChild(weather.getNode());
    rootNode.attachChild(whirlwinds.getNode());
    rootNode.attachChild(fireBeams.getNode());
    rootNode.attachChild(meteors.getNode());
  }

  /**
   * To the graphics card, or the picture stops for a moment whenever a kind of building or walker is first seen. The
   * copy in the program's own memory is given up: all of them take hundreds of megabytes.
   */
  private void sendSkin(Material material) {
    try {
      final Texture skin = material.getTextureParam("Skin").getTextureValue();
      renderer.setTexture(0, skin);
      skin.getImage().setData(new ArrayList<>());
      skin.getImage().clearUpdateNeeded(); // (else the card would get the empty picture)
    } catch (TextureUnitException impossible) { // (every graphics card has a texture unit 0)
      throw new IllegalStateException(impossible);
    }
  }

  private void showWorldType(LandScene scene) {
    final LandColours colours = new LandColours(scene.gameData());
    final WorldLook look = WorldLook.of(scene.worldType());
    look.applyToLand(landMaterial, colours);
    look.applyToSea(seaMaterial, colours);
    if (surface.isLayered()) {
      final LayerLook layerLook = LayerLook.of(scene.worldType());
      layerLook.applyToLand(landMaterial, surface.getLayers());
      layerLook.applyToSea(seaMaterial);
    }
    look.applyToFaults(faultMaterial);
    look.applyToSea(tidalWaves.getMaterial(), colours);
    tidalWaves.getMaterial().setColor("Spume", look.getSpume());
    seaMaterial.setColor("Spume", look.getSpume());
    fires.setWaterColour(look.getSpume());
    fires.setDustColour(look.getEarth());
    look.applyToModels(modelMaterial);
    look.applyToModels(plantMaterial);
    winds.setWorldType(look);
    walkers.getMaterials().forEach(look::applyLight);
    houses.getMaterials().forEach(look::applyToModels);
    look.applyLight(weather.getCloudMaterial());
    look.applyToBasalt(basalt.getMaterial());
    look.applyToRocks(rocks.getMaterial());
    look.applyToWhirlwinds(whirlwinds.getMaterial());
    grains.setColour(look.getSand());
  }

  /**
   * The picture is drawn: read it back.
   */
  @Override
  public void simpleRender(RenderManager manager) {
    if (job == null) {
      return;
    }
    final ByteBuffer pixels = exchange.getFreeBuffer(BYTES_PER_PIXEL * output.getWidth() * output.getHeight());
    renderer.readFrameBufferWithFormat(output, pixels, Image.Format.RGBA8);
    pixels.rewind();
    exchange.finish(new SceneExchange.Finished(job.frame(), pixels));
    job = null;
  }

  @Override
  public void handleError(String message, Throwable failure) {
    exchange.fail(failure == null ? new IllegalStateException(message) : failure);
    stop();
  }
}
