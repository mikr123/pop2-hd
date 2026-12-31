#import "Common/ShaderLib/GLSLCompat.glsllib"

varying vec2 way;
flat in float length_;
flat in float strength;

const float GLOW = 7.0;
const float SOFTNESS = 2.0;

void main() {
  float beyond = way.x - clamp(way.x, 0.0, length_);
  float away = length(vec2(beyond, way.y));
  // (the rounded ends of the pieces lie over each other: only the core may go beyond them)
  float core = 1.0 - smoothstep(0.35, 1.0, away);
  // (the sum of the light of all points of the piece: where pieces meet, theirs adds up without a seam)
  float square = way.y * way.y + SOFTNESS * SOFTNESS;
  float toEnd = length_ - way.x;
  float glow = 0.5 * SOFTNESS * SOFTNESS / square
      * (toEnd / sqrt(square + toEnd * toEnd) + way.x / sqrt(square + way.x * way.x));
  float left = max(1.0 - away / GLOW, 0.0);
  glow *= left * (2.0 - left);
  vec3 light = strength * (core * vec3(7.5, 5.8, 2.9) + glow * vec3(1.25, 0.62, 0.14));
  gl_FragColor = vec4(light, clamp(strength * (core + 0.5 * glow), 0.0, 1.0));
}
