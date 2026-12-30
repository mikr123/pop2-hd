#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Rock.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inPosition;
attribute vec3 inNormal;
attribute vec3 inTexCoord;

varying vec3 place;
varying vec3 normal;
// its place on the rock
varying vec3 own;
varying float edge;
varying float aboveGround;
flat out float part;
flat out float chance;

void main() {
  place = inPosition;
  normal = inNormal;
  part = inTexCoord.y;
  setRock(place, normal, part);
  edge = inTexCoord.x;
  chance = fract(inTexCoord.z + inInstanceData[1].w);
  own = inPosition * inInstanceData[1].x + 7.0 * chance;
  vec2 way = place.xz - inInstanceData[0].xz;
  aboveGround = place.y - inInstanceData[0].y - dot(way, inInstanceData[1].yz);
  gl_Position = g_WorldViewProjectionMatrix * vec4(place, 1.0);
}
