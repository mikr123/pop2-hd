#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"

uniform float g_Time;
// WorldLook.getSpume
uniform vec4 m_Spume;
// WorldLook.getEarth
uniform vec4 m_Dust;

varying vec2 corner;
flat in vec4 puff;
varying float clear;

void main() {
  float age = puff.x;
  float away = length(corner);
  vec2 own = vec2(puff.y * 1.7, puff.y * 2.3);
  if (puff.w == 0.0 || puff.w == 11.0) { // fire, the crest of a helmet
    float ragged = layeredNoise(corner * vec2(1.6, 1.1) + own - vec2(0.0, g_Time * 1.6));
    float narrow = length(corner * vec2(1.0 + 0.7 * max(corner.y, 0.0), 1.0));
    float hot = 1.15 - narrow - 1.1 * (1.0 - ragged) * (0.45 + age) + 0.25;
    float alpha = smoothstep(0.05, 0.45, hot) * (1.0 - age * age);
    vec3 colour = mix(vec3(0.95, 0.07, 0.01), vec3(3.0, 0.72, 0.05), smoothstep(0.08, 0.55, hot));
    colour = mix(colour, vec3(4.6, 2.2, 0.40), smoothstep(0.55, 1.05, hot) * (1.0 - age) * (1.0 - age));
    float cover = 0.75;
    if (puff.w == 11.0) { // (seen against bright grass, so redder and denser)
      colour = mix(vec3(0.80, 0.03, 0.0), vec3(2.2, 0.24, 0.01), smoothstep(0.08, 0.60, hot));
      colour = mix(colour, vec3(4.2, 1.7, 0.22), smoothstep(0.75, 1.15, hot) * (1.0 - age));
      cover = 0.92;
    }
    gl_FragColor = vec4(colour, cover * alpha);
  } else if (puff.w == 4.0) { // the cloud of a volcano, lit by the lava below it
    float billows = layeredNoise(corner * 1.5 + own + vec2(0.0, -g_Time * 0.10));
    float alpha = smoothstep(0.0, 0.45, 1.02 - away - 0.9 * (1.0 - billows) * away);
    alpha *= smoothstep(0.0, 0.05, age) * (1.0 - smoothstep(0.55, 1.0, age));
    float beside = layeredNoise((corner + vec2(0.16, 0.24)) * 1.5 + own + vec2(0.0, -g_Time * 0.10));
    float light = clamp(0.42 + 0.34 * dot(corner, vec2(0.45, 0.80)) + 3.4 * (billows - beside), 0.0, 1.0);
    vec3 colour = mix(vec3(0.012, 0.010, 0.010), vec3(0.135, 0.120, 0.112), light) * (0.75 + 0.6 * age);
    float below = max(0.0, 0.75 - 0.6 * corner.y) * pow(1.0 - age, 7.0);
    colour += vec3(2.3, 0.34, 0.03) * below * (0.35 + 0.9 * billows);
    gl_FragColor = vec4(colour, 0.90 * alpha);
  } else if (puff.w == 5.0) { // a spark
    float alpha = pow(max(0.0, 1.0 - away), 1.5) * (1.0 - age * age);
    gl_FragColor = vec4(mix(vec3(6.0, 2.4, 0.4), vec3(3.0, 0.35, 0.02), age), alpha);
  } else if (puff.w == 6.0) { // steam
    float ragged = layeredNoise(corner * 0.9 + own + vec2(0.0, -g_Time * 0.12));
    float alpha = smoothstep(0.0, 0.7, 1.0 - away - 0.7 * (1.0 - ragged) * away) * smoothstep(0.0, 0.15, age);
    gl_FragColor = vec4(vec3(0.75, 0.77, 0.78) * (0.8 + 0.3 * corner.y), 0.42 * alpha * (1.0 - age));
  } else if (puff.w == 7.0) { // spray: drops in a thin mist
    // (a drop lies anywhere in its square of a grid, which is turned differently for each puff)
    vec2 grid = mat2(cos(puff.y), sin(puff.y), -sin(puff.y), cos(puff.y)) * corner * 4.4 + own;
    vec2 square = floor(grid);
    vec2 chance = fract(sin(vec2(dot(square, vec2(12.9898, 78.233)), dot(square, vec2(39.346, 11.135)))) * 43758.5453);
    float drop = 1.0 - smoothstep(0.06, 0.24, distance(fract(grid), 0.24 + 0.52 * chance));
    float dense = clamp(1.0 - away, 0.0, 1.0);
    float alpha = 0.28 * dense * dense + 0.80 * drop * smoothstep(0.0, 0.35, dense) * step(0.45, fract(7.0 * chance.x));
    alpha *= smoothstep(0.0, 0.12, age) * (1.0 - age);
    gl_FragColor = vec4(m_Spume.rgb * (0.85 + 0.25 * corner.y), clamp(alpha, 0.0, 0.85));
  } else if (puff.w == 12.0) { // a lump of foam that bursts into drops
    float lumps = layeredNoise(corner * 1.9 + own + vec2(0.0, g_Time * 0.25));
    float fine = layeredNoise(corner * 5.5 + own * 1.3);
    float grain = layeredNoise(corner * 13.0 + own * 2.1);
    float dense = 1.12 - away - 0.9 * (1.0 - lumps) * (0.55 + 0.45 * away) - (0.6 * (1.0 - fine) + 0.5 * (1.0 - grain)) * (0.45 + 0.9 * age);
    float alpha = smoothstep(-0.05, 0.38, dense) * smoothstep(0.0, 0.10, age) * (1.0 - smoothstep(0.55, 1.0, age));
    float light = 0.72 + 0.30 * dot(corner, vec2(0.35, 0.80)) + 0.9 * (0.4 * lumps + 0.35 * fine + 0.25 * grain - 0.5);
    gl_FragColor = vec4(m_Spume.rgb * 1.12 * light, 0.85 * alpha);
  } else if (puff.w == 8.0) { // a meteor: a glowing rock with a dark crust, hottest in front
    const float ROCK = 0.56;
    // (its edge is not round)
    float turn = atan(corner.y, corner.x);
    float edge = ROCK * (0.90 + 0.10 * sin(3.0 * turn + puff.y) + 0.06 * sin(7.0 * turn - 1.7 * puff.y));
    float front = 0.5 + 0.5 * dot(corner / max(away, 0.001), vec2(-0.52, -0.85));
    float halo = pow(max(1.0 - max(away - edge, 0.0) / (1.0 - ROCK), 0.0), 2.5);
    vec3 colour = mix(vec3(1.7, 0.16, 0.01), vec3(4.2, 0.95, 0.08), front * halo);
    float alpha = halo * (0.35 + 0.60 * front);
    if (away < edge) {
      vec2 ball = corner / edge;
      float high = sqrt(max(1.0 - dot(ball, ball), 0.0));
      vec2 on = ball / (0.55 + 0.45 * high) * 1.15 + vec2(0.35 * puff.y, 0.21 * puff.y);
      float broken = layeredNoise(on * 1.7);
      float crack = pow(1.0 - abs(2.0 * noise(on * 2.6 + 0.6 * broken) - 1.0), 9.0);
      vec3 crust = vec3(0.17, 0.060, 0.032) * (0.30 + 1.2 * broken) * (0.35 + 0.85 * high);
      vec3 rock = crust + vec3(4.2, 0.62, 0.04) * (0.80 * crack + 0.50 * front * pow(1.0 - high, 2.0) + 0.05 * front);
      float whole = smoothstep(0.0, 0.10, edge - away);
      colour = mix(colour, rock, whole);
      alpha = mix(alpha, 1.0, whole);
    }
    gl_FragColor = vec4(colour, alpha);
  } else if (puff.w == 9.0) { // the glow around the phoenix
    float near = max(0.0, 1.0 - away);
    float flicker = 0.88 + 0.12 * sin(g_Time * 7.0 + puff.y);
    gl_FragColor = vec4(2.4, 0.55, 0.05, 0.25 * near * near * flicker);
  } else if (puff.w == 10.0) { // one half of a circle of wind: soft strands that chase each other
    float turn = 1.6 * g_Time + puff.y;
    vec2 along = mat2(cos(turn), -sin(turn), sin(turn), cos(turn)) * corner / max(away, 0.001);
    float strands = layeredNoise(along * 0.9 + vec2(13.0 * away, 0.0) + own);
    float open = smoothstep(-0.25, 0.75, along.x * abs(along.x) + 0.35 * along.y);
    float ring = smoothstep(0.52, 0.76, away) * (1.0 - smoothstep(0.84, 1.0, away));
    float here = smoothstep(-0.12, 0.12, age < 0.5 ? -corner.y : corner.y);
    gl_FragColor = vec4(vec3(0.86, 0.87, 0.84), 0.48 * ring * open * here * smoothstep(0.40, 0.78, strands));
  } else if (puff.w == 2.0) { // a drop of rain
    float alpha = (1.0 - abs(corner.x)) * (1.0 - corner.y * corner.y);
    gl_FragColor = vec4(vec3(0.62, 0.74, 0.92), 0.38 * alpha * smoothstep(0.0, 0.08, age));
  } else if (puff.w == 3.0) { // the vapour of the plague: billows with a bright edge towards the light
    vec2 curled = corner + 0.35 * vec2(layeredNoise(corner * 1.3 + own + 0.15 * g_Time) - 0.5, layeredNoise(corner * 1.3 - own - 0.12 * g_Time) - 0.5);
    float billows = layeredNoise(curled * 1.15 + own + vec2(0.0, -g_Time * 0.16));
    float beside = layeredNoise((curled + vec2(0.18, 0.24)) * 1.15 + own + vec2(0.0, -g_Time * 0.16));
    float dense = 1.10 - away - 0.95 * (1.0 - billows) * (0.35 + 0.65 * away);
    float alpha = smoothstep(-0.05, 0.62, dense) * (1.0 - smoothstep(0.85, 1.0, away));
    alpha *= smoothstep(0.0, 0.16, age) * (1.0 - smoothstep(0.55, 1.0, age));
    float light = clamp(0.45 + 0.30 * dot(corner, vec2(0.45, 0.80)) + 3.0 * (billows - beside), 0.0, 1.0);
    vec3 colour = mix(vec3(0.150, 0.190, 0.035), vec3(0.76, 0.82, 0.30), light);
    gl_FragColor = vec4(colour, 0.74 * alpha * clear);
  } else if (puff.w == 13.0) { // a fly: a dark body between two wings that beat; with the age 1 a pale moth
    float body = 1.0 - smoothstep(0.35, 0.60, length(corner * vec2(1.0, 0.75)));
    if (age > 0.5) {
      float beat = 0.35 + 0.65 * abs(sin(11.0 * g_Time + puff.y));
      vec2 wing = vec2(abs(corner.x) / beat - 0.50, corner.y - 0.55 * abs(corner.x));
      gl_FragColor = vec4(vec3(0.80, 0.82, 0.66), 1.0 - smoothstep(0.28, 0.50, length(wing * vec2(1.0, 1.1))));
      return;
    }
    float wings = (1.0 - smoothstep(0.6, 1.0, length(corner * vec2(1.0, 2.2)))) * (0.35 + 0.25 * sin(60.0 * g_Time + puff.y));
    gl_FragColor = vec4(mix(vec3(0.30, 0.34, 0.25), vec3(0.008, 0.010, 0.006), body), max(body, wings));
  } else if (puff.w == 14.0) { // a spore: a bright point in a small halo
    float near = max(0.0, 1.0 - away);
    vec3 colour = mix(vec3(0.25, 1.15, 1.35), vec3(0.95, 0.45, 1.45), step(0.5, fract(puff.y * 3.7)));
    float twinkle = 0.75 + 0.25 * sin(5.0 * g_Time + puff.y * 9.0);
    float alpha = (0.45 * near * near + smoothstep(0.62, 0.80, near)) * twinkle;
    alpha *= smoothstep(0.0, 0.15, age) * (1.0 - smoothstep(0.65, 1.0, age));
    gl_FragColor = vec4(mix(colour, vec3(1.6, 1.8, 1.9), smoothstep(0.62, 0.85, near)), min(alpha, 1.0));
  } else if (puff.w == 15.0) { // the light around something that glows; its age is its strength
    float near = max(0.0, 1.0 - away);
    vec3 colour = mix(vec3(0.20, 0.95, 1.15), vec3(0.65, 0.35, 1.25), step(0.5, fract(puff.y * 3.7)));
    gl_FragColor = vec4(colour, age * near * near);
  } else if (puff.w == 16.0) { // a thin smoke in the colours of the fungus
    float ragged = layeredNoise(corner * vec2(1.3, 0.9) + own + vec2(0.25 * sin(g_Time * 0.4 + puff.y), -g_Time * 0.20));
    float alpha = smoothstep(0.25, 0.85, ragged) * smoothstep(0.0, 0.8, 1.0 - away);
    alpha *= smoothstep(0.0, 0.25, age) * (1.0 - smoothstep(0.45, 1.0, age));
    gl_FragColor = vec4(mix(vec3(0.30, 0.62, 0.66), vec3(0.42, 0.36, 0.60), fract(puff.y * 3.7)), 0.38 * alpha);
  } else if (puff.w == 17.0) { // a will-o'-the-wisp: a small pale flame in its own light; its age is its strength
    float sway = 0.10 * sin(6.0 * g_Time + puff.y) * max(corner.y + 0.3, 0.0);
    vec2 flame = vec2((corner.x + sway) * (2.6 + 2.2 * max(corner.y, 0.0)), (corner.y + 0.08) * 1.7);
    float core = smoothstep(1.0, 0.25, length(flame));
    float near = max(0.0, 1.0 - away);
    vec3 colour = mix(vec3(0.16, 0.95, 0.62), vec3(1.7, 2.4, 1.9), core);
    gl_FragColor = vec4(colour, age * min(0.42 * near * near + 0.85 * core, 1.0));
  } else if (puff.w == 18.0) { // a drop of water
    gl_FragColor = vec4(m_Spume.rgb, 0.55 * smoothstep(1.0, 0.0, away) * smoothstep(0.0, 0.1, age) * (1.0 - age * age));
  } else if (puff.w == 20.0) { // a point of light over a baptismal font; its age is its strength
    float near = max(0.0, 1.0 - away);
    float core = smoothstep(0.60, 0.85, near);
    gl_FragColor = vec4(mix(vec3(0.75, 1.15, 0.95), vec3(2.0, 2.1, 1.8), core), age * min(0.55 * near * near + core, 1.0));
  } else if (puff.w == 21.0) { // the shaft of light over it, brightest at its foot; its age is its strength
    float high = 0.5 + 0.5 * corner.y;
    float rays = 0.62 + 0.38 * noise(vec2(corner.x * 4.5 + 0.5 * g_Time, 0.35 * g_Time));
    float across = 1.0 - smoothstep(0.10, 0.95, abs(corner.x) * (1.15 - 0.20 * high));
    float alpha = across * rays * pow(1.0 - high, 1.4) * smoothstep(0.0, 0.06, high);
    gl_FragColor = vec4(1.05, 1.35, 1.15, 0.24 * age * alpha);
  } else if (puff.w == 22.0) { // a lump of the cloud around two who fight: white when young, then gold with a dark rim
    vec2 turning = own + 0.25 * g_Time;
    float knobs = layeredNoise(corner * 1.7 + turning);
    float beside = layeredNoise((corner + vec2(0.13, -0.20)) * 1.7 + turning);
    float fine = layeredNoise(corner * 5.0 + own);
    float inside = 1.02 - away - 0.85 * (1.0 - knobs) * (0.35 + 0.65 * away) - 0.30 * (1.0 - fine) * away;
    float light = clamp(0.50 + 0.40 * dot(corner, vec2(-0.45, 0.80)) + 3.0 * (knobs - beside), 0.0, 1.2);
    float heat = inside + 0.30 * light - 0.75 * age;
    vec3 colour = mix(vec3(0.20, 0.035, 0.006), vec3(1.25, 0.27, 0.015), smoothstep(-0.35, 0.05, heat));
    colour = mix(colour, vec3(2.3, 0.95, 0.09), smoothstep(0.00, 0.32, heat));
    colour = mix(colour, vec3(3.2, 2.5, 1.25), smoothstep(0.34, 0.68, heat));
    colour *= 0.55 + 0.60 * light;
    gl_FragColor = vec4(colour, smoothstep(0.02, 0.12, inside) * (1.0 - smoothstep(0.75, 1.0, age)));
  } else if (puff.w == 23.0) { // the light in which a hero passes away; its age is its strength
    float high = 0.5 + 0.5 * corner.y;
    vec2 rising = vec2(corner.x * 1.2, corner.y * 2.2 - 2.6 * g_Time) + own;
    float ragged = layeredNoise(rising);
    float bent = 0.55 * (noise(vec2(corner.y * 2.4 - 2.0 * g_Time, puff.y)) - 0.5) * smoothstep(0.0, 0.3, high);
    float wide = 0.82 * smoothstep(-0.25, 0.25, high) * smoothstep(1.08, 0.55, high);
    float inside = wide - abs(corner.x + bent) - 0.75 * (1.0 - ragged) * (0.35 + 0.65 * high);
    vec3 colour = mix(vec3(0.01, 0.10, 0.62), vec3(0.05, 0.42, 1.70), smoothstep(0.00, 0.20, inside));
    colour = mix(colour, vec3(2.2, 2.6, 3.0), smoothstep(0.20, 0.34, inside));
    gl_FragColor = vec4(colour, age * 0.92 * smoothstep(0.0, 0.07, inside));
  } else if (puff.w == 19.0) { // the dust of the ground
    float ragged = layeredNoise(corner * 1.2 + own + vec2(0.0, -g_Time * 0.10));
    float alpha = smoothstep(0.0, 0.75, 1.0 - away - 0.8 * (1.0 - ragged) * away) * smoothstep(0.0, 0.12, age) * (1.0 - age);
    gl_FragColor = vec4(m_Dust.rgb * (0.95 + 0.30 * corner.x + 0.35 * corner.y + 0.4 * ragged), 0.62 * alpha);
  } else {
    float ragged = layeredNoise(corner * 0.9 + own + vec2(0.0, -g_Time * 0.12));
    float alpha = smoothstep(0.0, 0.7, 1.0 - away - 0.7 * (1.0 - ragged) * away) * smoothstep(0.0, 0.15, age);
    alpha *= (1.0 - age) * (0.5 + ragged);
    float light = 0.75 + 0.35 * corner.x + 0.35 * corner.y;
    vec3 colour = mix(vec3(0.05, 0.045, 0.04), vec3(0.34, 0.31, 0.28), age);
    gl_FragColor = vec4(colour * light, 0.75 * alpha);
  }
#ifdef ONLY_DEPTH
  // (in a cloud scattered points, or the shadows would end in a hard line)
  float point = fract(sin(dot(gl_FragCoord.xy, vec2(12.9898, 78.233))) * 43758.5453);
  if (puff.w == 10.0 || puff.w >= 14.0 && puff.w != 22.0 || gl_FragColor.a < (puff.w == 0.0 || puff.w == 11.0 ? 0.35 : mix(0.35, 0.65, point))) {
    discard;
  }
#endif
}
