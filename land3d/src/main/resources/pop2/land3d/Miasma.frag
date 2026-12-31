#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"

varying vec2 corner;
flat in vec4 swathe;
flat in float reach;

void main() {
  float age = swathe.x;
  float number = swathe.y;
  float behind = 1.75 * age - corner.x;
  float shown = smoothstep(0.0, 0.16, behind) * (1.0 - smoothstep(0.38, 0.80, behind)) * swathe.w;
  shown *= smoothstep(0.0, 0.12, corner.x) * (1.0 - smoothstep(0.82, 1.0, corner.x));
  float along = corner.x * (2.0 + 2.5 * reach) - 2.0 * age;
  float broad = layeredNoise(vec2(along + number, 1.1 * corner.y + 3.1 * number));
  float fine = layeredNoise(vec2(0.8 * along - number, 5.0 * corner.y + 1.7 * number));
  float soft = 1.0 - corner.y * corner.y;
  float alpha = 0.72 * shown * soft * (0.22 + 0.95 * smoothstep(0.34, 0.66, 0.55 * broad + 0.45 * fine));
  vec3 colour = mix(vec3(0.17, 0.21, 0.040), vec3(0.78, 0.84, 0.32), smoothstep(0.30, 0.68, fine));

  // Insects that let the swathe carry them.
  vec2 grid = vec2((corner.x - 1.1 * age) * (12.0 + 42.0 * reach), corner.y * (2.0 + 3.0 * reach) + 0.7 * sin(7.0 * corner.x + number));
  grid.x += 7.3 * fract(sin(floor(grid.y) * 91.7 + number) * 437.5);
  vec2 chance = fract(sin(vec2(dot(floor(grid), vec2(12.9898, 78.233)), dot(floor(grid), vec2(39.346, 11.135))) + number) * 43758.5453);
  vec2 from = (fract(grid) - 0.3 - 0.4 * chance) * vec2(1.0, 1.25);
  float insect = (1.0 - smoothstep(0.10, 0.19, length(from * vec2(0.62 + 0.4 * chance.y, 1.0)))) * step(0.68, chance.x) * smoothstep(0.05, 0.35, shown * soft);
  gl_FragColor = vec4(mix(colour, vec3(0.012, 0.016, 0.008), insect), max(alpha, 0.88 * insect));
}
