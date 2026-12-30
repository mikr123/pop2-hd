#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"
#import "pop2/land3d/Billboard.glsllib"

uniform vec4 m_SunLight;
uniform vec4 m_SkyLight;
uniform vec3 m_ToSun;
uniform float g_Time;

varying vec3 place;
flat in vec4 cloud;

const int STEPS = 26;
const int LIGHT_STEPS = 3;
const float REACH = 1.3;
const float THICKNESS = 7.0;
// So much the densest cloud hides: the player has to see what goes on below, also through several clouds.
const float OPACITY = 0.36;
const float RELIEF = 1.15;

// (The layers jump from step to step: the card cannot find the right size of the texture by itself.)
float flatNoise(vec2 p) {
  return textureLod(m_Noise, mat2(0.8, 0.6, -0.6, 0.8) * p / NOISE_VALUES, 1.5).g;
}

// Noise in space, from two layers of the flat one.
float spaceNoise(vec3 p) {
  float layer = floor(p.y);
  float part = p.y - layer;
  part = part * part * (3.0 - 2.0 * part);
  float low = flatNoise(p.xz + layer * vec2(17.3, 9.1));
  float high = flatNoise(p.xz + (layer + 1.0) * vec2(17.3, 9.1));
  return mix(low, high, part);
}

float towards(vec3 p, vec3 middle, vec3 size) {
  return 1.0 - length((p - middle) / size);
}

// A flat base with towers above it, eaten away at the edges.
float density(vec3 p) {
  float number = cloud.x;
  float shape = towards(p, vec3(0.0, -0.10, 0.0), vec3(1.10, 0.36, 1.10));
  shape = max(shape, towards(p, vec3(0.18, 0.16, -0.12), vec3(0.62, 0.52, 0.62)));
  vec2 turned = vec2(cos(number), sin(number));
  shape = max(shape, towards(p, vec3(0.50 * turned.x, 0.08, 0.50 * turned.y), vec3(0.50, 0.42, 0.50)));
  shape = max(shape, towards(p, vec3(-0.52 * turned.x, 0.02, -0.48 * turned.y), vec3(0.52, 0.38, 0.52)));
  if (shape < -0.35) {
    return 0.0;
  }
  vec3 drift = vec3(g_Time * 0.05, -g_Time * 0.03, g_Time * 0.04);
  float billows = spaceNoise(p * 2.1 + number + drift);
  float base = smoothstep(-0.42, -0.24, p.y);
  return clamp(shape + 1.75 * (billows - 0.50) - 0.02, 0.0, 1.0) * base * cloud.y;
}

void main() {
  float jitter = fract(52.9829 * fract(dot(gl_FragCoord.xy, vec2(0.06711, 0.00584))));
  float step = 2.0 * REACH / float(STEPS);
  vec3 p = place + TO_EYE * (REACH - jitter * step);
  float left = 1.0;
  vec3 light = vec3(0.0);
  float silver = pow(max(dot(m_ToSun, -TO_EYE) * 0.5 + 0.5, 0.0), 2.0);
  for (int index = 0; index < STEPS; index++) {
    float here = density(p);
    if (here > 0.01) {
      float before = 0.0;
      for (int sun = 1; sun <= LIGHT_STEPS; sun++) {
        before += density(p + m_ToSun * 0.13 * float(sun));
      }
      float direct = exp(-1.35 * before) * (0.8 + 0.5 * silver);
      float high = clamp((p.y + 0.35) / 0.9, 0.0, 1.0);
      vec3 colour = 0.085 * m_SunLight.rgb * vec3(0.86, 0.96, 1.12) * direct * (0.25 + 0.75 * high)
          + m_SkyLight.rgb * vec3(0.44, 0.52, 0.64) * mix(0.02, 0.30, high);
      vec3 toFlash = p - vec3(0.0, -0.15, 0.0);
      colour += cloud.z * vec3(3.4, 2.0, 0.75) * exp(-7.0 * dot(toFlash, toFlash));
      float passed = exp(-here * THICKNESS * step * 2.0);
      light += left * (1.0 - passed) * colour;
      left *= passed;
      if (left < 0.02) {
        break;
      }
    }
    p -= TO_EYE * step;
  }
  float alpha = 1.0 - left;
  if (alpha < 0.004) {
    discard;
  }
  // (clear outlines and bright tops: they keep the shape of what one looks through)
  vec3 relief = light / alpha;
  relief *= RELIEF * (0.55 + 6.0 * dot(relief, vec3(0.3333)));
  gl_FragColor = vec4(relief, OPACITY * smoothstep(0.0, 0.75, alpha));
}
