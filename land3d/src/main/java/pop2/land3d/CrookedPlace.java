package pop2.land3d;

/**
 * A place on the map and what Roughness makes of it, which never changes.
 *
 * @param fromX where the height of the place comes from
 * @param fromZ the same downwards on the map
 * @param bump what is added to this height
 */
record CrookedPlace(float x, float z, float fromX, float fromZ, float bump) {
}
