#import "Common/ShaderLib/GLSLCompat.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inPosition;
// place and radius; rise of the land towards x and z
attribute mat4 inInstanceData;

varying vec2 fromMiddle;

void main() {
  fromMiddle = inPosition.xy;
  vec2 aside = inPosition.xy * inInstanceData[0].w;
  vec3 place = inInstanceData[0].xyz + vec3(aside.x, dot(aside, inInstanceData[1].xy), aside.y);
  gl_Position = g_WorldViewProjectionMatrix * vec4(place, 1.0);
}
