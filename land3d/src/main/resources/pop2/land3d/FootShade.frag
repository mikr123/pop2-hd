#import "Common/ShaderLib/GLSLCompat.glsllib"

varying vec2 fromMiddle;

void main() {
  float near = max(1.0 - length(fromMiddle), 0.0);
  gl_FragColor = vec4(0.0, 0.0, 0.0, 0.55 * smoothstep(0.0, 0.8, near));
}
