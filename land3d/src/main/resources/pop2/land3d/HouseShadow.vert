#import "Common/ShaderLib/GLSLCompat.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute mat4 inInstanceData;
attribute vec3 inPosition;

vec3 turn(vec3 v) {
  vec2 heading = inInstanceData[1].xy;
  return vec3(heading.x * v.x - heading.y * v.z, v.y, heading.y * v.x + heading.x * v.z);
}

void main() {
  gl_Position = g_WorldViewProjectionMatrix * vec4(turn(inPosition) + inInstanceData[0].xyz, 1.0);
}
