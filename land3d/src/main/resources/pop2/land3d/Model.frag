#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"
#import "pop2/land3d/Sunlight.glsllib"

uniform vec3 m_ToSun;
uniform float m_Snow;
uniform float g_Time;

varying vec3 place;
varying vec3 normal;
varying vec2 pattern;
varying vec3 colour;
varying float height;
varying float charred;
flat in float surface;

// Towards SceneCamera.
const vec3 TO_EYE = vec3(0.6124, 0.5, 0.6124);

// How well a pattern of this length can be seen: finer than the points of the screen it would only flicker.
float visible(float along, float wave) {
  return 1.0 - smoothstep(0.25, 0.6, fwidth(along) / wave);
}

// A small twig in a tuft, its tip at (1, 0): where no leaf is, 0, else how bright it is there.
float getTwig(vec2 p) {
  float bright = 0.0;
  for (int leaf = 0; leaf < 5; leaf++) {
    float side = leaf == 0 ? 0.0 : mod(float(leaf), 2.0) * 2.0 - 1.0;
    vec2 away = p - vec2(0.52 - 0.46 * floor(0.5 * float(leaf + 1)), 0.25 * side);
    vec2 along = normalize(vec2(1.0, 0.95 * side));
    vec2 inside = vec2(dot(away, along) / 0.46, dot(away, vec2(-along.y, along.x)) / 0.20);
    if (dot(inside, inside) < 1.0) {
      bright = 0.80 + 0.30 * inside.x - 0.22 * inside.y - 0.05 * float(leaf);
    }
  }
  return bright;
}

