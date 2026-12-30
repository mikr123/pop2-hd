#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"

uniform float g_Time;

varying vec2 place;
flat in vec4 column;

const float TURN = 6.28319;
// How much higher a point is seen for each length that it is nearer to the eye (Billboard.TO_EYE).
const float RISE = 0.57735;

const float CORE = 0.24;
// FireBeams.SMOKE_HEIGHT
const float SMOKE_HEIGHT = 3.35;
const float SMOKE_RADIUS = 1.85;
const float SMOKE_THICKNESS = 0.11;
const float HOLE = 0.42;
const int SHELLS = 4;
const int SMOKE_STEPS = 9;

// What has been gathered from the eye on: the light, and how much of what lies behind still comes through.
vec3 light = vec3(0.0);
float left = 1.0;

float softNoise(vec2 p) {
  return textureLod(m_Noise, p / NOISE_VALUES, 0.5).r;
}

float layers(vec2 p) {
  return textureLod(m_Noise, p / NOISE_VALUES, 0.5).g;
}

void cover(vec3 colour, float alpha) {
  light += left * alpha * colour;
  left *= 1.0 - alpha;
}

// Light that hides nothing.
void shine(vec3 colour) {
  light += left * colour;
  left *= 1.0 - clamp(0.35 * colour.r, 0.0, 0.85);
}

vec3 flameColour(float heat) {
  vec3 colour = mix(vec3(0.85, 0.055, 0.006), vec3(2.7, 0.46, 0.025), smoothstep(0.0, 0.40, heat));
  colour = mix(colour, vec3(4.2, 1.55, 0.13), smoothstep(0.35, 0.75, heat));
  return mix(colour, vec3(5.6, 3.6, 1.05), smoothstep(0.75, 1.0, heat));
}

float highest() {
  return mix(2.3, 4.9, column.w);
}

// How wide it is at a height: it splashes apart at its foot, and a low one gets narrower.
float widen(float y) {
  return 1.0 + mix(0.9, 1.5, column.w) * exp(-4.5 * max(y, 0.0)) + mix(-0.20, 0.10, column.w) * y;
}

// One layer of flames that winds around the beam; side 1: the half that is turned to the eye, -1 the one behind.
void windFlames(int shell, float side) {
  float number = float(shell);
  float ragged = softNoise(vec2(place.x * 2.0 + 11.0 * number, place.y * 2.2 - 2.9 * g_Time + column.x));
  float radius = CORE * (1.05 + 0.40 * number) * widen(place.y) * (0.80 + 0.40 * ragged);
  float across = place.x / radius;
  if (abs(across) >= 1.0) {
    return;
  }
  float deep = side * radius * sqrt(1.0 - across * across);
  float y = place.y - RISE * deep;
  if (y < -0.03) {
    return;
  }
  float angle = atan(deep, place.x);
  float strands = 2.0 + mod(number, 2.0);
  float phase = strands * angle / TURN - (1.05 + 0.12 * number) * y
      + (1.05 - 0.13 * number) * g_Time + column.x + 0.37 * number;
  // (bent by noise in space, which fits together all around)
  vec2 at = vec2(place.x * 2.6 + 1.9 * deep, y * 1.7 - 2.3 * g_Time) + 7.0 * number;
  phase += 0.55 * (layers(at) - 0.5);
  float middle = abs(2.0 * fract(phase) - 1.0);
  float tongue = layers(vec2(at.x * 2.3 + 3.0 * phase, at.y * 1.1));
  float dense = 1.30 - 0.13 * number - 1.70 * middle - 1.5 * (0.62 - tongue);
  float ends = smoothstep(-0.03, 0.10, y) * (1.0 - smoothstep(0.70, 0.96, (y + 0.8 * ragged) / highest()))
      * smoothstep(0.0, 0.35, column.y * highest() - y);
  float alpha = smoothstep(0.10, 0.42, dense) * ends * column.z;
  float heat = clamp(0.95 * dense - 0.10 * number, 0.0, 1.0) * (side > 0.0 ? 1.0 : 0.75);
  // (in front of the beam they are thinner and darker than it)
  float before = side > 0.0 ? 1.0 - smoothstep(0.45, 1.0, abs(place.x) / (1.35 * CORE * widen(y))) : 0.0;
  alpha *= mix(1.0, smoothstep(0.35, 0.85, dense), before);
  cover(flameColour(heat * (1.0 - 0.40 * before)), 0.90 * alpha);
}

