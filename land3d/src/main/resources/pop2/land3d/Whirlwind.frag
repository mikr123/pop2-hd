#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"
#import "pop2/land3d/Billboard.glsllib"

uniform vec4 m_SunLight;
uniform vec4 m_SkyLight;
uniform vec3 m_ToSun;
uniform vec4 m_Dust;
uniform float g_Time;

varying vec3 place;
flat in vec4 whirl;
flat in float wet;

// Whirlwinds.java
const float HEIGHT = 3.1;
const float FOOT_RADIUS = 0.17;
const float TOP_RADIUS = 1.25;
const float WIDENING = 1.9;
const float SPIN = 3.2;

const float TURN = 6.28319;
// How many bands of cloud wind up around it.
const float BANDS = 3.0;
const float SHREDS = 3.0;
const float SHREDS_REACH = 0.85;
// The wreath of dust around its foot.
const float WREATH_RADIUS = 1.25;
const float WREATH_HEIGHT = 0.50;
#ifdef ONLY_DEPTH
const int STEPS = 24;
const float SHORTEST = 0.10;
#else
const int STEPS = 52;
const float SHORTEST = 0.055;
#endif

float flatNoise(vec2 p) {
  return textureLod(m_Noise, p / NOISE_VALUES, 0.6).g;
}

// Noise drawn out around the axis. It does not fit together after a turn: there one end is faded into the other.
float streaks(float angle, float across, float slope, float along) {
  float turned = fract(angle / TURN);
  float first = flatNoise(vec2(turned * along, across - slope * turned));
  float seam = smoothstep(0.80, 1.0, turned);
  if (seam > 0.0) {
    first = mix(first, flatNoise(vec2((turned - 1.0) * along, across - slope * (turned - 1.0))), seam);
  }
  return first;
}

