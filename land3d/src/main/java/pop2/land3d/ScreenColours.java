package pop2.land3d;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.post.Filter;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;

/**
 * Turns the linear light of the finished picture into the colours of the screen (sRGB). The engine's own correction has
 * no effect without a window, and its GammaCorrectionFilter lacks its material in version 3.10.0. The points come out
 * as the window needs them: from top to bottom, blue first, multiplied by their alpha.
 */
final class ScreenColours extends Filter {

  private Material material;

  ScreenColours() {
    super("screen colours");
  }

  @Override
  protected void initFilter(
      AssetManager assets, RenderManager renderManager, ViewPort viewPort, int width, int height) {
    material = new Material(assets, "pop2/land3d/ScreenColours.j3md");
  }

  @Override
  protected Material getMaterial() {
    return material;
  }
}
