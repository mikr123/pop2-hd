#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Billboard.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inPosition;
// place and size; age (0 to 1), a number of its own, how much longer than wide, Fires.Kind
attribute mat4 inInstanceData;

varying vec2 corner;
flat out vec4 puff;
// How far a point of creeping fog is above the ground, or the ground would cut it off sharply.
varying float clear;

void main() {
  vec4 stand = inInstanceData[0];
  puff = inInstanceData[1];
  corner = inPosition.xy;
  // (vapour drifts around its person, or it would veil them)
  // (a glow lies behind its creature, or it would veil it; a circle of wind has a half on each side)
  float toEye = puff.w == 9.0 ? -0.45 : puff.w == 11.0 ? 0.0 : puff.w == 10.0 ? 0.55 - 1.1 * puff.x : puff.w == 3.0 ? 0.3 : 0.8 * min(puff.z, 1.5);
  vec3 place = stand.xyz
      + stand.w * (inPosition.x * TO_RIGHT + inPosition.y * puff.z * TO_TOP + toEye * TO_EYE);
  clear = puff.w == 3.0 && puff.z < 1.0 ? smoothstep(0.0, 0.16, place.y - stand.y + 0.05) : 1.0;
  gl_Position = g_WorldViewProjectionMatrix * vec4(place, 1.0);
}