void main() {
  float jitter = fract(52.9829 * fract(dot(gl_FragCoord.xy, vec2(0.06711, 0.00584))));
  const float REACH = 2.80;
  float way = -REACH + jitter * SHORTEST;
  float left = 1.0;
  vec3 light = vec3(0.0);
  float number = whirl.x;
  vec2 sun = normalize(m_ToSun.xz);
  vec3 torn = mix(m_Dust.rgb, vec3(0.50, 0.58, 0.61), wet);
  for (int index = 0; index < STEPS && way < REACH; index++) {
    vec3 p = place - TO_EYE * way;
    float high = p.y / HEIGHT;
    if (high < 0.0) { // (from here on it is below the ground)
      break;
    }
    if (high > 1.18) {
      way += max(SHORTEST, (p.y - 1.18 * HEIGHT) / TO_EYE.y);
      continue;
    }
    float bow = min(high, 1.0);
    vec2 axis = whirl.zw * bow * bow
        + 0.20 * sqrt(bow) * vec2(sin(1.3 * g_Time + 2.6 * high + number), cos(1.1 * g_Time + 3.1 * high + number));
    vec2 q = p.xz - axis * smoothstep(0.0, 0.25, bow);
    float r = length(q);
    float angle = atan(q.y, q.x) + SPIN * g_Time + number;
    float band = 0.5 + 0.5 * cos(BANDS * angle + 9.0 * p.y + 5.0 * (noise(vec2(1.7 * p.y - 0.5 * g_Time, number)) - 0.5));
    float radius = (FOOT_RADIUS + (TOP_RADIUS - FOOT_RADIUS) * pow(bow, WIDENING)) * (0.93 + 0.14 * band);
    float thick = mix(0.13, 0.34, bow);
    float beyond = r - radius;
    // The top has no rim: there the wall comes apart into shreds that are flung out, each farther along its way.
    float shredding = smoothstep(0.68, 1.02, high);
    float flung = beyond / SHREDS_REACH;
    bool shredded = shredding > 0.0 && flung > -0.35 && flung < 1.0;
    bool dusty = p.y < WREATH_HEIGHT && r < WREATH_RADIUS;
    bool filled = beyond < 0.0 && high < 0.25;
    float gap = abs(beyond) - thick;
    if (gap > 0.0 && !shredded && !dusty && !filled) {
      way += max(SHORTEST, 0.55 * min(gap, p.y < WREATH_HEIGHT + 0.6 || high > 0.35 ? 0.25 : 9.0));
      continue;
    }
    float broad = streaks(angle, 2.6 * p.y + 3.2 * r + number, 5.0, 5.0);
    float fine = streaks(angle, 8.0 * p.y + 9.0 * r + 7.0 * number, 9.0, 11.0);
    float pattern = 0.40 * broad + 0.26 * fine + 0.34 * band;

    // The wall: dense at the foot, bands with gaps between them farther up.
    float shell = filled ? 1.0 : clamp(1.0 - abs(beyond) / thick, 0.0, 1.0);
    float gaps = smoothstep(0.08, 0.40, high);
    float body = smoothstep(0.0, 0.55, shell)
        * mix(1.0, mix(0.16 * (1.0 - shredding), 1.0, smoothstep(0.38 + 0.12 * shredding, 0.62 + 0.12 * shredding, pattern)), gaps)
        * mix(1.25, 0.72, smoothstep(0.05, 0.50, high)) * (1.0 - smoothstep(0.90, 1.12, high + 0.5 * (broad - 0.5)));
    float loose = 0.0;
    if (shredded) {
      // (they trail behind the spinning: a spiral seen from above)
      float arm = 0.5 + 0.5 * cos(SHREDS * (angle + 2.3 * flung) + 1.6 * p.y + number);
      float level = (high - 0.90 - 0.10 * flung - 0.12 * (broad - 0.5)) / 0.17;
      loose = 0.62 * shredding * max(0.0, 1.0 - level * level) * smoothstep(-0.35, 0.0, flung)
          * smoothstep(0.50, 0.74, 0.44 * broad + 0.26 * fine + 0.36 * arm - 0.26 * max(flung, 0.0))
          * (1.0 - smoothstep(0.45, 1.0, flung));
    }
    float dust = 0.0;
    if (dusty) {
      // (it curls up at its outer edge)
      float away = r / WREATH_RADIUS;
      float whirled = streaks(angle * 0.5 + 1.5 * away, 5.0 * r + 3.0 * p.y - 0.9 * g_Time + number, 3.0, 7.0);
      float top = WREATH_HEIGHT * (0.30 + 0.70 * smoothstep(0.15, 0.70, away)) * (0.35 + 1.1 * whirled);
      dust = (1.0 - smoothstep(0.35 * top, top, p.y)) * smoothstep(0.43, 0.70, 0.7 * whirled + 0.3 * broad + 0.16 * (0.62 - away))
          * (1.0 - smoothstep(0.62, 1.0, away + 0.30 * (broad - 0.5)));
    }
    float here = (max(body, loose) + 0.70 * dust) * whirl.y;
    if (here > 0.01) {
      float passed = exp(-here * 14.0 * SHORTEST);
#ifndef ONLY_DEPTH
      vec2 outward = q / max(r, 0.01) * (beyond < 0.0 && high > 0.25 ? -0.6 : 1.0);
      float lit = 0.5 + 0.5 * dot(outward, sun);
      lit = mix(0.24, 1.0, lit * lit) * mix(0.70, 1.0, high);
      // (each strand is bright above and dark below)
      float above = streaks(angle, 2.6 * (p.y + 0.10) + 3.2 * r + number, 5.0, 5.0);
      lit *= mix(0.30, 1.20, smoothstep(0.34, 0.72, pattern)) * clamp(1.0 + 4.0 * (broad - above), 0.45, 1.5);
      vec3 stuff = mix(torn, vec3(0.46, 0.43, 0.40), smoothstep(0.10, 0.70, high));
      // (the loose dust lets the light through)
      float dustShare = clamp(0.70 * dust / max(here, 0.01), 0.0, 1.0);
      stuff = mix(stuff, 1.45 * torn, dustShare);
      lit = mix(lit, (0.25 + 0.75 * lit) * mix(0.60, 1.10, smoothstep(0.35, 0.65, broad)), dustShare);
      light += left * (1.0 - passed) * stuff * lit * (0.42 * m_SunLight.rgb + 0.75 * m_SkyLight.rgb);
#endif
      left *= passed;
      if (left < 0.03) {
        break;
      }
    }
    way += SHORTEST;
  }
  float alpha = 1.0 - left;
#ifdef ONLY_DEPTH
  if (alpha < 0.6) {
    discard;
  }
#else
  if (alpha < 0.004) {
    discard;
  }
#endif
  gl_FragColor = vec4(light / max(alpha, 0.004), alpha);
}
