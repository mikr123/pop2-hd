#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Billboard.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;
uniform float g_Time;
// size of a leaf, how round it is
uniform vec2 m_LeafForm;

attribute vec3 inPosition;
// Winds.java
attribute mat4 inInstanceData;

varying vec2 corner;
flat out vec4 piece;
flat out vec3 form;
varying float lit;

const float TURN = 6.28319;
// Which part of its way a gust needs for its curl.
const float CURL_START = 0.46;
const float CURL_LENGTH = 0.22;

// A point of the way of a gust: over the land, swaying, some with a curl.
vec3 wayOf(float part) {
  vec4 stand = inInstanceData[0];
  vec4 heights = inInstanceData[1];
  float length = inInstanceData[2].x;
  float number = inInstanceData[2].z;
  float curl = inInstanceData[3].x;
  float low = mix(mix(heights.x, heights.y, part), mix(heights.y, heights.z, part), part);
  float along = part * length;
  float aside = 0.24 * sin(1.15 * along + number) + 0.10 * sin(2.7 * along + 1.7 * number);
  float up = 0.13 * sin(0.9 * along + 2.3 * number);
  float turned = clamp((part - CURL_START) / CURL_LENGTH, 0.0, 1.0) * TURN;
  along += curl * sin(turned);
  up += curl * (1.0 - cos(turned));
  aside += 0.5 * curl * turned / TURN;
  return vec3(stand.x, low + up, stand.y)
      + along * vec3(stand.z, 0.0, stand.w) + aside * vec3(-stand.w, 0.0, stand.z);
}

void main() {
  corner = inPosition.xy;
#ifdef LEAVES
  piece = inInstanceData[1];
  form = vec3(m_LeafForm, 0.0);
  float spin = 9.0 * g_Time + piece.y;
  float tilt = 6.1 * g_Time * (0.7 + 0.6 * piece.w) + 2.3 * piece.y;
  vec3 across = vec3(cos(spin), 0.0, sin(spin));
  vec3 along = vec3(-sin(spin) * cos(tilt), sin(tilt), cos(spin) * cos(tilt));
  // (what is round looks the same from everywhere)
  across = mix(across, TO_RIGHT, m_LeafForm.y);
  along = mix(along, TO_TOP, m_LeafForm.y);
  lit = 0.55 + 0.45 * abs(cross(along, across).y);
  vec3 place = inInstanceData[0].xyz
      + m_LeafForm.x * inInstanceData[0].w * (corner.x * mix(0.55, 1.0, m_LeafForm.y) * across + corner.y * along);
#else
  piece = vec4(inInstanceData[1].w, inInstanceData[2].zw, inInstanceData[2].x);
  form = vec3(0.0);
  float part = inPosition.x;
  vec3 place = wayOf(part);
  vec3 tangent = normalize(wayOf(part + 0.004) - wayOf(part - 0.004));
  vec3 across = normalize(cross(tangent, TO_EYE) + 0.0001);
  lit = 0.55 + 0.25 * abs(across.y);
  place += inInstanceData[2].y * (0.45 + 0.55 * sin(3.14159 * part)) * inPosition.y * across;
#endif
  gl_Position = g_WorldViewProjectionMatrix * vec4(place, 1.0);
}
