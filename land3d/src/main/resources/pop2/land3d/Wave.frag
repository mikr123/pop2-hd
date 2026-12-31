#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"
#import "pop2/land3d/WaveArches.glsllib"
#import "pop2/land3d/Sunlight.glsllib"
#import "pop2/land3d/Area.glsllib"

uniform vec4 m_Water;
uniform vec4 m_Shallow;
uniform vec4 m_Deep;
uniform float m_Murk;
uniform float m_Foam;
// WorldLook.getSpume
uniform vec4 m_Spume;
uniform vec3 m_ToSun;
uniform float g_Time;
uniform float m_WaveTime;

varying vec3 place;
varying vec3 normal;
varying vec4 form;
varying vec2 at;
varying float plunge;
varying float down;
flat in float row;

// Towards SceneCamera.
const vec3 TO_EYE = vec3(0.6124, 0.5, 0.6124);

// Thin lines where the noise is in its middle.
float findLines(vec2 p) {
  return 1.0 - abs(2.0 * layeredNoise(p) - 1.0);
}

// Foam from coarse to fine: billows, grains, large clumps, crumbs.
vec4 findFoam(vec2 p) {
  return vec4(
      layeredNoise(p * 4.2 + vec2(g_Time * 0.6, -g_Time * 0.5)), layeredNoise(p * 11.0 + g_Time * 0.4),
      layeredNoise(p * 2.1 + vec2(17.0, -0.3 * g_Time)), layeredNoise(p * 19.0 - vec2(0.0, g_Time)));
}

