#import "Common/ShaderLib/GLSLCompat.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inPosition;

varying vec3 place;

void main() {
  place = inPosition;
  gl_Position = g_WorldViewProjectionMatrix * vec4(inPosition, 1.0);
}
