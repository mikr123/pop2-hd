package pop2.land3d;

import com.jme3.scene.Mesh;

/**
 * One piece of the land as triangles.
 */
interface GroundMesh {

  Mesh getMesh();

  /**
   * After its shape has changed. (On any thread; upload brings it to the graphics card.)
   */
  void calculate();

  /**
   * After only the fresh sand on it has changed.
   */
  void calculateSand();

  void upload();
}
