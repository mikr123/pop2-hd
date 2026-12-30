#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Billboard.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inPosition;
// foot and size; a number of its own, how much of it has shot up, how strong it burns; 1: a high one with
// smoke and rings, 0: a low one
attribute mat4 inInstanceData;

// (from the foot, in sizes: aside in the picture and up)
varying vec2 place;
flat out vec4 column;

void main() {
  vec4 stand = inInstanceData[0];
  column = inInstanceData[1];
  place = vec2(1.95 * inPosition.x, mix(-1.0, mix(2.5, 5.1, column.w), 0.5 * inPosition.y + 0.5));
  // (upright through its middle, so that it stands among the houses as deep as it seems to, but the ground must not
  // cut its foot off)
  float nearer = mix(1.0, 0.25, 0.5 * inPosition.y + 0.5);
  vec3 beside = place.x * TO_RIGHT + vec3(0.0, place.y, 0.0) + nearer * TO_EYE;
  gl_Position = g_WorldViewProjectionMatrix * vec4(stand.xyz + stand.w * beside, 1.0);
}
