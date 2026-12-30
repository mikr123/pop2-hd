#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Billboard.glsllib"

uniform mat4 g_WorldViewProjectionMatrix;

attribute vec3 inPosition;
// Plagues.java: place and radius; age (0 to 1), a number of its own, height, strength; which way round
attribute mat4 inInstanceData;

varying vec2 corner;
flat out vec4 swathe;
flat out float reach;

// A point of the way of a swathe: it creeps over the ground around its victim, then winds upwards and curls outwards.
vec3 wayOf(float part) {
  vec4 stand = inInstanceData[0];
  float number = inInstanceData[1].y;
  float turned = number + inInstanceData[2].x * (3.1 * part + 0.35 * sin(5.0 * part + 2.0 * number));
  float away = stand.w * (1.25 + 0.34 * sin(5.2 * part + 1.7 * number) - 0.20 * part + 0.75 * pow(max(part - 0.6, 0.0) / 0.4, 2.0));
  float up = 0.06 + 0.16 * stand.w + inInstanceData[1].z * pow(smoothstep(0.22, 1.05, part), 1.25);
  return stand.xyz + vec3(away * cos(turned), up, away * sin(turned));
}

void main() {
  corner = inPosition.xy;
  swathe = inInstanceData[1];
  reach = inInstanceData[0].w;
  float part = inPosition.x;
  vec3 tangent = normalize(wayOf(part + 0.004) - wayOf(part - 0.004));
  vec3 across = normalize(cross(tangent, TO_EYE) + 0.0001);
  vec3 place = wayOf(part) + (0.05 + 0.24 * reach) * (0.35 + 0.65 * sin(3.14159 * part)) * inPosition.y * across;
  gl_Position = g_WorldViewProjectionMatrix * vec4(place, 1.0);
}