void main() {
  // (a tuft of leaves has the light of the whole crown, whichever side is seen)
  vec3 n = normalize(gl_FrontFacing || surface == 5.0 || surface == 10.0 || surface == 17.0 || surface == 18.0 ? normal : -normal);
  vec3 base = colour;
  vec3 bump = vec3(0.0);
  float shine = 0.0;
  vec3 glow = vec3(0.0);
  vec2 p = pattern;
  if (surface == 1.0) { // plaster: stains, darker below
    base *= 0.82 + 0.30 * layeredNoise(p * 9.0 + place.xz);
    base *= mix(0.80, 1.0, smoothstep(0.0, 0.12, height));
  } else if (surface == 2.0) { // rows of round tiles
    float round = visible(p.x, 0.05) * sin(p.x * 125.7);
    float row = fract(p.y / 0.065);
    base *= 1.0 + 0.22 * round;
    base *= 1.0 - 0.38 * visible(p.y, 0.065) * smoothstep(0.75, 1.0, row);
    base *= 0.72 + 0.5 * layeredNoise(floor(p / vec2(0.05, 0.065)) * 3.7 + 2.0);
  } else if (surface == 3.0) { // wood: streaks along the longer side
    base *= 0.62 + 0.7 * noise(vec2(p.x * 60.0, p.y * 7.0));
  } else if (surface == 4.0) { // blocks of stone
    float row = floor(p.y / 0.075);
    vec2 block = vec2(p.x / 0.13 + 0.5 * mod(row, 2.0), p.y / 0.075);
    vec2 edge = abs(fract(block) - 0.5);
    float seen = visible(p.x, 0.10) * visible(p.y, 0.075);
    base *= 1.0 - 0.28 * seen * max(smoothstep(0.44, 0.49, edge.x), smoothstep(0.40, 0.48, edge.y));
    base *= 0.84 + 0.24 * mix(0.5, noise(floor(block) * 1.7 + 0.5), seen) + 0.10 * noise(p * 30.0);
  } else if (surface == 5.0) { // a tuft of leaves with a ragged edge
    vec2 q = p - 0.5;
    float leaf = noise(p * 5.0 + colour.g * 90.0) * 0.6 + noise(p * 11.0 + colour.r * 70.0) * 0.4;
    if (max(abs(q.x), abs(q.y)) + 0.30 * leaf > 0.56) {
      discard;
    }
    base *= 0.60 + 0.85 * leaf;
  } else if (surface == 6.0) {
    base *= 0.85 + 0.25 * noise(p * 40.0);
  } else if (surface == 7.0) {
    shine = 1.0;
  } else if (surface == 8.0) { // rock
    base *= 0.55 + 0.85 * layeredNoise(p * 6.0 + place.xz * 0.7);
    bump = 0.6 * vec3(noise(p * 17.0) - 0.5, 0.0, noise(p * 17.0 + 9.0) - 0.5);
  } else if (surface == 11.0 || surface == 13.0) { // the cap of a mushroom: p.x goes around it, p.y from its middle to its edge
    if (surface == 13.0) { // (with holes like lace)
      vec2 hole = vec2(p.x * 13.0 / 6.2832, p.y * 5.0);
      hole.x += 0.5 * floor(mod(hole.y, 2.0));
      float away = length((fract(hole) - 0.5) * vec2(1.0, 0.85));
      float open = 0.36 * smoothstep(0.42, 0.62, p.y) * (1.0 - smoothstep(0.93, 0.99, p.y));
      if (away < open) {
        discard;
      }
      base *= 0.45 + 0.55 * smoothstep(open, open + 0.12, away);
    }
    base *= 0.70 + 0.55 * noise(vec2(p.x * 9.0, p.y * 2.5));
    vec2 grid = vec2(p.x * 2.4, p.y * 4.5);
    vec2 chance = fract(sin(vec2(dot(floor(grid), vec2(12.9898, 78.233)), dot(floor(grid), vec2(39.346, 11.135)))) * 43758.5453);
    float spot = 1.0 - smoothstep(0.07, 0.15, length((fract(grid) - 0.3 - 0.4 * chance) * vec2(0.6 + 0.8 * p.y, 1.0)));
    glow = base * (0.08 + 0.42 * smoothstep(0.60, 1.0, p.y)) + vec3(0.40, 0.55, 0.62) * spot * step(0.25, chance.x) * step(0.12, p.y);
    shine = 0.45;
  } else if (surface == 12.0) { // the slimy threads of the fungus
    base *= 0.55 + 0.45 * smoothstep(-0.6, 0.7, n.y) + 0.35 * noise(vec2(p.y * 90.0, place.y * 9.0));
    shine = 0.45;
  } else if (surface == 14.0) { // a bubble with light in it
    float edge = 1.0 - max(dot(n, TO_EYE), 0.0);
    float cloudy = layeredNoise(1.3 * n.xy + place.xz * 3.0);
    base *= (0.35 + 0.65 * smoothstep(-0.8, 0.9, n.y)) * (0.60 + 0.65 * cloudy);
    glow = base * (0.10 + 0.55 * edge * edge + 0.45 * smoothstep(0.55, 0.75, cloudy))
        + vec3(0.55, 0.66, 0.70) * smoothstep(0.94, 0.985, dot(n, normalize(vec3(0.15, 0.85, 0.55))));
    shine = 0.6;
  } else if (surface == 15.0) { // moist flesh and roots
    base *= 0.62 + 0.60 * noise(vec2(p.x * 3.5, p.y * 6.0));
    shine = 0.5;
  } else if (surface == 16.0) { // feathers: p.x runs along them
    base *= 0.72 + 0.50 * noise(vec2(p.x * 14.0, p.y * 130.0));
  } else if (surface == 17.0) {
    vec2 q = 2.0 * p - 1.0;
    float twig = getTwig(0.5 * vec2(q.x + q.y, q.x - q.y));
    if (twig == 0.0) {
      discard;
    }
    base *= twig;
  } else if (surface == 18.0) { // a feathered leaf: p.x counts its leaflets, p.y runs from its rib to its edge
    float leaflet = abs(fract(p.x - 1.5 * p.y) - 0.5);
    float gap = 1.0 - smoothstep(0.35, 0.7, fwidth(p.x));
    if (p.y > 0.12 && leaflet > mix(0.5, 0.40 - 0.20 * p.y, gap)) {
      discard;
    }
    base *= 0.72 + 0.40 * p.y + 0.25 * (0.5 - leaflet);
  } else if (surface == 19.0) { // bark: p.x goes around it, p.y runs along it
    float ridge = noise(vec2(p.x * 2.4 + 1.5 * sin(4.0 * p.y), p.y * 3.5 + place.x));
    base *= 0.52 + 0.55 * ridge + 0.30 * noise(vec2(p.x * 6.0, p.y * 13.0));
    bump = vec3(0.5 * (ridge - 0.5), 0.0, 0.5 * (0.5 - ridge));
  }
  n = normalize(n + bump);
  float snow = m_Snow * smoothstep(0.35, 0.62, n.y + (surface == 19.0 ? 0.18 : 0.0) + 0.45 * (layeredNoise(place.xz * 4.0 + place.y) - 0.5))
      * (surface == 6.0 || surface == 9.0 || surface == 0.0 || surface == 7.0 || surface >= 10.0 && surface < 17.0 ? 0.0 : 1.0);
  if (surface == 18.0) { // (it slides off the ends of the needles)
    snow *= 1.0 - smoothstep(0.42, 0.62, p.y + 0.5 * (noise(place.xz * 9.0 + 4.0 * place.y) - 0.5));
  }
  base = mix(base, vec3(0.80, 0.85, 0.94), 0.9 * snow);
  base = mix(base, vec3(0.018, 0.015, 0.013) * (0.6 + noise(place.xy * 20.0)), charred);

  // (the light is made for the ground, which is darker)
  base *= 0.68;
  float facing = dot(n, m_ToSun);
  // (leaves and cloth let some light through)
  float thin = surface == 5.0 || surface == 9.0 || surface == 10.0 || surface == 17.0 || surface == 18.0 ? 0.35 : 0.0;
  float direct = max((facing + thin) / (1.0 + thin), 0.0) * cloudShadow(place.xz, g_Time);
  float below = mix(0.62, 1.0, smoothstep(-0.02, 0.16, height));
  vec3 light = m_SkyLight.rgb * below * (0.70 + 0.30 * n.y) + 0.10 * m_SunLight.rgb * below * (0.5 - 0.5 * n.y)
      + m_SunLight.rgb * direct;
  light *= stormShade(place.xz);
  light += flashLight(place, n);
  vec3 result = base * light;
  vec3 middle = normalize(m_ToSun + TO_EYE);
  result += shine * base * (0.25 + 2.6 * pow(max(dot(n, middle), 0.0), 24.0)) * light;
  result += glow * (1.0 - min(1.0, 1.6 * charred)) * (0.80 + 0.20 * sin(1.7 * g_Time + 3.0 * place.x + 2.0 * place.z));
  gl_FragColor = vec4(result, 1.0);
}
