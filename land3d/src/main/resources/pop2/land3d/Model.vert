#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Pose.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inPosition;
attribute vec3 inNormal;
attribute vec3 inTexCoord;
attribute vec4 inColor;

varying vec3 place;
varying vec3 normal;
varying vec2 pattern;
varying vec3 colour;
varying float height;
varying float charred;
flat out float surface;

void main() {
  place = inPosition;
  normal = inNormal;
  height = inPosition.y;
  pattern = inTexCoord.xy;
  surface = inColor.a;
  setPose(place, normal, inTexCoord, surface);
  colour = inColor.rgb;
  if (surface == 6.0 || surface == FLAG) {
    colour *= inInstanceData[2].rgb;
  }
  charred = inInstanceData[1].w;
  gl_Position = g_WorldViewProjectionMatrix * vec4(place, 1.0);
}
