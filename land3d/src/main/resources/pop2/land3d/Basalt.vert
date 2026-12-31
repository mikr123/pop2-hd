#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Basalt.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inPosition;
attribute vec3 inNormal;
attribute vec3 inTexCoord;

varying vec3 place;
varying vec3 normal;
varying float chance;
varying float belowTop;
varying float age;

void main() {
  place = inPosition;
  place.y -= stillBelow(inTexCoord);
  normal = inNormal;
  chance = inTexCoord.y;
  age = m_Now - inTexCoord.x;
  belowTop = inTexCoord.z - inPosition.y;
  gl_Position = g_WorldViewProjectionMatrix * vec4(place, 1.0);
}