void drawBeam() {
  float y = place.y;
  float streak = softNoise(vec2(place.x * 9.0 + column.x, y * 0.9 - 4.5 * g_Time));
  float wide = CORE * widen(y) * (0.86 + 0.28 * streak) * (0.94 + 0.06 * sin(23.0 * g_Time));
  // (round at its foot, and at the front of the fire that shoots up)
  float foot = y < 0.0 ? length(vec2(place.x / wide, y / 0.30)) : abs(place.x) / wide;
  float part = (y + 0.5 * streak) / highest();
  float ends = (1.0 - smoothstep(mix(0.18, 0.71, column.w), mix(0.75, 1.0, column.w), part))
      * smoothstep(0.0, 0.35, column.y * highest() - y);
  float body = (1.0 - smoothstep(0.55, 1.15, foot)) * ends * column.z;
  float outer = smoothstep(0.25, 0.90, foot + 0.35 * (streak - 0.5) + (1.0 - column.w) * 0.45 * max(y, 0.0));
  vec3 colour = mix(vec3(6.0, 4.6, 1.9), vec3(3.9, 1.25, 0.10), outer);
  cover(colour, body);
}

// A thin circle of fire around the beam, slightly tilted; near: the half in front of the beam.
void drawRing(float height, float radius, float tilt, float speed, bool near) {
  float deep = (place.y - height - tilt * place.x) / RISE;
  if (deep > 0.0 != near || column.y * highest() < height) {
    return;
  }
  vec2 q = vec2(place.x, deep);
  float away = length(q);
  float beyond = away - radius * (1.0 + 0.04 * sin(3.0 * g_Time + height));
  if (abs(beyond) > 0.22) {
    return;
  }
  float turn = -speed * g_Time;
  vec2 along = mat2(cos(turn), -sin(turn), sin(turn), cos(turn)) * q / away;
  float strands = layers(along * 2.4 + vec2(9.0 * beyond, height));
  float open = 0.35 + 0.65 * smoothstep(-0.9, 0.5, along.x + 0.5 * along.y);
  float thin = exp(-pow((beyond + 0.10 * (strands - 0.5)) / 0.034, 2.0));
  float second = exp(-pow((beyond - 0.085 * along.y) / 0.024, 2.0));
  float glow = 0.13 * exp(-pow(beyond / 0.085, 2.0));
  float strong = (thin + 0.7 * second * smoothstep(0.35, 0.6, strands) + glow) * open * column.z;
  shine(vec3(3.6, 1.25, 0.17) * strong);
}

