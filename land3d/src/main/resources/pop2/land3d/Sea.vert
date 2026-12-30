#import "Common/ShaderLib/GLSLCompat.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inPosition;
attribute vec3 inTexCoord;

#ifdef LAYERED
attribute vec4 inTexCoord2;

varying vec4 layer;
#endif

varying vec3 place;
varying float ground;

// LandMesh.BOARD_BOTTOM: the points at the bottom of the board stay there and make the side of the sea.
const float BOARD_BOTTOM = -1.5;

void main() {
#ifdef LAYERED
  layer = inTexCoord2;
#endif
  place = vec3(inPosition.x, inPosition.y < BOARD_BOTTOM + 0.01 ? BOARD_BOTTOM : 0.0, inPosition.z);
  ground = inTexCoord.y;
  gl_Position = g_WorldViewProjectionMatrix * vec4(place, 1.0);
}
