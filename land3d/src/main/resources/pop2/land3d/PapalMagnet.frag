#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"
#import "pop2/land3d/Billboard.glsllib"

uniform float g_Time;

varying vec2 place;
flat in vec2 magnet;

const float TURN = 6.28319;

// What has been drawn so far, from the front to the back: its light, and how much of the land is still seen.
vec3 light = vec3(0.0);
float left = 1.0;

void cover(vec3 colour, float amount) {
  amount = clamp(amount, 0.0, 1.0);
  light += left * amount * colour;
  left *= 1.0 - amount;
}

float random(float number, float which) {
  return fract(43758.547 * sin(12.9898 * number + 78.233 * which));
}

vec2 toDirection(float angle) {
  return vec2(cos(angle), sin(angle));
}

#ifndef EVIL

// PapalMagnets.java
const float BALL = 0.25;

// A ray of light that gets thinner towards its end: how bright it is.
float getRay(vec2 p, float angle, float reach, float width) {
  vec2 direction = toDirection(angle);
  float along = dot(p, direction);
  float rest = 1.0 - along / reach;
  if (along <= 0.0 || rest <= 0.0) {
    return 0.0;
  }
  float across = (p.x * direction.y - p.y * direction.x) / (width * rest);
  return pow(rest, 0.6) * exp(-across * across);
}

float getRing(float away, float radius, float width) {
  float gap = (away - radius) / width;
  return exp(-gap * gap);
}

// A little star with four points.
float getStar(vec2 p, float size) {
  vec2 q = abs(p) / size;
  float points = max(1.0 - sqrt(q.x) - sqrt(q.y), 0.0);
  return points * points * 3.0 + 0.8 * exp(-24.0 * dot(q, q));
}

void draw() {
  vec2 p = place;
  float away = length(p);
  float angle = atan(p.y, p.x);

  // the ball: its fire wells up and turns
  if (away < BALL) {
    vec3 n = vec3(p, sqrt(BALL * BALL - away * away)) / BALL;
    vec2 skin = vec2(3.2 * atan(n.x, n.z) + 0.9 * g_Time, 4.2 * n.y);
    float slow = layeredNoise(skin + vec2(0.0, 0.25 * g_Time));
    float fine = layeredNoise(2.7 * skin - vec2(0.6 * g_Time, 0.4 * g_Time) + 3.0 * slow);
    float boil = smoothstep(0.25, 0.75, 0.5 * slow + 0.5 * fine);
    float beams = 0.5 + 0.5 * sin(9.0 * angle + 0.7 * g_Time + 3.0 * slow);
    vec3 fire = mix(vec3(0.95, 0.20, 0.012), vec3(1.8, 0.50, 0.040), boil);
    fire += vec3(0.7, 0.26, 0.03) * beams * (1.0 - n.z);
    fire += vec3(6.0, 4.2, 1.7) * pow(n.z, 13.0) * (0.75 + 0.5 * boil) + vec3(1.2, 0.46, 0.06) * pow(n.z, 3.0);
    fire += vec3(3.0, 1.4, 0.28) * pow(1.0 - n.z, 7.0);
    cover(fire, smoothstep(BALL, BALL - 0.012, away));
  }

  // the glow around it
  float beyond = max(away - BALL, 0.0);
  float breath = 0.92 + 0.08 * sin(2.1 * g_Time);
  float corona = 1.15 * exp(-beyond / 0.060) + 0.42 * exp(-beyond / 0.24) * (0.7 + 0.6 * layeredNoise(
      vec2(3.0 * cos(angle), 3.0 * sin(angle)) + 0.4 * g_Time));
  corona *= breath;

  float rays = 0.0;
  float core = 0.0;
  for (int index = 0; index < 8; index++) {
    float number = float(index);
    float pulse = 0.93 + 0.10 * sin(1.9 * g_Time + 2.4 * number);
    bool straight = index % 2 == 0;
    float reach = pulse * (straight ? 1.40 : 1.10);
    float here = getRay(p, number * TURN / 8.0, reach, straight ? 0.085 : 0.078);
    rays = max(rays, here);
    core = max(core, getRay(p, number * TURN / 8.0, 0.75 * reach, 0.022));
  }
  // (between them the thin ones, which turn)
  for (int index = 0; index < 18; index++) {
    float number = float(index);
    float pulse = 0.5 + 0.5 * sin((1.1 + random(number, 1.0)) * g_Time + 7.0 * number);
    float reach = 0.66 + 0.34 * random(number, 2.0) + 0.16 * pulse;
    rays = max(rays, (0.45 + 0.35 * pulse) * getRay(p, number * TURN / 18.0 + 0.10 * g_Time, reach, 0.040));
  }

  // rings: two that turn against each other, and waves that run outwards
  float edge = 0.0065 + 0.6 * fwidth(away);
  float rings = 0.55 * getRing(away, 0.47, edge) * (0.55 + 0.45 * smoothstep(-0.2, 0.2, sin(6.0 * angle + 0.8 * g_Time)));
  rings += 0.50 * getRing(away, 0.60, edge) * smoothstep(-0.5, 0.1, sin(5.0 * angle - 0.6 * g_Time));
  rings += 0.32 * getRing(away, 0.535, 0.030) * smoothstep(0.86, 0.95, cos(24.0 * angle + 1.2 * g_Time));
  for (int index = 0; index < 2; index++) {
    float age = fract(0.30 * g_Time + 0.5 * float(index));
    rings += 0.55 * (1.0 - age) * smoothstep(0.0, 0.15, age) * getRing(away, 0.26 + 0.75 * age, 0.010 + 0.022 * age);
  }

  float stars = 0.0;
  for (int index = 0; index < 11; index++) {
    float passed = (0.32 + 0.12 * random(float(index), 3.0)) * g_Time + 0.618 * float(index);
    float age = fract(passed);
    float number = float(index) + 13.0 * mod(floor(passed), 97.0);
    vec2 there = (0.45 + 0.62 * random(number, 4.0)) * toDirection(TURN * random(number, 5.0));
    there.y += 0.16 * age;
    stars += sin(3.14159 * age) * getStar(p - there, 0.050 + 0.055 * random(number, 6.0));
  }

  vec3 gold = vec3(2.4, 0.62, 0.045);
  vec3 white = vec3(5.0, 3.2, 1.05);
  cover(white, min(core + stars, 1.0));
  cover(gold, 0.92 * rays);
  cover(gold, 0.85 * rings);
  cover(mix(gold, white, clamp(corona - 0.35, 0.0, 1.0)), 0.95 * corona);
  float halo = exp(-2.9 * beyond) * (1.0 - smoothstep(0.95, 1.40, away));
  cover(vec3(1.9, 0.54, 0.045), 0.36 * halo * breath);
}