void main() {
  keepToArea(place);
  // (BreakerMesh, in its 13 parts: crest at 5, tip of the lip at 7, hollow at 10, foot at 12)
  float along = form.x;
  float high = form.y;
  float topple = form.z;
  float beside = at.x;
  vec3 up = normalize(normal);
  if (dot(up, TO_EYE) < 0.0) {
    up = -up;
  }
  float front = smoothstep(0.40, 0.52, along);
  float foot = smoothstep(0.87, 0.96, along);
  float low = smoothstep(0.78, 0.88, along);

  // The water is drawn up the face in long curved strands; the back has the short waves of the sea.
  // (they spread like a fan from the top of the arch, more to the one side than to the other)
  float arch = findArch(beside, row, m_WaveTime);
  float fallen = (along - 0.72) * 5.5;
  float curved = (0.9 * arch - 0.75) * (1.0 - arch * arch) * fallen * (0.35 + 0.65 * abs(fallen));
  float plain = 0.55 * (along - 0.62) * (0.6 + 0.8 * noise(vec2(beside * 0.6, 3.0)));
  float bent = beside + mix(plain, -curved, smoothstep(0.42, 0.60, along));
  float strands = layeredNoise(vec2(bent * 4.5, along * 2.6 + g_Time * 0.55));
  float fineStrands = layeredNoise(vec2(bent * 13.0, along * 4.2 + g_Time * 0.85));
  vec2 sea = place.xz + 0.25 * vec2(noise(place.xz * 1.1 + 5.0), noise(place.xz * 1.1 + 25.0));
  float chop = layeredNoise(sea * 1.5 + vec2(0.10, -0.08) * g_Time);
  float ripples = layeredNoise(sea * 4.6 - vec2(0.16, 0.12) * g_Time);
  float bump = mix(0.65 * chop + 0.35 * ripples, 0.6 * strands + 0.4 * fineStrands, front);
  vec2 lean = clamp(mix(3.0, 1.5, front) * vec2(dFdx(bump) + dFdy(bump), dFdy(bump) - dFdx(bump)), -0.55, 0.55);
  up = normalize(up + (1.0 - low) * vec3(lean.x, 0.0, lean.y));

  float clouds = cloudShadow(place.xz, g_Time);
  float sun = max(dot(up, m_ToSun), 0.0) * clouds;
  vec3 deep = m_Water.rgb * vec3(0.40, 0.66, 0.50) + m_Deep.rgb;
  vec3 middle = m_Water.rgb * 0.62 + 0.45 * m_Shallow.rgb;
  // (light through sea water is emerald; blue and muddy water keep their colour)
  float emerald = smoothstep(0.85, 1.05, m_Shallow.g / max(m_Shallow.b, 0.001)) * smoothstep(0.25, 0.8, m_Foam);
  deep = mix(deep, dot(deep, vec3(0.2, 0.5, 0.3)) * vec3(0.42, 1.12, 1.22), 0.65 * emerald);
  middle = mix(middle, dot(middle, vec3(0.2, 0.5, 0.3)) * vec3(0.45, 1.25, 1.12), 0.65 * emerald);
  vec3 colour = mix(deep, middle, (1.0 - front) * smoothstep(0.35, 1.0, high) * (0.35 + 0.65 * chop) + 0.35 * front)
      * (0.48 + 1.05 * sun);
  // Light falls through the thin wall of the breaking wave: it glows most in the hollow below the lip.
  float wall = front * (1.0 - smoothstep(0.78, 0.93, along)) * smoothstep(0.02, 0.42, high) * (1.0 - 0.6 * plunge);
  vec3 lit = 1.5 * m_Shallow.rgb + 0.45 * m_Water.rgb;
  lit = mix(lit, dot(lit, vec3(0.2, 0.5, 0.3)) * vec3(0.42, 1.42, 1.02), 0.8 * emerald);
  colour += lit * wall * (0.28 + 0.98 * topple) * (0.35 + 0.90 * strands) * (0.45 + 0.55 * clouds);
  colour += lit * (1.0 - front) * smoothstep(0.55, 1.0, high) * (0.22 + 0.34 * topple) * clouds * (0.2 + 1.1 * strands);
  // (deep in the vault, beside the falls, it is dark)
  float vault = front * (1.0 - foot) * topple;
  colour *= 1.0 - 0.45 * vault * smoothstep(0.35, 0.85, abs(arch + 0.15)) * (1.0 - plunge);
  colour += 0.35 * lit * vault * wall * (1.0 - smoothstep(0.0, 0.6, abs(arch))) * clouds;
  colour *= 1.0 - 0.35 * smoothstep(0.76, 0.90, along) * (1.0 - foot);
  colour += m_SkyLight.rgb * pow(1.0 - abs(dot(up, TO_EYE)), 3.0) * 0.40 * (1.0 - low);
  colour += m_SunLight.rgb * pow(max(dot(up, normalize(m_ToSun + TO_EYE)), 0.0), 70.0) * 0.10 * clouds * (1.0 - front);

  // Foam lies on the map where the water is flat, and on the skin of the wave where the map would draw it out to
  // threads. (The patterns are mixed, not their coordinates, which would squeeze them between the two.)
  float steep = smoothstep(0.36, 0.42, along) * (1.0 - foot);
  vec2 skin = vec2(beside, down - 0.35 * g_Time);
  vec4 flatFoam = findFoam(place.xz);
  vec4 skinFoam = findFoam(skin);
  vec4 foam = mix(flatFoam, skinFoam, steep);
  float boiling = foam.x;
  float grains = foam.y;
  float clumps = foam.z;
  // Foam: a thick torn comb on the lip, strands that it leaves on the wall, a boiling foot, drifting threads behind.
  float ragged = 0.55 * layeredNoise(vec2(beside * 2.6, 0.7 * g_Time)) + 0.45 * layeredNoise(vec2(beside * 7.5, 1.3 * g_Time + 9.0));
  float combStart = 0.40 + 0.105 * topple - 0.07 * smoothstep(0.35, 0.65, ragged) - 0.06 * plunge;
  float combEnd = 0.45 + 0.13 * topple + 0.06 * (ragged - 0.4) + 0.11 * plunge;
  float comb = smoothstep(combStart - 0.07, combStart + 0.03, along) * (1.0 - smoothstep(combEnd - 0.02, combEnd + 0.09, along));
  // (eaten away by the noise from its edges, not faded)
  float crumbs = 0.40 * boiling + 0.35 * grains + 0.25 * foam.w;
  float froth = smoothstep(0.0, 0.24, comb * (0.95 + 0.15 * topple + 0.12 * plunge) + 2.4 * (crumbs - 0.5) + (0.7 - 0.5 * plunge) * (clumps - 0.5) - 0.56);
  float lines = smoothstep(0.88, 1.0, findLines(vec2(bent * 2.6, along * 2.0 + g_Time * 0.45)));
  lines = max(lines, 0.7 * smoothstep(0.90, 1.0, findLines(vec2(bent * 6.0 + 3.0, along * 3.0 + g_Time * 0.6))));
  froth = max(froth, 0.62 * front * (1.0 - foot) * lines);
  froth = max(froth, foot * smoothstep(0.42 - 0.16 * plunge, 0.60 - 0.12 * plunge, 0.6 * boiling + 0.4 * grains));
  float patches = smoothstep(0.42, 0.62, layeredNoise(sea * 0.8 + 13.0));
  // (drawn up the back, too)
  float drawn = bent + 0.35 * chop;
  // (white arcs over the glowing crest)
  float arcs = smoothstep(0.86, 1.0, findLines(vec2(bent * 4.5 + 11.0, along * 3.0 - 0.3 * g_Time)));
  froth = max(froth, 0.6 * (1.0 - front) * smoothstep(0.6, 0.95, high) * topple * arcs);
  float threads = smoothstep(0.90, 1.0, findLines(vec2(drawn * 2.4 + 3.0, along * 7.0 - 0.25 * g_Time)));
  threads = max(threads, 0.8 * smoothstep(0.92, 1.0, findLines(vec2(drawn * 5.5 + 7.0, along * 13.0 - 0.3 * g_Time))));
  froth = max(froth, (1.0 - front) * threads * (0.10 + 0.50 * patches));
  froth = max(froth, form.w * smoothstep(0.30, 0.55, boiling));
  froth *= mix(0.65, 1.0, m_Foam);
  // (billows, lit from the side; their hollows have the colour of the water)
  float billow = 0.6 * boiling + 0.4 * grains;
  float slant = clamp(9.0 * (dFdx(billow) - dFdy(billow)), -0.35, 0.35);
  float relief = clamp(0.60 + slant + 2.6 * (billow - 0.5) + 2.0 * (clumps - 0.5) - 0.40 * smoothstep(0.55, 0.63, along) * (1.0 - foot) * (1.0 - plunge), 0.0, 1.0);
  vec3 spume = mix(0.30 * m_Spume.rgb + 0.70 * middle, m_Spume.rgb * 1.22, relief);
  colour = mix(colour, spume * (0.58 + 0.40 * sun + 0.14 * clouds), froth);

  colour *= stormShade(place.xz);
  colour += (0.05 + colour) * flashLight(place, up);
  // (it rises out of the sea without an edge)
  float solid = smoothstep(0.0, 0.20, high * at.y) * smoothstep(0.02, 0.25, at.y);
  float alpha = max(solid, 0.9 * froth * smoothstep(0.0, 0.05, high * at.y));
  if (alpha < 0.03) {
    discard;
  }
  gl_FragColor = vec4(colour, alpha);
}
