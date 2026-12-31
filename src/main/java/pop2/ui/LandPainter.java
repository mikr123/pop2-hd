package pop2.ui;

import static pop2.ui.OriginalScreen.HEIGHT;
import static pop2.ui.OriginalScreen.WIDTH;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleSupplier;
import pop2.gfx.Bloom;
import pop2.gfx.CellObjects;
import pop2.gfx.CellPlace;
import pop2.gfx.CloseUp;
import pop2.gfx.DrawCommand;
import pop2.gfx.GameData;
import pop2.gfx.LandEngine;
import pop2.gfx.LandLook;
import pop2.gfx.LandScene;
import pop2.gfx.LandSceneBuilder;
import pop2.gfx.Picture;
import pop2.gfx.PixelOffset;
import pop2.gfx.ViewRender;
import pop2.logic.Cell;
import pop2.logic.CellPoint;
import pop2.logic.Game;
import pop2.logic.GameObject;
import pop2.logic.GameState;
import pop2.logic.Position;
import pop2.logic.TileFlag;
import pop2.logic.World;

/**
 * Draws the land of a close-up with everything on it: by the original's blocks or in 3D, with the bloom and the smooth
 * movement.
 */
final class LandPainter {

  private final GameState gameState;
  private final World world;
  private final WorldPictures pictures;
  private final MapView mapView;
  private final Bloom bloom = new Bloom();
  private boolean bloomOn;

  /**
   * In seconds: the lava's pulse.
   */
  private DoubleSupplier bloomClock = () -> System.nanoTime() / 1e9;

  /**
   * Smooth movement: the screen offsets of the moving records (null: none).
   */
  private Map<GameObject, PixelOffset> smoothShift;

  /**
   * The flags' picture by the clock (null: by the tick).
   */
  private Integer flagPhase;

  private int waterStep;

  /**
   * Draws the land in 3D (null: it consists of the original's blocks).
   */
  private LandEngine engine;

  private LandLook look = LandLook.NATURAL;

  /**
   * Counts the maps shown so far.
   */
  private int mapNumber;

  LandPainter(Game game, WorldPictures pictures, MapView mapView) {
    gameState = game.getGameState();
    world = game.getWorld();
    this.pictures = pictures;
    this.mapView = mapView;
  }

  /**
   * The cells of a close-up, with the bloom: in 3D, or by the original's blocks. area: the piece of the map they make
   * up.
   */
  void drawLand(Picture target, CloseUp view, CloseUp objectView, List<CellPoint> cells, LandScene.Area area) {
    final LandSceneBuilder builder = engine == null ? null : createBuilder(view);
    final boolean in3d = isIn3d();
    beginGlow();
    drawLandCells(in3d ? null : target, view, objectView, cells, builder);
    if (builder != null) {
      final LandScene scene = builder.build(area, target.getWidth(), target.getHeight(), look, mapNumber);
      if (in3d) {
        target.drawLand(
            new DrawCommand.Land(scene, engine, () -> drawLandCells(target, view, objectView, cells, null)));
      } else {
        engine.prepare(scene, pictures.getShownHighRes());
      }
    }
    applyGlow(target);
  }

  /**
   * Gives the engine the original's close-up to get ready with, without drawing it here.
   */
  void prepareEngine() {
    final int originX = mapView.getOriginX();
    final int originY = mapView.getOriginY();
    final CloseUp view = new CloseUp(originX, originY, MapView.ANCHOR_X, MapView.ANCHOR_Y);
    final LandSceneBuilder builder = createBuilder(view);
    drawLandCells(null, view, view, ViewRender.getViewCells(originX, originY, MapView.CELLS), builder);
    final LandScene.Area area = new LandScene.Area(originX, originY, originX + MapView.CELLS, originY + MapView.CELLS);
    engine.prepare(builder.build(area, WIDTH, HEIGHT, look, mapNumber), null);
  }

  private LandSceneBuilder createBuilder(CloseUp view) {
    return new LandSceneBuilder(pictures.getGameData(), gameState, world, view, engine::isModelled);
  }

  private void drawLandCells(
      Picture target, CloseUp view, CloseUp objectView, List<CellPoint> cells, LandSceneBuilder scene) {
    for (final CellPoint cell : cells) {
      if (0 <= cell.x() && cell.x() < Position.MAP_CELLS && 0 <= cell.y() && cell.y() < Position.MAP_CELLS) {
        drawCell(target, view.getPlace(cell.x(), cell.y()), objectView.getPlace(cell.x(), cell.y()), scene);
      }
    }
  }

