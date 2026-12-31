#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"
#import "pop2/land3d/Sunlight.glsllib"
#import "pop2/land3d/Area.glsllib"
#import "pop2/land3d/Volcanic.glsllib"

uniform vec3 m_ToSun;
uniform float g_Time;
uniform float m_Foam;
uniform vec4 m_Spume;

varying vec3 place;
varying vec3 normal;
varying float chance;
// 0 on the top of the column
varying float belowTop;
// seconds
varying float age;

void main() {
  keepToArea(place);
  vec3 up = normalize(normal);
  float level = smoothstep(0.75, 0.95, up.y);
  float grain = layeredNoise(place.xz * 9.0 + 3.0 * place.y);
  // (the columns are broken across, each at other heights)
  float along = place.y * 4.2 + 7.0 * chance;
  float joint = (1.0 - smoothstep(0.015, 0.06, abs(fract(along + 0.05 * grain) - 0.5))) * (1.0 - level) * smoothstep(0.02, 0.05, belowTop);

  vec3 side = mix(vec3(0.092, 0.085, 0.081), vec3(0.185, 0.171, 0.161), noise(vec2(9.0 * chance, floor(along + 0.5) * 3.7)));
  side *= (0.65 + 0.60 * grain) * (1.0 - 0.65 * joint);
  vec3 top = mix(vec3(0.120, 0.113, 0.108), vec3(0.230, 0.217, 0.204), chance) * (0.66 + 0.62 * grain);
  vec3 colour = mix(side, top, level);
  // (worn edges are paler)
  colour *= 1.0 + 0.45 * smoothstep(0.35, 0.55, up.y) * (1.0 - level);
  // (wet where the waves reach)
  colour *= mix(0.45, 1.0, smoothstep(0.02, 0.10, place.y + 0.05 * (grain - 0.5)));

  float deep = smoothstep(0.02, 0.40, belowTop);
  vec3 light = m_SkyLight.rgb * (0.62 + 0.38 * up.y) * mix(1.0, 0.68, deep)
      + m_SunLight.rgb * max(dot(up, m_ToSun), 0.0) * cloudShadow(place.xz, g_Time);
  light *= stormShade(place.xz);
  light += flashLight(place, up);
  colour *= light;

  // Water runs down from it after every wave.
  float beat = 0.5 + 0.5 * sin(1.1 * g_Time + 4.0 * noise(place.xz * 0.7));
  float running = noise(vec2((place.x - place.z) * 16.0, place.y * 5.0 + 1.6 * g_Time));
  float washed = smoothstep(-0.04, 0.0, place.y) * (1.0 - smoothstep(0.03, 0.10 + 0.10 * beat, place.y + 0.10 * (running - 0.5)))
      * smoothstep(0.42, 0.62, 0.6 * running + 0.4 * grain);
  colour = mix(colour, m_Spume.rgb * light * 0.55, mix(0.45, 0.85, m_Foam) * washed);

  // Fresh from the depth it still glows: longest in the joints.
  float sloping;
  float heat = getVolcanic(place.xz, sloping).b;
  if (heat > 0.0) {
    float flicker = 0.85 + 0.3 * noise(place.xz * 1.3 + g_Time * 1.1);
    float glowing = heat * flicker * mix(mix(1.15, 0.30, smoothstep(0.05, 0.55, place.y)) * (0.45 + 0.95 * grain), 0.36 + 0.30 * grain, level);
    colour += glowOf(0.95 * glowing) * smoothstep(0.10, 0.45, glowing) * mix(0.9, 0.35, level);
  }
  // (deep in the cracks for a long time)
  float ember = exp(-max(age, 0.0) / 12.0) * smoothstep(0.48, 0.70, noise(vec2((place.x - place.z) * 7.0, 5.0 * place.y + 30.0 * chance)));
  colour += vec3(1.3, 0.16, 0.012) * ember * joint * smoothstep(0.02, 0.08, place.y) * (1.0 - smoothstep(0.25, 0.60, place.y));
  gl_FragColor = vec4(colour, 1.0);
}
