#import "Common/ShaderLib/GLSLCompat.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inPosition;
attribute vec3 inNormal;
attribute vec3 inTexCoord;

#ifdef LAYERED
attribute vec4 inTexCoord2;

varying vec4 layer;
#endif

varying vec3 place;
varying vec3 normal;
varying float freshSand;
varying float skyLight;

void main() {
#ifdef LAYERED
  layer = inTexCoord2;
#endif
  place = inPosition;
  normal = inNormal;
  freshSand = inTexCoord.x;
  skyLight = inTexCoord.z;
  gl_Position = g_WorldViewProjectionMatrix * vec4(inPosition, 1.0);
}
