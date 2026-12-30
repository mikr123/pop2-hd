#import "Common/ShaderLib/GLSLCompat.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

// HouseModels.add: place, how charred it is; cosine and sine of how far it is turned
attribute mat4 inInstanceData;
attribute vec3 inPosition;
attribute vec3 inNormal;
attribute vec2 inTexCoord;

// (at the edge of a triangle the middle of a pixel may lie outside its piece of the picture)
centroid out vec2 pattern;
out vec3 normal;
out vec3 place;
out float height;
out float charred;

vec3 turn(vec3 v) {
  vec2 heading = inInstanceData[1].xy;
  return vec3(heading.x * v.x - heading.y * v.z, v.y, heading.y * v.x + heading.x * v.z);
}

void main() {
  height = inPosition.y;
  place = turn(inPosition) + inInstanceData[0].xyz;
  normal = turn(inNormal);
  pattern = inTexCoord;
  charred = inInstanceData[0].w;
  gl_Position = g_WorldViewProjectionMatrix * vec4(place, 1.0);
}
