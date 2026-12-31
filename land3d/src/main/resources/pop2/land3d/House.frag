#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"
#import "pop2/land3d/Sunlight.glsllib"

uniform sampler2D m_Skin;
uniform vec3 m_ToSun;
uniform float m_Snow;
uniform float g_Time;

centroid in vec2 pattern;
in vec3 normal;
in vec3 place;
in float height;
in float charred;

void main() {
  vec3 n = normalize(normal);
  vec3 base = pow(texture2D(m_Skin, pattern).rgb, vec3(2.2));
  float snow = m_Snow * smoothstep(0.35, 0.62, n.y + 0.45 * (layeredNoise(place.xz * 4.0 + place.y) - 0.5));
  base = mix(base, vec3(0.80, 0.85, 0.94), 0.9 * snow);
  base = mix(base, vec3(0.018, 0.015, 0.013) * (0.6 + noise(place.xy * 20.0)), charred);
  // (the light is made for the ground, which is darker)
  base *= 1.08;
  float direct = max(dot(n, m_ToSun), 0.0) * cloudShadow(place.xz, g_Time);
  float below = mix(0.62, 1.0, smoothstep(-0.02, 0.16, height));
  vec3 light = m_SkyLight.rgb * below * (0.80 + 0.30 * n.y) + 0.10 * m_SunLight.rgb * below * (0.5 - 0.5 * n.y)
      + m_SunLight.rgb * direct;
  light = light * stormShade(place.xz) + flashLight(place, n);
  gl_FragColor = vec4(base * light, 1.0);
}
