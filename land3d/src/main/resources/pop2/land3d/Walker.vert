#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Joints.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inNormal;
attribute vec2 inTexCoord;

// (at the edge of a triangle the middle of a pixel may lie outside its piece of the picture)
centroid out vec2 pattern;
out vec3 normal;
out vec3 place;
out float height;
out float charred;

void main() {
  mat3x4 moved = joints();
  vec3 p = vec4(inPosition, 1.0) * moved;
  height = p.y;
  place = standing(p);
  normal = turned(vec4(inNormal, 0.0) * moved);
  pattern = inTexCoord;
  charred = inInstanceData[1].z;
  gl_Position = g_WorldViewProjectionMatrix * vec4(place, 1.0);
}
