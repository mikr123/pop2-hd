#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"
#import "pop2/land3d/Sunlight.glsllib"

uniform vec3 m_ToSun;
uniform float m_Snow;
uniform float g_Time;
// WorldLook.Stone
uniform vec4 m_Stone;
uniform vec4 m_OtherStone;
// alpha: how much of it
uniform vec4 m_Moss;
// how clear the layers are, how damp the stone is
uniform vec2 m_StoneForm;
uniform vec4 m_Soil;

varying vec3 place;
varying vec3 normal;
varying vec3 own;
varying float edge;
varying float aboveGround;
flat in float part;
flat in float chance;

// Towards SceneCamera.
const vec3 TO_EYE = vec3(0.6124, 0.5, 0.6124);

// Noise on all sides of a body.
float noiseAround(vec3 p, vec3 sides) {
  return sides.x * layeredNoise(p.zy) + sides.y * layeredNoise(p.xz + 5.0) + sides.z * layeredNoise(p.xy + 11.0);
}

void main() {
  vec3 n = normalize(gl_FrontFacing ? normal : -normal);
  vec3 sides = n * n;
  sides /= sides.x + sides.y + sides.z;
  float broad = noiseAround(own * 3.1, sides);
  float medium = noiseAround(own * 8.0 + 3.0, sides);
  float fine = noiseAround(own * 24.0, sides);

  vec3 colour;
  float relief;
  float shine = 0.0;
  if (part == 3.0) { // earth
    colour = m_Soil.rgb * (0.40 + 0.62 * medium + 0.50 * fine);
    relief = 0.030 * medium + 0.016 * fine;
  } else {
    float level = dot(own, vec3(0.30, 1.0, -0.22)) * 15.0 + 1.6 * broad;
    float layer = noise(vec2(level, 13.0 * chance));
    float seam = 1.0 - smoothstep(0.05, 0.22, abs(fract(0.5 * level) - 0.5));
    float mixed = mix(smoothstep(0.32, 0.68, broad), smoothstep(0.35, 0.65, layer), m_StoneForm.x);
    colour = mix(m_Stone.rgb, m_OtherStone.rgb, mixed) * (0.80 + 0.35 * chance);
    colour *= 0.50 + 0.60 * medium + 0.42 * fine;
    // (cracks run where the noise has a certain value)
    float crack = (1.0 - smoothstep(0.012, 0.045, abs(broad - 0.52))) * smoothstep(0.40, 0.60, medium);
    crack = max(crack, 0.55 * m_StoneForm.x * seam);
    colour *= 1.0 - 0.62 * crack;
    // (edges are worn pale)
    colour *= 1.0 + 0.55 * edge * smoothstep(0.35, 0.60, fine + 0.25 * (medium - 0.5)) - 0.10 * (1.0 - edge);
    relief = 0.022 * medium + 0.010 * fine - 0.018 * crack;

    float wet = m_StoneForm.y * smoothstep(0.75, 0.10, aboveGround + 0.5 * (medium - 0.5));
    colour *= 1.0 - 0.45 * wet;
    shine = 0.9 * wet;
    float mossy = m_Moss.a * smoothstep(0.45, 0.95, n.y + 1.7 * (broad - 0.5) + 0.7 * (medium - 0.5));
    colour = mix(colour, m_Moss.rgb * (0.40 + 1.05 * fine), 0.88 * smoothstep(0.20, 0.45, mossy));
    // (the earth it came through still sticks to its foot)
    float dirty = 1.0 - smoothstep(0.02, 0.15, aboveGround + 0.22 * (medium - 0.5));
    colour = mix(colour, m_Soil.rgb * (0.30 + 0.6 * fine), 0.70 * dirty);
  }

  // How the surface leans, from how its relief changes from one point of the screen to the next.
  vec3 alongX = dFdx(place);
  vec3 alongY = dFdy(place);
  vec3 first = cross(alongY, n);
  vec3 second = cross(n, alongX);
  float turned = dot(alongX, first);
  n = normalize(abs(turned) * n - sign(turned) * (dFdx(relief) * first + dFdy(relief) * second));

  float snow = m_Snow * smoothstep(0.38, 0.86, n.y + 0.60 * (broad - 0.5) + 0.30 * (medium - 0.5));
  if (part == 3.0) { // (fresh from the ground)
    snow *= 0.20;
  }
  colour = mix(colour, vec3(0.80, 0.85, 0.94), 0.9 * snow);

  // (the light is made for the ground, which is darker)
  colour *= 0.80;
  float below = mix(0.45, 1.0, smoothstep(-0.02, 0.22, aboveGround));
  vec3 light = m_SkyLight.rgb * below * (0.66 + 0.34 * n.y) + 0.12 * m_SunLight.rgb * below * (0.5 - 0.5 * n.y)
      + m_SunLight.rgb * max(dot(n, m_ToSun), 0.0) * cloudShadow(place.xz, g_Time);
  light *= stormShade(place.xz);
  light += flashLight(place, n);
  vec3 result = colour * light;
  result += shine * (0.05 + 0.10 * fine) * pow(max(dot(n, normalize(m_ToSun + TO_EYE)), 0.0), 20.0) * light;
  gl_FragColor = vec4(result, 1.0);
}
