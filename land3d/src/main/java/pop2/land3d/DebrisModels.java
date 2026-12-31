package pop2.land3d;

import static pop2.land3d.MeshBuilder.at;

import com.jme3.math.Vector3f;
import com.jme3.scene.Mesh;
import java.util.List;
import pop2.land3d.MeshBuilder.Surface;

/**
 * What whirlwinds and tidal waves carry along: pieces of houses and soil, boats, each with its middle at 0.
 */
enum DebrisModels {

  ROOF,
  TILE,
  BEAM,
  BLOCK,
  DRUM,
  CLOD,
  STRAW,
  FENCE,
  TREE,
  FIR,
  PALM,
  WILLOW,
  BOAT;

  private static final int CLAY = 0xBD6A45;
  private static final int WOOD = 0x7A5230;
  private static final int LIMESTONE = 0xD8CDB4;
  private static final int SOIL = 0x6B5138;
  private static final int DRY_STRAW = 0xB79A4C;
  private static final int DARK_WOOD = 0x5A3A22;

  /**
   * By world type.
   */
  private static final List<DebrisModels> TREES = List.of(TREE, FIR, PALM, WILLOW);

  /**
   * Which piece comes how often.
   */
  private static final List<DebrisModels> MIXTURE =
      List.of(
          ROOF, BEAM, TILE, BLOCK, CLOD, TREE, STRAW, DRUM, TILE, BEAM, FENCE, CLOD, BLOCK, TILE, STRAW, TILE, CLOD,
          BEAM, DRUM, TILE, FENCE, CLOD);

  static DebrisModels choose(int piece, int worldType) {
    final DebrisModels model = MIXTURE.get(piece % MIXTURE.size());
    return model.in(worldType);
  }

  /**
   * The same thing as it is found in this world type.
   */
  DebrisModels in(int worldType) {
    return this == TREE ? TREES.get(worldType) : this;
  }

  private boolean isTree() {
    return TREES.contains(this);
  }

  /**
   * How fast it tumbles: what is heavy or long turns slowly.
   */
  float getTumbling() {
    return switch (this) {
      case TREE, FIR, PALM, WILLOW -> 0.35f;
      case ROOF, FENCE -> 0.6f;
      default -> 1;
    };
  }

  /**
   * How large it is on the water, where nothing else shows that it is far away or near.
   */
  float getFloatingSize() {
    return switch (this) {
      case TILE -> 1.3f;
      case BEAM, DRUM -> 1.2f;
      case TREE, FIR, PALM, WILLOW -> 0.9f;
      default -> 1;
    };
  }

  /**
   * How far it leans over on the water: a tree lies on its side.
   */
  float getFloatingLean() {
    return isTree() ? 1.35f : 0;
  }

  Mesh create() {
    if (isTree()) {
      return (switch (this) {
            case FIR -> TreeSpecies.FIR;
            case PALM -> TreeSpecies.DATE_PALM;
            case WILLOW -> TreeSpecies.WILLOW;
            default -> TreeSpecies.OLIVE;
          })
          .createUprooted();
    }
    final MeshBuilder mesh = new MeshBuilder();
    switch (this) {
      case ROOF -> {
        mesh.with(CLAY, Surface.TILES).box(0, 0, 0, 0.30f, 0.030f, 0.20f);
        mesh.box(0.06f, 0, 0.13f, 0.17f, 0.028f, 0.09f);
        mesh.with(WOOD, Surface.WOOD).box(-0.08f, -0.03f, 0.02f, 0.025f, 0.03f, 0.32f);
        mesh.box(0.09f, -0.03f, -0.02f, 0.025f, 0.03f, 0.27f);
      }
      case TILE -> mesh.with(CLAY, Surface.TILES).box(0, -0.01f, 0, 0.09f, 0.02f, 0.07f);
      case BEAM -> mesh.with(WOOD, Surface.WOOD).box(0, -0.018f, 0, 0.036f, 0.036f, 0.30f);
      case BLOCK -> mesh.with(LIMESTONE, Surface.PLASTER).box(0, -0.045f, 0, 0.17f, 0.09f, 0.10f);
      case DRUM -> {
        mesh.with(LIMESTONE, Surface.PLASTER).bar(at(0, 0, -0.12f), at(0, 0, 0.10f), 0.042f, 0.038f, 10);
        mesh.box(0, -0.055f, 0.115f, 0.12f, 0.11f, 0.03f);
      }
      case CLOD -> mesh.with(SOIL, Surface.ROCK).ball(at(0, 0, 0), 0.045f, 0.032f, 0.038f, 6);
      case FENCE -> {
        mesh.with(WOOD, Surface.WOOD);
        for (int post = -1; post <= 1; post++) {
          mesh.box(0.15f * post, -0.11f, 0, 0.028f, 0.22f - 0.03f * post, 0.028f);
        }
        mesh.bar(at(-0.19f, 0.05f, 0.02f), at(0.17f, 0.04f, 0.02f), 0.012f, 0.012f, 5);
        mesh.bar(at(-0.17f, -0.03f, 0.02f), at(0.06f, -0.05f, 0.02f), 0.012f, 0.012f, 5);
      }
      case STRAW -> {
        mesh.with(DRY_STRAW, Surface.WOOD);
        for (int stalk = 0; stalk < 7; stalk++) {
          final float aside = 0.022f * (stalk - 3);
          mesh.bar(at(0.3f * aside, 0, -0.08f), at(aside, 0.01f * (stalk % 3), 0.09f), 0.007f, 0.002f, 3);
        }
      }
      case BOAT -> {
        mesh.with(WOOD, Surface.WOOD);
        final Vector3f[][] ribs = new Vector3f[7][];
        for (int rib = 0; rib < ribs.length; rib++) {
          final float along = (rib - 3) / 3f;
          final float wide = 0.105f * (1 - 0.92f * along * along);
          final float up = 0.05f + 0.05f * along * along;
          ribs[rib] =
              new Vector3f[] {
                at(-wide, up, 0.30f * along), at(-0.6f * wide, up - 0.085f, 0.28f * along),
                at(0.6f * wide, up - 0.085f, 0.28f * along), at(wide, up, 0.30f * along)
              };
        }
        for (int rib = 0; rib + 1 < ribs.length; rib++) {
          for (int plank = 0; plank < 3; plank++) {
            mesh.face(ribs[rib][plank], ribs[rib][plank + 1], ribs[rib + 1][plank + 1], ribs[rib + 1][plank]);
          }
          mesh.with(DARK_WOOD, Surface.WOOD);
          mesh.bar(ribs[rib][0], ribs[rib + 1][0], 0.011f, 0.011f, 5);
          mesh.bar(ribs[rib][3], ribs[rib + 1][3], 0.011f, 0.011f, 5);
          mesh.with(WOOD, Surface.WOOD);
        }
        mesh.box(0, 0.022f, -0.09f, 0.18f, 0.012f, 0.04f);
        mesh.box(0, 0.022f, 0.09f, 0.18f, 0.012f, 0.04f);
        mesh.bar(at(0.02f, 0, 0.02f), at(0.10f, 0.34f, -0.02f), 0.011f, 0.007f, 5);
      }
      default -> throw new IllegalStateException("no shape for " + this);
    }
    return mesh.build();
  }
}
