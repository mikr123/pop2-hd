#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"
#import "pop2/land3d/WaveArches.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;
uniform float m_WaveTime;

// BreakerMesh: across, before the crest, height; the second outline and how far along it; the directions of both
attribute vec3 inPosition;
attribute vec3 inTexCoord;
attribute vec4 inColor;
// place and height; where it runs, strength at its left and right edge; strength, how far it has broken down
attribute mat4 inInstanceData;

varying vec3 place;
varying vec3 normal;
// how far along the outline, height (0 to 1), how much it topples, how far it has broken down
varying vec4 form;
// the place across the way, how strong the wave is here
varying vec2 at;
// how far the lip has come down to the foot
varying float plunge;
// grows evenly from the crest down over the lip, whether it hangs or plunges
varying float down;
// tells the rows apart
flat out float row;

float findStrength(float across, vec2 edges, float middle) {
  // (a curve through the three strengths)
  float part = 2.0 * across;
  return clamp(middle + 0.5 * (edges.y - edges.x) * part + (0.5 * (edges.x + edges.y) - middle) * part * part, 0.0, 1.0);
}

// Height of the crest, how far it topples, how far it is before the straight line. (TidalWaves.findCrest)
vec3 findCrest(float beside, float number) {
  float swell = 0.5 + 0.27 * sin(0.85 * beside + number + 0.55 * m_WaveTime)
      + 0.23 * sin(1.9 * beside - 1.3 * number - 0.40 * m_WaveTime);
  float arch = findArch(beside, number, m_WaveTime);
  return vec3(0.64 + 0.26 * swell + 0.24 * (1.0 - arch * arch), smoothstep(0.02, 0.30, swell),
      0.28 * sin(0.47 * beside + 0.7 * number + 0.2 * m_WaveTime) + 0.16 * (1.0 - arch * arch));
}

void main() {
  vec4 stand = inInstanceData[0];
  vec2 way = inInstanceData[1].xy;
  vec2 edges = inInstanceData[1].zw;
  // (the lanes of all pieces of a row are counted along the same axis of the map)
  vec2 aside = abs(way.yx);
  float number = 7.0 * way.x + 13.0 * way.y;
  float beside = dot(stand.xz, aside) + inPosition.x;
  float strength = findStrength(inPosition.x, edges, inInstanceData[2].x);
  vec3 crest = findCrest(beside, number);

  const float STEP = 0.05;
  vec3 nearCrest = findCrest(beside + STEP, number);
  float nearStrength = findStrength(inPosition.x + STEP, edges, inInstanceData[2].x);
  float rise = (nearCrest.x * nearStrength - crest.x * strength) / STEP;
  float turn = (nearCrest.z - crest.z) / STEP;

  float broken = inInstanceData[2].y;
  float topple = crest.y * strength;
  vec2 outline = mix(inPosition.yz, inTexCoord.xy, topple);
  vec2 direction = mix(inColor.xy, inColor.zw, topple);
  row = number;
  float torn = 0.05 * (noise(vec2(beside * 4.0, 0.5 * m_WaveTime)) - 0.5);
  plunge = clamp(findPlunge(findArch(beside, number, m_WaveTime)) + torn, 0.0, 1.0) * topple;
  float lipPart = smoothstep(0.38, 0.54, inTexCoord.z) * (1.0 - smoothstep(0.62, 0.77, inTexCoord.z));
  outline += lipPart * plunge * vec2(0.42, -0.74);
  direction = mix(direction, vec2(0.55, -0.83), lipPart * plunge);
  float high = stand.w * crest.x * strength;
  // (a weaker wave is shorter, too; one that breaks down runs apart)
  float wide = mix(0.55, 1.0, strength) * (1.0 + 0.5 * broken);

  // The lip is no smooth roll: lumps of foam that tumble over it.
  float along = inTexCoord.z;
  float lip = smoothstep(0.40, 0.50, along) * (1.0 - smoothstep(0.58, 0.68, along));
  float rolling = along * (14.0 + 22.0 * plunge) - 1.6 * m_WaveTime;
  vec2 lumps = vec2(noise(vec2(beside * 5.0, rolling)), noise(vec2(beside * 5.0 + 20.0, rolling))) - 0.5;
  vec2 crumbs = vec2(noise(vec2(beside * 11.0 + 5.0, along * 26.0 - 2.2 * m_WaveTime)), noise(vec2(beside * 11.0 + 45.0, along * 26.0 - 2.2 * m_WaveTime))) - 0.5;
  lumps += 0.3 * crumbs;
  outline += lip * (0.04 + 0.11 * topple + 0.05 * plunge) * lumps;

  place = stand.xyz;
  place.xz += aside * inPosition.x + way * (outline.x * wide + crest.z);
  place.y = max(outline.y, 0.0) * high + 0.004;
  down = outline.x * wide - place.y;
  vec2 across = normalize(vec2(-direction.y * high, direction.x * wide) + vec2(0.0, 0.0001));
  normal = vec3(way.x * across.x, across.y, way.y * across.x);
  normal -= vec3(aside.x, 0.0, aside.y) * (rise * outline.y * stand.w * across.y + turn * across.x);
  normal = normalize(normal + lip * 1.6 * vec3(lumps.x, lumps.y, lumps.x));
  form = vec4(along, outline.y, topple, broken);
  at = vec2(beside, strength);
  gl_Position = g_WorldViewProjectionMatrix * vec4(place, 1.0);
}
