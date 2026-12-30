package pop2.ui;

import java.util.function.IntBinaryOperator;
import pop2.gfx.LandSceneBuilder;
import pop2.logic.Figure;
import pop2.logic.ScreenLayout;
import pop2.logic.World;

/**
 * Finds the corner point of the land under the mouse, in every layout and as high as the land is shown.
 */
final class LandPicker {

  /**
   * Steps of a figure's place within its cell.
   */
  private static final double FINE_STEPS = 256;

  private final World world;
  private final MapView mapView;
  private final LandPainter painter;

  LandPicker(World world, MapView mapView, LandPainter painter) {
    this.world = world;
    this.mapView = mapView;
    this.painter = painter;
  }

  /**
   * (01BA:1DE9) The corner point under the mouse (lo-res), as the original finds it: the column of points from the
   * mouse x, then from its front point backwards the first point whose screen y (with its height) lies above the mouse.
   * Null when the mouse is not over the land.
   */
  PickedPoint pick(int mouseX, int mouseY) {
    return pick(world::getPointHeight, mouseX, mouseY);
  }

  /**
   * The corner point under the mouse if all the land were at this height.
   */
  PickedPoint pickOnLevel(int mouseX, int mouseY, int height) {
    return pick((pointX, pointY) -> height, mouseX, mouseY);
  }

  /**
   * How many lo-res pixels land of this level is lifted on the picture.
   */
  private int getRaisedRows(double level) {
    return (int) Math.round(PointPicker.ROW_STEP * painter.getLevelShare() * level);
  }

  /**
   * How many lo-res pixels lower than in the original a figure appears because the land is flatter.
   */
  int getLoweredRows(Figure figure) {
    final double level =
        LandSceneBuilder.getLevel(
            world::getPointHeight,
            figure.getCellX() + figure.getFineX() / FINE_STEPS,
            figure.getCellY() + figure.getFineY() / FINE_STEPS);
    return (int) Math.round(PointPicker.ROW_STEP * level) - getRaisedRows(level);
  }

  private PickedPoint pick(IntBinaryOperator heights, int mouseX, int mouseY) {
    final IntBinaryOperator raised = (pointX, pointY) -> getRaisedRows(heights.applyAsInt(pointX, pointY));
    final int layoutSize = mapView.getLayout();
    if (!mapView.isNormalLayout() && mapView.isBigCanvas()) {
      return PointPicker.pickBig(
          raised,
          mouseX,
          mouseY,
          mapView.getPanelScale(),
          mapView.getFullAnchorX(),
          mapView.getFullAnchorY(),
          mapView.getCanvasHeight(),
          mapView.getOriginX(),
          mapView.getOriginY());
    }
    final BigTable table = mapView.isNormalLayout() ? mapView.getBigTable() : null;
    if (table != null) {
      return pickBigTable(table, raised, mouseX, mouseY);
    }
    // (A, B the anchors 01BA:1799 / 179B: 0xC0 / 0x48 normal, 0xB0 / -0x58 FULL SCREEN; S = 0xB33C)
    final boolean normalLayout = layoutSize == ScreenLayout.NORMAL.getCode();
    final int columnAnchor = normalLayout ? PointPicker.NORMAL_COLUMN_ANCHOR : PointPicker.FULL_COLUMN_ANCHOR;
    final int rowAnchor = normalLayout ? PointPicker.NORMAL_ROW_ANCHOR : PointPicker.FULL_ROW_ANCHOR;
    return PointPicker.pickColumn(
        raised,
        mouseX,
        mouseY,
        layoutSize,
        columnAnchor,
        rowAnchor,
        mapView.getOriginX() - (layoutSize / 2 - 4),
        mapView.getOriginY() - (layoutSize / 2 - 4),
        !normalLayout);
  }

  /**
   * The point under the mouse on the bigger table: the original's rule with the anchors of the bigger table (A = lo-res
   * x of its back corner, B = its y + 5 + 4, S = its cells); none over the panels and islands.
   */
  private PickedPoint pickBigTable(BigTable table, IntBinaryOperator raised, int mouseX, int mouseY) {
    if (mapView.getShownScreenPoint(table, 2 * mouseX, 2 * mouseY) != null) {
      return null;
    }
    final TableOrigin origin = mapView.getTableOrigin(table);
    return PointPicker.pickColumn(
        raised,
        mouseX,
        mouseY,
        table.getLandCells(),
        (table.getScale() * table.getVertexX()) / 2,
        (table.getScale() * table.getVertexY()) / 2 + 9,
        origin.cellX(),
        origin.cellY(),
        false);
  }
}
