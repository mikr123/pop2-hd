#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Billboard.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inPosition;
// start and width; end and strength
attribute mat4 inInstanceData;

varying vec2 way;
flat out float length_;
flat out float strength;

// The glow reaches so many widths.
const float GLOW = 7.0;

void main() {
  vec3 from = inInstanceData[0].xyz;
  vec3 to = inInstanceData[1].xyz;
  float width = inInstanceData[0].w;
  vec3 step = to - from;
  vec2 seen = vec2(dot(step, TO_RIGHT), dot(step, TO_TOP));
  float seenLength = max(length(seen), 0.0001);
  vec2 along = seen / seenLength;
  vec3 onPicture = along.x * TO_RIGHT + along.y * TO_TOP;
  vec3 across = -along.y * TO_RIGHT + along.x * TO_TOP;
  float reach = GLOW * width;
  float beyond = inPosition.x * reach;
  vec3 place = (inPosition.x < 0.0 ? from : to) + onPicture * beyond + across * inPosition.y * reach + 0.25 * TO_EYE;
  // in widths: along the piece from its start, and across
  way = vec2(inPosition.x < 0.0 ? -GLOW : seenLength / width + GLOW, inPosition.y * GLOW);
  length_ = seenLength / width;
  strength = inInstanceData[1].w;
  gl_Position = g_WorldViewProjectionMatrix * vec4(place, 1.0);
}
