#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"
#import "pop2/land3d/Area.glsllib"
#import "pop2/land3d/Volcanic.glsllib"
#import "pop2/land3d/Fault.glsllib"

uniform mat4 g_ViewProjectionMatrix;
uniform float g_Time;
uniform vec4 m_SunLight;
uniform vec4 m_SkyLight;
uniform vec4 m_Soil;

varying vec3 place;

// Along the ray of the eye, for each length downwards. (SceneCamera.TO_EYE: all rays are parallel.)
const vec3 RAY = vec3(-1.2247, -1.0, -1.2247);
const float DEPTH = 0.34;
const int STEPS = 12;
// So much narrower is the bottom, on each side.
const float LEAN = 0.075;

// How far a place in this depth is from the wall.
float getRoom(vec2 p, float part) {
  // (ledges)
  float ledge = 0.022 * (textureLod(m_Noise, vec2(6.0 * (p.x - p.y), 21.0 * part) / NOISE_VALUES, 0.0).r - 0.5);
  return getFault(p).x - LEAN * part + ledge * min(1.0, 5.0 * part);
}

void main() {
  keepToArea(place);
  vec2 fault = getFault(place.xz);
  if (fault.x <= 0.0) {
    discard;
  }
  float deep = DEPTH * mix(0.55, 1.0, fault.y);
  float part = 0.0;
  float room = fault.x;
  bool isWall = false;
  for (int step = 1; step <= STEPS; step++) {
    float next = float(step) / float(STEPS);
    float there = getRoom(place.xz + RAY.xz * deep * next, next);
    if (there < 0.0) {
      part = mix(part, next, room / max(room - there, 0.0001));
      isWall = true;
      break;
    }
    part = next;
    room = there;
  }
  vec3 met = place + RAY * deep * part;

  float flicker = 0.85 + 0.3 * noise(place.xz * 0.7 + g_Time * 0.9);
  float hot = smoothstep(0.30, 0.75, fault.y);
  vec3 colour;
  if (isWall) {
    float along = met.x - met.z;
    float layers = noise(vec2(along * 3.0, met.y * 34.0 + 1.5 * noise(met.xz * 5.0)));
    float grain = layeredNoise(vec2(along * 11.0, met.y * 19.0));
    vec3 slab = getBlock(vec2(along * 5.0 + 0.3 * grain, met.y * 8.0), 0.9);
    vec3 earth = m_Soil.rgb * (0.45 + 0.75 * layers) * (0.5 + 0.8 * grain);
    vec3 rock = vec3(0.075, 0.062, 0.056) * (0.4 + 0.9 * slab.y + 0.7 * grain) * mix(0.25, 1.0, smoothstep(0.0, 0.12, slab.x));
    colour = mix(earth, rock, smoothstep(0.08, 0.42, part + 0.35 * (layers - 0.5)));
    vec3 sky = m_SkyLight.rgb + 0.22 * m_SunLight.rgb;
    // (hardly any light gets into a narrow one)
    colour *= sky * mix(1.0, 0.30, part) * mix(0.30, 1.0, smoothstep(0.35, 0.90, fault.y));
    // (lit by the lava below)
    float lit = hot * pow(part, 3.0) * flicker;
    // (before it opens the lava only shines through here and there)
    float shine = smoothstep(0.50, 0.72, layeredNoise(met.xz * 1.3 + 0.10 * g_Time));
    colour *= mix(mix(1.0, 0.25, smoothstep(0.05, 0.40, part)), 1.0, hot);
    colour += vec3(0.42, 0.040, 0.003) * (0.10 + 0.90 * shine) * (1.0 - hot) * smoothstep(0.16, 0.75, part) * (0.5 + grain) * flicker;
    colour += (0.03 + 4.5 * rock) * vec3(1.6, 0.20, 0.014) * lit;
    colour += vec3(1.8, 0.22, 0.012) * hot * (1.0 - smoothstep(0.0, 0.06, slab.x)) * smoothstep(0.62, 1.0, part + 0.3 * (grain - 0.5));
  } else {
    vec2 p = met.xz;
    float pattern = runningLava(p, vec2(0.24, 0.17), g_Time);
    float inside = smoothstep(-0.01, 0.15, room);
    float heat = clamp(mix(0.22, 0.80, inside) * hot + 1.9 * (pattern - 0.5), 0.0, 1.0);
    colour = glowOf(heat) * flicker;
    vec3 crust = getBlock(p * 6.5 + 0.35 * vec2(pattern, noise(p * 4.0)) - 0.05 * g_Time * vec2(0.24, 0.17), 1.0);
    float covered = smoothstep(0.86, 0.72, inside + 0.75 * (crust.y - 0.5)) * smoothstep(0.03, 0.10, crust.x);
    colour = mix(colour, vec3(0.045, 0.034, 0.032) * (0.6 + 0.8 * crust.z) + 0.05 * glowOf(0.6), 0.92 * covered);
    colour = mix(vec3(0.012, 0.009, 0.008), colour, max(hot, 0.0));
  }
  gl_FragColor = vec4(colour * 1.5, 1.0);
  vec4 seen = g_ViewProjectionMatrix * vec4(met, 1.0);
  gl_FragDepth = 0.5 * seen.z / seen.w + 0.5;
}
