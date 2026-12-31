package pop2.gfx;

import java.util.List;
import java.util.Map;
import java.util.Set;
import pop2.logic.HeroType;
import pop2.logic.ObjectKind;
import pop2.logic.ObjectState;
import pop2.logic.Position;
import pop2.logic.WindFront;

/**
 * What a close-up shows, for drawing the land in 3D: the land and the pictures that stand on it. It is a copy: the game
 * may go on while it is drawn.
 *
 * @param gameData the pictures of the world type
 * @param worldType the number of the world type
 * @param look which of the looks in 3D is wanted
 * @param view which piece of the map is shown and where on the picture
 * @param mapNumber another one whenever another map is shown, such as that of a new level or a saved game
 * @param area the cells shown
 * @param width points of the picture drawn on, to the right
 * @param height points of the picture drawn on, down
 * @param heights the level of every corner point of the map, row by row (MAP_POINTS x MAP_POINTS)
 * @param tiles the tile of every cell of the map, row by row
 * @param levels the level of every cell of the map, row by row
 * @param settlements what stands on every cell of the map for good, row by row: the size of an inhabited settlement
 *     plus 1, TAKEN for its walls and outbuildings, a ruin, a tree and the like, 0 for nothing
 * @param pictures what stands on the land and the engine has no model of, from the back to the front
 * @param bodies what the engine has a model of
 * @param winds the winds that blow, by a number that stays the same as long as one blows
 */
public record LandScene(
    GameData gameData,
    int worldType,
    LandLook look,
    CloseUp view,
    int mapNumber,
    Area area,
    int width,
    int height,
    int[] heights,
    int[] tiles,
    int[] levels,
    int[] settlements,
    List<Standing> pictures,
    List<Foot> bodies,
    Map<Integer, WindFront> winds) {

  /**
   * Corner points of the map in each direction.
   */
  public static final int MAP_POINTS = Position.MAP_CELLS + 1;

  static final int TAKEN = -1;

  /**
   * A rectangle of cells (right and bottom excluded).
   */
  public record Area(int left, int top, int right, int bottom) {

    public boolean isWholeMap() {
      return left <= 0 && top <= 0 && right >= Position.MAP_CELLS && bottom >= Position.MAP_CELLS;
    }
  }

  /**
   * A place on the map (in cells, with fractions) that something stands on, and the row of the picture where the game
   * logic has the ground there.
   *
   * @param body what stands there
   */
  public record Foot(double x, double y, int groundY, Body body) {
  }

  /**
   * What the player is to know of a figure: it is a leader or holds one, it was chosen with the query tool, it has the
   * plague.
   */
  public enum Mark {

    LEADER,
    QUERIED,
    PLAGUED
  }

  /**
   * Something that stands on the land or floats above it, for an engine that has a model of it.
   *
   * @param id tells the things apart; the same in every scene; of a wall or outbuilding the number of its cell, row by
   *     row
   * @param kind what it is; NONE for a wall or outbuilding of a settlement
   * @param state what a figure is doing, else NONE
   * @param form the size of a settlement, the number of its wall or outbuilding, the graphics class of a walker, the
   *     place of a neutral creature in NeutralType (0: a second part that follows it); of a tree or rock how far it has
   *     sunk into the ground (points)
   * @param owner the deity it belongs to, 0 for none
   * @param hero which hero it is, or null
   * @param sequence the step of its animation; of a wall or outbuilding the size of its settlement times 9 plus its
   *     place among the 3 x 3 cells with the settlement in the middle, row by row (0: settlement unknown)
   * @param heading where it goes: the angle from the map's y axis to its x axis
   * @param fullness how full a settlement is (0 to 1)
   * @param marks what the player is to know of it
   * @param lift how high above the ground it floats (points)
   * @param bolt changes with every stroke of lightning that comes from it; 0 for none
   */
  public record Body(
      int id,
      ObjectKind kind,
      ObjectState state,
      int form,
      int owner,
      HeroType hero,
      int sequence,
      double heading,
      double fullness,
      Set<Mark> marks,
      int lift,
      int bolt) {}

  /**
   * A picture that stands on the land.
   *
   * @param picture the picture
   * @param x its left edge on the picture drawn on, by the heights of the game logic
   * @param y its upper edge there
   * @param rows how many of its rows are visible
   * @param foot where it stands
   */
  public record Standing(Picture picture, int x, int y, int rows, Foot foot) {
  }

  /**
   * The same scene in another look.
   */
  public LandScene withLook(LandLook other) {
    return new LandScene(
        gameData,
        worldType,
        other,
        view,
        mapNumber,
        area,
        width,
        height,
        heights,
        tiles,
        levels,
        settlements,
        pictures,
        bodies,
        winds);
  }

  /**
   * The row of the picture where a place of the map appears at the given height (in levels).
   */
  public double getRow(double x, double y, double level) {
    return getRow(view, x, y, level);
  }

  static double getRow(CloseUp view, double x, double y, double level) {
    return view.anchorY() + CLOSE_UP_TOP + 16 * (x - view.originX() + y - view.originY() - level);
  }

  /**
   * The column of the picture where a place of the map appears.
   */
  public double getColumn(double x, double y) {
    return view.anchorX() + 32 + 32 * (x - view.originX() - (y - view.originY()));
  }

  /**
   * A block has this many rows above the back corner of its cell: there the land one level higher is drawn.
   */
  static final int CLOSE_UP_TOP = 16;
}
