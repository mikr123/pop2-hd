#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"
#import "pop2/land3d/Sunlight.glsllib"
#import "pop2/land3d/Film.glsllib"
#import "pop2/land3d/Area.glsllib"
#import "pop2/land3d/Blocks.glsllib"
#import "pop2/land3d/Volcanic.glsllib"
#import "pop2/land3d/Whirlpool.glsllib"
#import "pop2/land3d/WaveTrail.glsllib"
#import "pop2/land3d/Wind.glsllib"

uniform vec4 m_Water;
uniform vec4 m_Shallow;
uniform vec4 m_Deep;
uniform float m_Murk;
uniform float m_Foam;
// WorldLook.getSpume
uniform vec4 m_Spume;
uniform vec3 m_ToSun;
uniform float g_Time;

varying vec3 place;
varying float ground;

#ifdef LAYERED
uniform vec4 m_ShoreWater;
uniform vec4 m_MiddleWater;
uniform vec4 m_DeepWater;

// (Layers.glsllib)
varying vec4 layer;

// Deep water is darker, by steps as the floor below it.
vec3 getLayeredWater(float depth) {
  vec3 colour = mix(m_ShoreWater.rgb, m_MiddleWater.rgb, smoothstep(0.08, 0.43, depth));
  return mix(colour, m_DeepWater.rgb, smoothstep(0.33, 0.90, depth));
}
#endif

// Towards SceneCamera.
const vec3 TO_EYE = vec3(0.6124, 0.5, 0.6124);

float waves(vec2 p) {
  return 0.6 * layeredNoise(p * 1.1 + vec2(g_Time * 0.16, g_Time * 0.10))
      + 0.4 * layeredNoise(p * 2.7 - vec2(g_Time * 0.15, -g_Time * 0.21));
}

// The water of a whirlpool, given what the sea around it looks like there.
vec3 colourPool(vec3 sea, vec3 deepSea, vec4 pool, vec3 met, float clouds, float share) {
  float away = max(length(met.xy), 0.02);
  vec2 way = met.xy / away;
  vec2 streaks = poolStreaks(met.xy, away, pool.w, g_Time);
  vec2 farther = poolStreaks(met.xy * 1.05, away * 1.05, pool.w, g_Time);
  const float STEP = 0.02;
  float slope = (poolDepth(away, pool.z) - poolDepth(away + STEP, pool.z)) / STEP;
  slope -= dot(farther - streaks, vec2(1.6, 0.9)) * min(1.0, 2.5 * away);
  vec3 up = normalize(vec3(-way.x * slope, 1.0, -way.y * slope));

  float sunk = met.z / POOL_DEPTH;
  float light = 0.42 + 0.95 * clouds * max(dot(up, m_ToSun), 0.0);
  vec3 body = mix(deepSea + 0.22 * m_Shallow.rgb, 0.80 * sea, mix(0.45, 1.0, smoothstep(0.25, 0.95, away / POOL_RADIUS)));
  // (thin water between the arms lets light through)
  body += 0.50 * m_Shallow.rgb * smoothstep(0.42, 0.72, streaks.x) * (1.0 - smoothstep(0.1, 0.5, sunk));
  vec3 colour = body * light * 1.35;
  colour += m_SkyLight.rgb * pow(1.0 - max(dot(up, TO_EYE), 0.0), 3.0) * 0.18;
  colour *= mix(1.0, 0.03, smoothstep(0.08, 0.60, sunk));

  float ring = exp(-pow((away - 0.85) / 0.42, 2.0));
  float arms = 0.62 * streaks.x + 0.38 * streaks.y + 0.075 * ring - 0.05 * smoothstep(1.2, POOL_RADIUS, away);
  // (torn by a pattern that turns with the water)
  float torn = poolFoam(met.xy, away, pool.w, g_Time);
  float froth = smoothstep(0.50, 0.80, arms + 0.62 * (torn - 0.5) + 0.22 * (streaks.y - 0.5));
  froth += 0.45 * smoothstep(0.58, 0.76, streaks.y + 0.40 * (torn - 0.5));
  froth = mix(0.42, 1.0, m_Foam) * clamp(froth, 0.0, 1.0) * mix(0.92, 0.05, smoothstep(0.04, 0.36, sunk));
  // (thick foam is bright, and the water shows through thin foam)
  colour = mix(colour, m_Spume.rgb * (0.34 + 0.72 * light) * mix(0.62, 1.05, froth) * mix(1.0, 0.25, sunk), froth);

  // Mist that hangs in the depth.
  float drift = 0.55 * g_Time + pool.w * 6.0;
  vec2 hung = mat2(cos(drift), sin(drift), -sin(drift), cos(drift)) * met.xy;
  float mist = 0.6 * layeredNoise(hung * 2.6 + vec2(0.0, 0.5 * g_Time)) + 0.4 * layeredNoise(hung * 6.5 - vec2(0.4 * g_Time, 0.0));
  colour = mix(colour, m_Spume.rgb * (0.30 + 0.35 * clouds), 0.36 * smoothstep(0.38, 0.74, mist) * smoothstep(0.06, 0.40, sunk));
  return mix(sea, colour, share);
}

