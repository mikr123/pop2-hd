#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"

uniform vec4 m_Veil;
uniform vec4 m_Leaf;
uniform vec4 m_OtherLeaf;
uniform vec4 m_SunLight;
uniform vec4 m_SkyLight;

varying vec2 corner;
flat in vec4 piece;
flat in vec3 form;
varying float lit;

void main() {
  vec3 light = 0.55 * m_SunLight.rgb + m_SkyLight.rgb;
#ifdef LEAVES
  // (a leaf is pointed at both ends)
  float edge = mix(abs(corner.x) + corner.y * corner.y, length(corner), form.y);
  float alpha = (1.0 - smoothstep(0.75, 1.0, edge)) * mix(1.0, 1.0 - 0.6 * edge, form.y);
  alpha *= smoothstep(0.0, 0.12, piece.x) * (1.0 - smoothstep(0.85, 1.0, piece.x)) * piece.z;
  vec3 colour = mix(m_Leaf.rgb, m_OtherLeaf.rgb, piece.w) * mix(1.0, 0.7, (1.0 - form.y) * (1.0 - smoothstep(0.0, 0.16, abs(corner.x))));
  gl_FragColor = vec4(colour * light * lit, alpha);
#else
  // A gust runs along its way and leaves nothing behind.
  float head = 1.45 * piece.x;
  float behind = head - corner.x;
  float shown = smoothstep(0.0, 0.05, behind) * (1.0 - smoothstep(0.15, 0.60, behind));
  shown *= smoothstep(0.0, 0.08, corner.x) * (1.0 - smoothstep(0.85, 1.0, corner.x));
  float strands = layeredNoise(vec2(0.55 * corner.x * piece.w - 1.6 * piece.x + piece.y, 1.7 * corner.y + 3.1 * piece.y));
  float soft = 1.0 - corner.y * corner.y;
  float alpha = shown * piece.z * soft * (0.40 + 0.80 * smoothstep(0.36, 0.62, strands));
  gl_FragColor = vec4(m_Veil.rgb * light * lit * (0.8 + 0.5 * (strands - 0.5)), m_Veil.a * alpha);
#endif
}
