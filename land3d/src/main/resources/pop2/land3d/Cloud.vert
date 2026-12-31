#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Billboard.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inPosition;
// middle and radius; a number of its own, how dense it is, how bright the lightning in it is
attribute mat4 inInstanceData;

// (from the middle of the cloud, in its radii)
varying vec3 place;
flat out vec4 cloud;

void main() {
  vec4 stand = inInstanceData[0];
  cloud = inInstanceData[1];
  place = 1.5 * (inPosition.x * TO_RIGHT + 0.8 * inPosition.y * TO_TOP);
  gl_Position = g_WorldViewProjectionMatrix * vec4(stand.xyz + stand.w * place, 1.0);
}
