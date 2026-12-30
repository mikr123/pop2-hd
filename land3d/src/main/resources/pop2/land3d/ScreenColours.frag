#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Common/ShaderLib/MultiSample.glsllib"
#import "pop2/land3d/Film.glsllib"

uniform COLORTEXTURE m_Texture;

varying vec2 texCoord;

void main() {
  vec4 point = getColor(m_Texture, vec2(texCoord.x, 1.0 - texCoord.y));
  if (point.a <= 0.0) {
    gl_FragColor = vec4(0.0);
    return;
  }
  // (at the edge of the land the light is already multiplied by the alpha)
  float alpha = min(point.a, 1.0);
  vec3 light = max(point.rgb, 0.0) / alpha;
  light = toFilm(light);
  vec3 dark = light * 12.92;
  vec3 bright = 1.055 * pow(light, vec3(1.0 / 2.4)) - 0.055;
  vec3 colour = mix(bright, dark, vec3(lessThan(light, vec3(0.0031308))));
  gl_FragColor = vec4(colour.bgr * alpha, alpha);
}