void main() {
  keepToArea(place);
  float depth = place.y - ground;
  if (depth < 0.0) {
    discard;
  }
  // (at the side of the board the waves of its edge would only make stripes)
  vec2 p = place.y < 0.0 ? vec2(0.0) : place.xz;
  const float STEP = 0.05;
  float here = waves(p);
  vec2 lean = vec2(waves(p + vec2(STEP, 0.0)) - here, waves(p + vec2(0.0, STEP)) - here) / STEP;
#ifdef LAYERED
  lean *= 0.4;
#endif
  vec3 up = normalize(vec3(-lean.x * 0.17, 1.0, -lean.y * 0.17));
  float clouds = cloudShadow(p, g_Time);

  vec3 shallow = m_Water.rgb * 0.8 + m_Shallow.rgb;
  vec3 deep = m_Water.rgb * vec3(0.4, 0.62, 0.42) + m_Deep.rgb;
  float murk = 1.0 - exp(-depth * m_Murk);
  vec3 colour = mix(shallow, deep, smoothstep(0.05, 0.85, depth))
      * (0.55 + 0.75 * clouds * max(dot(up, m_ToSun), 0.0) * 1.6);
  float mirror = pow(1.0 - max(dot(up, TO_EYE), 0.0), 3.0);
#ifdef LAYERED
  // (at the side of the board one looks into the water, not down on it)
  colour = getLayeredWater(place.y < 0.0 ? 0.52 : depth)
      * (0.63 + 0.46 * clouds * max(dot(up, m_ToSun), 0.0) * m_SunLight.rgb);
  mirror *= 0.3;
  murk = max(murk, 0.86);
#endif
  colour += m_SkyLight.rgb * mirror * 0.4;
  float glint = pow(max(dot(up, normalize(m_ToSun + TO_EYE)), 0.0), 160.0);
  colour += m_SunLight.rgb * glint * 0.35 * clouds;

  // Foam: a seam at the shore and lines of surf that run towards it.
  float froth = layeredNoise(p * 7.0 + vec2(g_Time * 0.25, -g_Time * 0.2));
  float swash = 0.030 + 0.018 * sin(g_Time * 1.3 + 5.0 * noise(p * 0.8));
  float seam = 1.0 - smoothstep(swash * 0.4, swash + 0.05 * froth, depth);
  float surf = sin(depth * 46.0 + g_Time * 1.5 + 5.0 * noise(p * 1.3));
  float lines = smoothstep(0.80, 1.0, surf) * smoothstep(0.42, 0.62, froth) * (1.0 - smoothstep(0.10, 0.24, depth));
  float foam = m_Foam * clamp(seam * (0.55 + 0.6 * froth) + 0.7 * lines, 0.0, 1.0);
#ifdef LAYERED
  const float FIRST_LAYER = 0.20;
  float toShore = (0.5 - layer.x) / max(layer.y, 0.02);
  float reach = 0.055 + 0.030 * sin(g_Time * 1.3 + 5.0 * noise(p * 0.8));
  bool atShore = depth < FIRST_LAYER && place.y >= 0.0;
  foam = atShore ? mix(0.5, 0.9, m_Foam) * (1.0 - smoothstep(reach, reach + 0.03, toShore)) : 0.0;
#endif
  vec2 storm = place.y < 0.0 ? vec2(0.0) : windAt(p);
  float force = length(storm);
  if (force > 0.0) { // (the wind tears the crests of short waves into streaks)
    vec2 ahead = storm / force;
    vec2 q = vec2(dot(p, ahead), dot(p, vec2(-ahead.y, ahead.x)));
    float gust = layeredNoise(vec2(0.40 * q.x - 2.2 * g_Time, 0.22 * q.y));
    float streak = layeredNoise(vec2(0.70 * q.x - 1.6 * g_Time, 6.0 * q.y));
    float crest = layeredNoise(vec2(4.2 * q.x - 2.9 * g_Time, 1.5 * q.y));
    float torn = 0.42 * smoothstep(0.50, 0.72, streak) * smoothstep(0.40, 0.62, gust) * (0.4 + 0.6 * froth)
        + 0.80 * smoothstep(0.60, 0.72, crest) * smoothstep(0.46, 0.62, froth) * smoothstep(0.36, 0.56, gust);
    foam = max(foam, mix(0.6, 0.85, m_Foam) * min(force, 1.0) * clamp(torn, 0.0, 1.0));
  }
  float left = place.y < 0.0 ? 0.0 : getWaveTrail(p).x;
  vec3 white = vec3(0.80, 0.82, 0.78);
  if (left > 0.0) {
    // (at the shore the water boils)
    float boiling = left * (1.0 - smoothstep(0.08, 0.42, depth)) * smoothstep(0.36, 0.58, froth);
    foam = max(foam, mix(0.55, 1.0, m_Foam) * max(getLace(p, left, g_Time) * (0.55 + 0.6 * froth), boiling));
    white = m_Spume.rgb * 0.95;
  }
  float sloping;
  vec4 volcanic = place.y < 0.0 ? vec4(0.0) : getVolcanic(p, sloping);
  if (volcanic.a > 0.0) { // (waves break on basalt)
    float beat = 0.75 + 0.25 * sin(1.1 * g_Time + 4.0 * noise(p * 0.7));
    float breaking = smoothstep(0.26, 0.66, volcanic.a * beat + 0.80 * (froth - 0.5));
    foam = max(foam, mix(0.5, 0.95, m_Foam) * max(0.95 * breaking, 0.9 * getLace(1.6 * p, min(1.0, 1.5 * volcanic.a) * beat, g_Time)));
  }
  float heated = volcanic.b;
  if (heated > 0.0) { // (it boils beside hot rock)
    float bubbling = layeredNoise(p * 5.0 + vec2(0.9 * g_Time, -0.7 * g_Time)) + 0.5 * (layeredNoise(p * 11.0 - 1.6 * g_Time) - 0.5);
    foam = max(foam, mix(0.55, 0.95, m_Foam) * smoothstep(0.10, 0.45, heated) * smoothstep(0.42, 0.72, bubbling));
  }
  colour = mix(colour, white * (0.45 + 0.75 * clouds), foam);
  vec4 pool = place.y < 0.0 ? vec4(0.0) : findPool(p);
  float pooled = 0.0;
  if (pool.z > 0.0) {
    pooled = pool.z * (1.0 - smoothstep(0.50, 1.0, distance(p, pool.xy) / POOL_RADIUS));
    colour = colourPool(colour, deep, pool, enterPool(p, pool), clouds, pooled);
  }
  colour *= stormShade(p);
  colour += (0.05 + colour) * flashLight(place, up);
  colour += vec3(1.1, 0.20, 0.02) * heated * (0.35 + 0.9 * here);
  // What the original draws on the water.
  vec4 special = getSpecialGround(place, place.xz + (froth - 0.5) * 0.25);
  float cover = place.y < 0.0 ? 0.0 : 0.85 * special.a;
  colour = mix(colour, special.rgb, cover);
  gl_FragColor = vec4(colour, max(max(0.12 + 0.86 * murk, foam * 0.9), max(cover, pooled)));
}