#else

// PapalMagnets.java
const float DISC_RADIUS = 1.02;
const float DISC_TILT = 0.80;
const float SPIN = 1.7;

const vec3 HOT = vec3(3.6, 0.62, 0.085);
const vec3 RED = vec3(1.55, 0.032, 0.016);
const vec3 DARK = vec3(0.028, 0.0035, 0.004);

float zigzag(float along, float seed) {
  float piece = floor(along);
  return mix(random(piece, seed), random(piece + 1.0, seed), along - piece) - 0.5;
}

// A stroke of lightning: x its core, y its glow.
vec2 getBolt(vec2 p, vec2 from, vec2 to, float seed, float width) {
  vec2 way = to - from;
  float reach = length(way);
  vec2 direction = way / reach;
  vec2 q = p - from;
  float along = dot(q, direction) / reach;
  float held = clamp(along, 0.0, 1.0);
  float bend = reach * (0.24 * zigzag(4.0 * held, seed) + 0.13 * zigzag(11.0 * held, seed + 0.37)
      + 0.05 * zigzag(27.0 * held, seed + 0.71));
  bend *= min(1.0, 5.0 * min(held, 1.0 - held));
  float across = q.x * direction.y - q.y * direction.x - bend;
  float away = length(vec2(0.72 * across, (along - held) * reach));
  float thick = width * (1.15 - 0.95 * held) * smoothstep(-0.02, 0.10, along);
  float soft = 0.5 * fwidth(place.x);
  return vec2(1.0 - smoothstep(thick - soft, thick + soft + 0.004, away), exp(-away / 0.036) * (1.1 - 0.6 * held));
}

void addBolt(inout vec2 bolts, vec2 p, vec2 from, vec2 to, float number, float width) {
  float passed = 1.9 * g_Time + 0.618 * number;
  float age = fract(passed);
  float seed = number + 0.013 * mod(floor(passed), 61.0);
  // (it flares up twice and is gone for a moment)
  float strength = smoothstep(0.0, 0.04, age) * (1.0 - smoothstep(0.55, 0.80, age));
  strength *= 0.65 + 0.35 * cos(26.0 * age);
  if (strength <= 0.0) {
    return;
  }
  vec2 side = vec2(to.y - from.y, from.x - to.x);
  vec2 goal = to + 0.35 * (random(seed, 1.0) - 0.5) * side;
  vec2 bolt = getBolt(p, from, goal, seed, width);
  // (a branch)
  vec2 fork = mix(from, goal, 0.45);
  vec2 twig = fork + 0.42 * (goal - from) + (random(seed, 2.0) < 0.5 ? -0.30 : 0.30) * side;
  bolt = max(bolt, 0.8 * getBolt(p, fork, twig, seed + 0.5, 0.55 * width));
  fork = mix(from, goal, 0.68);
  twig = fork + 0.30 * (goal - from) - (random(seed, 2.0) < 0.5 ? -0.26 : 0.26) * side;
  bolt = max(bolt, 0.8 * getBolt(p, fork, twig, seed + 0.8, 0.45 * width));
  bolts = max(bolts, strength * bolt);
}

