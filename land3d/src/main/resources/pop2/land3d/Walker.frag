#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"
#import "pop2/land3d/Sunlight.glsllib"
#import "pop2/land3d/Billboard.glsllib"

uniform sampler2D m_Skin;
uniform vec3 m_ToSun;
uniform float g_Time;
uniform float m_Glow;

centroid in vec2 pattern;
in vec3 normal;
in vec3 place;
in float height;
in float charred;

void main() {
  vec3 n = normalize(normal);
  vec3 base = pow(texture2D(m_Skin, pattern).rgb, vec3(2.2));
  base = mix(base, vec3(0.018, 0.015, 0.013) * (0.6 + noise(place.xy * 20.0)), charred);
  // (the light is made for the ground; people get more of it, to stand out)
  base *= 0.85;
  float direct = max((dot(n, m_ToSun) + 0.1) / 1.1, 0.0) * cloudShadow(place.xz, g_Time);
  float below = mix(0.62, 1.0, smoothstep(-0.02, 0.16, height));
  vec3 light = m_SkyLight.rgb * below * (0.95 + 0.25 * n.y) + 0.10 * m_SunLight.rgb * below * (0.5 - 0.5 * n.y)
      + m_SunLight.rgb * direct;
  // (the sun stands at the side: without a soft light from the eye the side one sees of people would be nearly black)
  light += (0.42 * m_SunLight.rgb + 0.35 * m_SkyLight.rgb) * max(dot(n, TO_EYE), 0.0);
  light = light * stormShade(place.xz) + flashLight(place, n);
  // (burning feathers shine by themselves, the bright ones most)
  vec3 shine = m_Glow * (1.0 - charred) * base * vec3(1.0, 0.62, 0.40) * smoothstep(0.10, 0.75, base.r);
  gl_FragColor = vec4(base * light + shine, 1.0);
}
