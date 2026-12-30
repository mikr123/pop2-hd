#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Billboard.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inPosition;
// foot and size; a number of its own, how dense it is, how far its top lags behind (x, z); how much of it stands on water
attribute mat4 inInstanceData;

// (from the foot, in sizes)
varying vec3 place;
flat out vec4 whirl;
flat out float wet;

void main() {
  vec4 stand = inInstanceData[0];
  whirl = inInstanceData[1];
  wet = inInstanceData[2].x;
  float above = max(inPosition.y, 0.0);
  float below = 0.95 * max(-inPosition.y, 0.0);
  place = inPosition.x * mix(1.45, 3.70, above) * TO_RIGHT + vec3(0.0, 5.0 * above - below, 0.0);
  // Upright through its middle, so that it stands among the houses as deep as it seems to. What lies before its foot
  // comes nearer until it is on the ground, which would hide it otherwise.
  float nearer = 0.25 + below / TO_EYE.y;
  gl_Position = g_WorldViewProjectionMatrix * vec4(stand.xyz + stand.w * (place + nearer * TO_EYE), 1.0);
}
