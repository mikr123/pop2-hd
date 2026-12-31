#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Basalt.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inPosition;
attribute vec3 inTexCoord;

void main() {
  gl_Position = g_WorldViewProjectionMatrix * vec4(inPosition - vec3(0.0, stillBelow(inTexCoord), 0.0), 1.0);
}
