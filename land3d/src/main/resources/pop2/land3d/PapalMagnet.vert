#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Billboard.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inPosition;
// place and size; how high it floats, how much of it has grown
attribute mat4 inInstanceData;

// (as seen on the picture, in sizes: aside and up)
varying vec2 place;
flat out vec2 magnet;

void main() {
  vec4 stand = inInstanceData[0];
  magnet = inInstanceData[1].xy;
  float up = 0.5 * inPosition.y + 0.5;
#ifdef EVIL
  // (from the ground, where the lightning strikes, to the top of the whirl)
  place = vec2(1.20 * inPosition.x, mix(-0.40 - TO_TOP.y * magnet.x, 1.05, up));
#else
  place = 1.45 * inPosition.xy;
#endif
  // (upright, so that it stands among the houses as deep as it seems to, but the ground must not cut it off)
  vec3 beside = place.x * TO_RIGHT + vec3(0.0, place.y / TO_TOP.y, 0.0) + mix(1.3, 0.45, up) * TO_EYE;
  gl_Position = g_WorldViewProjectionMatrix * vec4(stand.xyz + stand.w * beside, 1.0);
}
