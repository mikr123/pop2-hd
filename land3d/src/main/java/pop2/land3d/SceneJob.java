package pop2.land3d;

import java.util.List;
import pop2.gfx.LandScene;

/**
 * A scene ready to be drawn.
 *
 * @param pictures where the pictures of what stands on the land lie in their atlas, in the order of the scene
 * @param figures the atlas with them
 * @param blocks the atlas with the original's blocks for special ground
 */
record SceneJob(LandScene scene, Frame frame, List<Atlas.Place> pictures, Atlas figures, Atlas blocks) {
}