// Smoke that circles around the beam, lit by it. The ray is followed through its layer, in one half of it.
void drawSmoke(bool near) {
  float grown = smoothstep(0.55, 1.0, column.y) * column.z;
  float first = (place.y - SMOKE_HEIGHT + SMOKE_THICKNESS) / RISE;
  float last = (place.y - SMOKE_HEIGHT - SMOKE_THICKNESS) / RISE;
  if (grown <= 0.0 || abs(place.x) > SMOKE_RADIUS || last > SMOKE_RADIUS || first < -SMOKE_RADIUS) {
    return;
  }
  float jitter = fract(52.9829 * fract(dot(gl_FragCoord.xy, vec2(0.06711, 0.00584))));
  float stride = (first - last) / float(SMOKE_STEPS);
  for (int index = 0; index < SMOKE_STEPS; index++) {
    float deep = first - (float(index) + jitter) * stride;
    if (deep > 0.0 != near) {
      continue;
    }
    vec2 q = vec2(place.x, deep);
    float away = length(q);
    if (away > SMOKE_RADIUS || away < 0.6 * HOLE) {
      continue;
    }
    float high = (place.y - RISE * deep - SMOKE_HEIGHT) / SMOKE_THICKNESS;
    // (inner parts turn faster: the pattern is wound up into arms, and fades into a fresh one before they get too thin)
    float age = fract(0.11 * g_Time + column.x);
    float other = fract(age + 0.5);
    float spin = 0.9 * g_Time + 1.9 / (away + 0.25);
    vec4 turns = vec4(cos(spin + 2.2 * age / (away + 0.3)), sin(spin + 2.2 * age / (away + 0.3)),
        cos(spin + 2.2 * other / (away + 0.3)), sin(spin + 2.2 * other / (away + 0.3)));
    vec2 one = vec2(turns.x * q.x - turns.y * q.y, turns.y * q.x + turns.x * q.y);
    vec2 two = vec2(turns.z * q.x - turns.w * q.y, turns.w * q.x + turns.z * q.y);
    float billows = mix(layers(one * 3.9 + 0.5 * high), layers(two * 3.9 + 0.5 * high + 5.0), abs(2.0 * age - 1.0));
    float part = away / SMOKE_RADIUS;
    float shape = min(smoothstep(0.6 * HOLE, 1.3 * HOLE, away), 1.0 - smoothstep(0.50, 1.0, part));
    float arms = 0.5 + 0.5 * sin(3.0 * atan(q.y, q.x) + 7.0 * log(away) + 2.6 * g_Time + 6.0 * (billows - 0.5));
    float here = clamp(shape * (1.0 - 0.8 * high * high) + 2.4 * (billows - 0.55) + 1.25 * (arms - 0.60), 0.0, 1.0)
        * smoothstep(0.0, 0.25, shape);
    if (here <= 0.0) {
      continue;
    }
    float warm = exp(-4.2 * max(away - HOLE, 0.0));
    vec3 colour = mix(vec3(0.010, 0.008, 0.008), vec3(0.30, 0.20, 0.155), arms * arms * billows + 0.20 * high);
    colour += vec3(3.4, 0.80, 0.060) * warm * arms * arms * (0.3 + 1.3 * billows);
    colour += vec3(1.10, 0.17, 0.014) * exp(-1.6 * away) * arms * arms * arms;
    cover(colour, (1.0 - exp(-24.0 * here * stride)) * 0.92 * grown);
  }
}

// Strokes that run around the beam, each for a moment.
void drawStrokes() {
  float moment = floor(9.0 * g_Time + column.x);
  for (int stroke = 0; stroke < 3; stroke++) {
    float number = float(stroke);
    vec3 chance = fract(sin(vec3(12.9898, 78.233, 39.346) * (moment + 17.0 * number)) * 43758.5453);
    float start = 0.5 + 2.6 * chance.x;
    float part = (place.y - start) / (0.6 + 0.7 * chance.y);
    if (part <= 0.0 || part >= 1.0 || place.y > column.y * highest()) {
      continue;
    }
    float side = chance.z < 0.5 ? -1.0 : 1.0;
    float jag = softNoise(vec2(place.y * 7.0, 31.0 * chance.z))
        + 0.45 * softNoise(vec2(place.y * 21.0, 47.0 * chance.z));
    float x = side * (0.36 + 0.17 * sin(3.1 * part + 5.0 * chance.y)) + 0.34 * (jag - 0.72);
    float gap = abs(place.x - x);
    float bright = exp(-pow(gap / 0.011, 2.0)) + 0.10 * exp(-gap / 0.035);
    shine(vec3(5.0, 3.1, 0.9) * bright * sin(3.14159 * part) * column.z);
  }
}

void main() {
#ifndef ONLY_DEPTH
  bool high = column.w > 0.5;
  if (high) {
    drawSmoke(true);
    drawStrokes();
    drawRing(2.45, 0.92, -0.05, 2.1, true);
    drawRing(1.45, 0.68, 0.07, 2.9, true);
  }
#endif
  for (int shell = SHELLS - 1; shell >= 0; shell--) {
    windFlames(shell, 1.0);
  }
  drawBeam();
#ifndef ONLY_DEPTH
  for (int shell = 1; shell < SHELLS; shell++) {
    windFlames(shell, -1.0);
  }
  if (high) {
    drawRing(1.45, 0.68, 0.07, 2.9, false);
    drawRing(2.45, 0.92, -0.05, 2.1, false);
    drawSmoke(false);
  }
  float beside = max(abs(place.x) - CORE, 0.0);
  float halo = exp(-3.6 * beside) * smoothstep(-0.55, 0.3, place.y)
      * (1.0 - smoothstep(0.53, 0.94, place.y / highest()))
      * (1.0 - smoothstep(1.2, 1.9, abs(place.x))) * smoothstep(0.0, 0.5, column.y * highest() - place.y);
  cover(vec3(1.9, 0.42, 0.04), mix(0.16, 0.34, column.w) * halo * column.z);
#endif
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