// The whirl at the top, seen a little from below its edge: arms that wind into its glowing middle.
void drawDisc(vec2 p, float depth) {
  vec2 q = (p - vec2(0.0, 0.06 * depth)) / vec2(1.0, DISC_TILT) / (DISC_RADIUS * (1.0 - 0.10 * depth));
  float r = length(q);
  if (r > 1.25) {
    return;
  }
  float wound = atan(q.y, q.x) + 3.1 * log(r + 0.06) - (SPIN - 0.45 * depth) * g_Time + 2.0 * depth;
  vec2 around = toDirection(wound);
  float broad = layeredNoise(1.7 * around + vec2(1.4 * r + 5.0 * depth, 0.08 * g_Time));
  float fine = layeredNoise(5.2 * around + vec2(2.6 * r, 7.0 + 0.15 * g_Time + 3.0 * depth));
  float arms = 0.5 + 0.5 * sin(3.0 * wound + 5.0 * (broad - 0.5));
  float ragged = r + 0.75 * (0.55 * broad + 0.45 * fine - 0.5) - 0.13 * arms;
  float dense = 1.0 - smoothstep(0.62, 0.86, ragged);
  float strand = smoothstep(0.55, 0.74, 0.43 * arms + 0.57 * fine) * smoothstep(0.30, 0.62, fine);
  float middle = exp(-7.5 * r);
  vec3 colour = mix(DARK, RED, strand * clamp(0.22 + 0.95 * (1.0 - r), 0.0, 1.0));
  colour = mix(colour, HOT, clamp(1.35 * middle * (0.45 + 0.85 * arms), 0.0, 1.0));
  colour += vec3(6.0, 3.5, 1.15) * exp(-26.0 * r);
  // (thin between the arms, so that the land behind it is seen)
  float thick = max(mix(0.26, 0.66, strand), 0.95 * exp(-4.5 * r));
  cover(colour, dense * thick * (1.0 - 0.35 * depth));
}

void draw() {
  vec2 p = place;
  float ground = -TO_TOP.y * magnet.x;

  vec2 bolts = vec2(0.0);
  addBolt(bolts, p, vec2(-0.26, -0.50), vec2(-0.66, ground + 0.06), 1.0, 0.012);
  addBolt(bolts, p, vec2(0.26, -0.50), vec2(0.68, ground - 0.10), 2.0, 0.012);
  addBolt(bolts, p, vec2(-0.26, 0.12), vec2(-0.86, 0.66), 3.0, 0.011);
  addBolt(bolts, p, vec2(0.26, 0.12), vec2(0.86, 0.66), 4.0, 0.011);
  addBolt(bolts, p, vec2(-0.36, -0.10), vec2(-1.02, -0.02), 5.0, 0.010);
  addBolt(bolts, p, vec2(0.36, -0.06), vec2(1.04, 0.10), 6.0, 0.010);
  cover(vec3(7.0, 4.0, 3.3), bolts.x);
  cover(vec3(2.8, 0.070, 0.045), 0.80 * bolts.y);

  // embers that circle around it
  for (int index = 0; index < 16; index++) {
    float number = float(index);
    float passed = (0.8 + 0.7 * random(number, 2.0)) * g_Time + TURN * random(number, 3.0);
    float away = 0.55 + 0.55 * random(number, 1.0);
    vec2 there = vec2(away * cos(passed), DISC_TILT * away * sin(passed) + 0.05 * sin(3.0 * passed));
    vec2 q = p - there;
    vec2 along = normalize(vec2(-sin(passed), DISC_TILT * cos(passed)));
    float flake = length(vec2(dot(q, along) / 2.4, q.x * along.y - q.y * along.x));
    cover(vec3(3.4, 0.42, 0.05), 1.0 - smoothstep(0.006, 0.014, flake));
  }

  drawDisc(p, 0.0);
  drawDisc(p, 1.0);

  // rings around the whirl
  float edge = 0.006 + 0.6 * fwidth(p.x);
  vec2 q = p / vec2(1.0, 0.92);
  float around = atan(q.y, q.x);
  float gap = (length(q) - 0.92 - 0.02 * sin(2.0 * around + g_Time)) / edge;
  float rings = 0.50 * exp(-gap * gap) * smoothstep(-0.1, 0.7, sin(2.0 * around - 1.3 * g_Time));
  gap = (length(q) - 0.76) / edge;
  rings += 0.40 * exp(-gap * gap) * smoothstep(0.0, 0.8, sin(3.0 * around - 2.0 * g_Time));
  cover(vec3(2.1, 0.075, 0.035), 0.85 * rings);
  float glow = exp(-3.2 * max(length(p / vec2(1.0, 0.9)) - 0.45, 0.0)) * (1.0 - smoothstep(0.80, 1.18, length(p)));
  cover(vec3(0.40, 0.010, 0.008), 0.18 * glow);
}

#endif

void main() {
  draw();
  float alpha = (1.0 - left) * magnet.y;
#ifdef ONLY_DEPTH
  if (alpha < 0.6) {
    discard;
  }
#else
  if (alpha < 0.004) {
    discard;
  }
#endif
  gl_FragColor = vec4(light / max(1.0 - left, 0.004), alpha);
}
