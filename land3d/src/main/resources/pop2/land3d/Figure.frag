#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Film.glsllib"

uniform sampler2D m_Pictures;

varying vec2 texCoord;

void main() {
  vec4 colour = texture2D(m_Pictures, texCoord);
  if (colour.a < 0.3) {
    discard;
  }
  gl_FragColor = vec4(fromPicture(colour.rgb / colour.a), colour.a);
}
