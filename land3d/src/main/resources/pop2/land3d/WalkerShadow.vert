#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Joints.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

void main() {
  gl_Position = g_WorldViewProjectionMatrix * vec4(standing(vec4(inPosition, 1.0) * joints()), 1.0);
}
