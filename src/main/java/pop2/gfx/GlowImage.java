package pop2.gfx;

/**
 * The bloom's glow for the graphics card: the glow of all kinds at a quarter of the size (the same points as the bloom
 * drawn without GPU ACCELERATED adds after enlarging them), opaque, black where nothing glows; pointsPerPixel: points
 * of the picture per point of the glow.
 */
public record GlowImage(int[] pixels, int width, int height, int pointsPerPixel) {
}