  /**
   * One cell of a close-up: its block and, at a place of their own, the settlement part and the objects; without a
   * target nothing is drawn. The scene (may be null) receives the pictures for the land in 3D.
   */
  private void drawCell(Picture target, CellPlace place, CellPlace objectPlace, LandSceneBuilder scene) {
    final Cell cell = gameState.getLandMap().getCell(place.y() * Position.MAP_CELLS + place.x());
    final GameData gameData = pictures.getGameData();
    final int blockX = place.getBlockX();
    final int blockY = place.getBlockY(cell.getLevel());
    final int iconIndex = ViewRender.getDisplayBlock(cell, place, waterStep);
    if (target != null && iconIndex < gameData.getBlocks().size()) {
      target.blit(gameData.getBlocks().get(iconIndex), blockX, blockY);
    }
    final List<ViewRender.Glow> glow = bloomOn ? new ArrayList<>() : null;
    final List<LandScene.Foot> feet = scene != null ? new ArrayList<>() : null;
    final List<LandScene.Foot> defenders = scene != null ? new ArrayList<>() : null;
    final ViewRender.Extras extras =
        new ViewRender.Extras(
            glow,
            gameState.getScreen().getPlayedDeity(),
            smoothShift,
            flagPhase,
            feet,
            defenders,
            target == null ? engine : null);
    final List<ViewRender.Draw> draws = new CellObjects(gameData, gameState, objectPlace, null, extras).findDraws();
    if (target != null) {
      for (final ViewRender.Draw draw : draws) {
        ViewRender.drawPart(target, gameData.getSprites().get(draw.sprite()), draw);
      }
    }
    if (scene != null) {
      scene.addPictures(draws, feet, objectPlace.view());
      defenders.forEach(foot -> scene.addBody(foot, objectPlace.view()));
    }
    if (bloomOn) { // the glowing parts of the cell: a lava-crater tile, the glowing objects
      if (iconIndex < gameData.getBlocks().size()
          && TileFlag.LAVA_CRATER.isIn(gameData.getTileClassBits(cell.getTile()))) {
        bloom.addGlowingPart("lava", gameData.getBlocks().get(iconIndex), blockX, blockY, -1);
      }
      for (final ViewRender.Glow part : glow) {
        bloom.addGlowingPart(
            part.kind(),
            gameData.getSprites().get(part.draw().sprite()),
            part.draw().x(),
            part.draw().y(),
            part.draw().visibleRows());
      }
    }
  }

  /**
   * A square close-up of size x size cells, with the bloom.
   */
  void drawCells(Picture target, int size, int anchorX, int anchorY) {
    final int originX = mapView.getOriginX();
    final int originY = mapView.getOriginY();
    final CloseUp view = new CloseUp(originX, originY, anchorX, anchorY);
    final LandScene.Area area = new LandScene.Area(originX, originY, originX + size, originY + size);
    drawLand(target, view, view, ViewRender.getViewCells(originX, originY, size), area);
  }

  private void beginGlow() {
    if (bloomOn) {
      bloom.beginPicture(gameState.getProgress().getShortTick());
    }
  }

  private void applyGlow(Picture target) {
    if (bloomOn) {
      bloom.applyGlow(target, bloomClock.getAsDouble());
    }
  }

  /**
   * The land is drawn in 3D: wanted, and the engine has started.
   */
  boolean isIn3d() {
    return engine != null && engine.isReady();
  }

  /**
   * How high a level is shown, as a share of its height in the original.
   */
  double getLevelShare() {
    return isIn3d() ? look.getLevelShare() : 1;
  }

  void setEngine(LandEngine engine) {
    this.engine = engine;
  }

  void setLook(LandLook look) {
    this.look = look;
  }

  void countOtherMap() {
    mapNumber++;
  }

  void setBloomOn(boolean bloomOn) {
    this.bloomOn = bloomOn;
  }

  void setBloomClock(DoubleSupplier bloomClock) {
    this.bloomClock = bloomClock;
  }

  void setSmoothShift(Map<GameObject, PixelOffset> smoothShift) {
    this.smoothShift = smoothShift;
  }

  void setFlagPhase(Integer flagPhase) {
    this.flagPhase = flagPhase;
  }

  int getWaterStep() {
    return waterStep;
  }

  void setWaterStep(int waterStep) {
    this.waterStep = waterStep;
  }
}
