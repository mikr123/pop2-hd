package pop2.land3d;

import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.material.RenderState.BlendFunc;

/**
 * Mixes what is see-through into the picture so that the picture's own alpha stays right: around the land it is empty,
 * and the window shows what lies behind.
 */
final class SeeThrough {

  private SeeThrough() {
  }

  static void applyTo(Material material) {
    final RenderState state = material.getAdditionalRenderState();
    state.setBlendMode(RenderState.BlendMode.Custom);
    state.setBlendEquation(RenderState.BlendEquation.Add);
    state.setBlendEquationAlpha(RenderState.BlendEquationAlpha.InheritColor);
    state.setCustomBlendFactors(
        BlendFunc.Src_Alpha, BlendFunc.One_Minus_Src_Alpha, BlendFunc.One, BlendFunc.One_Minus_Src_Alpha);
  }
}
