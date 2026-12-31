#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Pose.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inPosition;
attribute vec3 inNormal;
attribute vec3 inTexCoord;
attribute vec4 inColor;

void main() {
  vec3 place = inPosition;
  vec3 normal = inNormal;
  setPose(place, normal, inTexCoord, inColor.a);
  gl_Position = g_WorldViewProjectionMatrix * vec4(place, 1.0);
}
