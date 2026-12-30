#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "pop2/land3d/Noise.glsllib"
#import "pop2/land3d/Sunlight.glsllib"
#import "pop2/land3d/Film.glsllib"
#import "pop2/land3d/Area.glsllib"
#import "pop2/land3d/Blocks.glsllib"
#import "pop2/land3d/Volcanic.glsllib"
#import "pop2/land3d/Crags.glsllib"
#import "pop2/land3d/Fault.glsllib"
#import "pop2/land3d/Paths.glsllib"
#import "pop2/land3d/WaveTrail.glsllib"
#import "pop2/land3d/Marsh.glsllib"
#import "pop2/land3d/Wind.glsllib"
#import "pop2/land3d/RockGround.glsllib"

uniform sampler2D m_Fungus;
// The pits of the fungus: place and radius (Captives).
const int MOST_PITS = 24;
uniform int m_PitCount;
uniform vec4 m_Pits[MOST_PITS];
uniform vec4 m_Cover;
uniform vec4 m_SlopeCover;
// How much of the slopes is covered, dunes, roughness; how rare the flecks on flat land are.
uniform vec4 m_CoverForm;
uniform vec4 m_Coast;
uniform vec4 m_Hill;
uniform vec4 m_Sand;
uniform vec4 m_Flecks;
uniform float m_Rock;

// WorldLook.Growth; how clear the blades of grass are, how many flowers there are
uniform vec4 m_Sunny;
uniform vec4 m_Lush;
uniform vec2 m_Meadow;
uniform float m_Evenness;
// The farmland of the two deities; alpha: how much of it hides the original's picture.
uniform vec4 m_Field1;
uniform vec4 m_Field2;

// WorldLook.Damage
uniform vec4 m_DamagedSoil;
uniform vec4 m_DamagedSoil2;
uniform vec4 m_DamageCracks;

// WorldLook.Gale
uniform vec4 m_Drift;

uniform vec3 m_ToSun;
uniform float g_Time;

// Whirlwinds.MOST_SCARS
const int MOST_SCARS = 24;
uniform int m_ScarCount;
// x, z, radius and strength of soil torn up by a whirlwind
uniform vec4 m_Scars[MOST_SCARS];

// ScorchedGround.MOST
const int MOST_SCORCHES = 48;
uniform int m_ScorchCount;
// x, z, radius and heat of ground burst by fire
uniform vec4 m_Scorches[MOST_SCORCHES];

// Strikes.MOST
const int MOST_STRIKES = 12;
uniform int m_StrikeCount;
// x, z, heat and strength of the marks of lightning
uniform vec4 m_Strikes[MOST_STRIKES];

// Meteors.MOST_CRATERS
const int MOST_CRATERS = 24;
uniform int m_CraterCount;
// x, z, heat and strength
uniform vec4 m_Craters[MOST_CRATERS];
// how far it reaches; radius and strength of its blast wave
uniform vec4 m_CraterForms[MOST_CRATERS];

varying vec3 place;
varying vec3 normal;
varying float freshSand;
varying float skyLight;

// Noise drawn out along the slope: rivulets.
float rivulets(vec2 p, vec2 downhill) {
  float sum = 0.0;
  for (int step = 0; step < 5; step++) {
    sum += noise(p * 21.0 + downhill * float(step) * 0.9);
  }
  return sum / 5.0;
}

// Sand running down the slope: the pattern is carried along for a while and then starts again. Two copies half a
// period apart hide the restart.
float runningSand(vec2 p, vec2 downhill) {
  float phase = fract(g_Time * 1.1);
  float phase2 = fract(phase + 0.5);
  float first = rivulets(p - downhill * phase * 0.7, downhill);
  float second = rivulets(p + 3.7 - downhill * phase2 * 0.7, downhill);
  return mix(first, second, abs(2.0 * phase - 1.0));
}

// The small shapes of the ground, for its light: ripples of the wind on sand, crumbs elsewhere.
float smallShapes(vec2 p, float ripples, float crumbs) {
  float bent = p.x * 0.8 + p.y * 0.45 + 0.35 * noise(p * 1.6);
  return 0.010 * ripples * sin(bent * 52.0 + 2.0 * noise(p * 5.0)) + 0.035 * crumbs * layeredNoise(p * 7.0);
}

float getTorn(vec2 p) {
  float torn = 0.0;
  for (int index = 0; index < MOST_SCARS; index++) {
    if (index >= m_ScarCount) {
      break;
    }
    vec4 scar = m_Scars[index];
    torn = max(torn, scar.w * (1.0 - distance(p, scar.xy) / scar.z));
  }
  return torn;
}

// How near the middle of a burst place is, and how hot it is there.
vec2 getScorched(vec2 p) {
  vec2 scorched = vec2(0.0);
  for (int index = 0; index < MOST_SCORCHES; index++) {
    if (index >= m_ScorchCount) {
      break;
    }
    vec4 scorch = m_Scorches[index];
    float near = max(1.0 - distance(p, scorch.xy) / scorch.z, 0.0);
    scorched = max(scorched, vec2(near * smoothstep(0.0, 0.35, scorch.w), near * scorch.w));
  }
  return scorched;
}

// How charred the ground is around a place that was hit, how much of it is a crack, how hot that is. mark: x, z, heat
// and strength. bend: noise. (Read once for all of them: reading a texture in the loops would cost time even without
// any mark.)
vec3 getMark(vec2 p, vec4 mark, float reach, vec2 bend, float medium, float fine) {
  const float SPOKES = 9.0;
  vec2 way = p - mark.xy;
  float away = length(way) / reach;
  if (away >= 1.0) {
    return vec3(0.0);
  }
  // (bent outwards more and more: jagged like the lightning)
  vec2 bent = way + 0.40 * sqrt(away) * bend;
  float turn = atan(bent.y, bent.x) / 6.2831853 * SPOKES;
  float spoke = floor(turn + 0.5);
  float aside = abs(turn - spoke) * 6.2831853 / SPOKES * length(way);
  float longest = 0.35 + 0.60 * fract(sin(mod(spoke, SPOKES) * 12.9898 + mark.x) * 43758.5453);
  float width = 0.042 * max(1.0 - away / longest, 0.0);
  float crack = 1.0 - smoothstep(0.4 * width, width + 0.004, aside);
  crack = max(crack, 1.0 - smoothstep(0.05, 0.13, away + 0.08 * fine));
  crack *= step(away, longest);
  float charred = 1.0 - smoothstep(0.25, 0.95, away + 0.5 * (medium - 0.5) + 0.3 * (fine - 0.5));
  return mark.w * vec3(charred, crack, crack * mark.z * exp(-3.2 * away));
}

vec3 getStruck(vec2 p, float medium, float fine) {
  vec3 struck = vec3(0.0);
  vec2 bend = vec2(noise(p * 9.0), noise(p * 9.0 + 31.0)) - 0.5;
  for (int index = 0; index < MOST_STRIKES; index++) {
    if (index >= m_StrikeCount) {
      break;
    }
    struck = max(struck, getMark(p, m_Strikes[index], 0.95, bend, medium, fine));
  }
  for (int index = 0; index < MOST_CRATERS; index++) {
    if (index >= m_CraterCount) {
      break;
    }
    struck = max(struck, getMark(p, m_Craters[index], m_CraterForms[index].x, bend, medium, fine));
  }
  return struck;
}

// The hollows that meteors leave: how the ground leans (x, z), how deep it is (a rim: less than 0), and the
// light of their blast waves.
vec4 getHollow(vec2 p, float fine) {
  vec4 hollow = vec4(0.0);
  for (int index = 0; index < MOST_CRATERS; index++) {
    if (index >= m_CraterCount) {
      break;
    }
    vec4 crater = m_Craters[index];
    vec4 form = m_CraterForms[index];
    vec2 way = p - crater.xy;
    float away = length(way);
    float part = away / (0.56 * form.x) + 0.30 * (fine - 0.5);
    vec2 outwards = way / max(away, 0.001);
    // (down to the middle within the rim, down from the rim outside)
    float leaning = part < 1.0
        ? -sin(3.14159 * clamp(part, 0.0, 1.0))
        : 0.55 * sin(3.14159 * clamp(2.0 * part - 2.0, 0.0, 1.0));
    hollow.xy += crater.w * leaning * outwards;
    hollow.z = max(hollow.z, crater.w * (1.0 - smoothstep(0.35, 1.0, part)));
    hollow.z -= 0.45 * crater.w * smoothstep(0.95, 1.15, part) * (1.0 - smoothstep(1.25, 1.6, part));
    hollow.w += form.z * exp(-pow((away - form.y) / 0.055, 2.0));
  }
  return hollow;
}

// Land that nobody can build on, burst into slabs: its colour, and in lean how the slabs tilt (x, z).
vec3 getDamagedGround(vec2 p, float broadness, float medium, float fine, out vec2 lean) {
  vec2 bent = p + 0.30 * vec2(medium, broadness) + 0.06 * fine;
  vec3 slab = getBlock(bent * vec2(4.1, 2.8), 0.8);
  lean = 0.35 * (slab.yz - 0.5);
  vec3 soil = mix(m_DamagedSoil.rgb * (0.62 + 0.30 * medium + 0.50 * fine), m_DamagedSoil2.rgb, 0.40 * slab.y);
  return mix(m_DamageCracks.rgb, soil, smoothstep(0.02, 0.11, slab.x + 0.05 * (fine - 0.5)));
}

// Small flowers in groups: their colour and how much of the ground they cover.
vec4 getBlossoms(vec2 p, float perCell, float share, vec3 often, vec3 seldom) {
  vec2 grid = p * perCell;
  vec2 random = scatter(floor(grid) + 71.0);
  if (random.x >= share) {
    return vec4(0.0);
  }
  vec2 way = fract(grid) - 0.25 - 0.5 * random.yx;
  float blossom = 1.0 - smoothstep(0.10, 0.24, length(way));
  vec3 colour = fract(random.y * 7.0) < 0.62 ? often : seldom;
  return vec4(colour, blossom * (1.0 - smoothstep(0.5, 1.2, fwidth(grid.x))));
}

#import "pop2/land3d/Font.glsllib"

#ifdef LAYERED
#import "pop2/land3d/Layers.glsllib"
#endif

void main() {
  keepToArea(place);
  // (on an upright wall the patterns run along it and up)
  bool wall = normal.y == 0.0;
  for (int index = 0; index < m_PitCount && !wall; index++) {
    if (distance(place.xz, m_Pits[index].xy) < m_Pits[index].z) {
      discard;
    }
  }
  vec3 plate = vec3(0.5, 0.5, 0.0);
  vec2 fault = wall ? vec2(-1.0, 0.0) : getFault(place.xz, plate);
  if (fault.x > 0.0) { // (Fault.frag)
    discard;
  }
  vec2 p = wall ? vec2(place.x - place.z, place.y) : place.xz;
  vec3 up = normalize(normal);
  float steepness = length(up.xz);
  float across = place.x - place.z;
  float broad = layeredNoise(p * 0.7);
  float medium = layeredNoise(p * 2.6 + 11.0);
  float fine = layeredNoise(p * 13.0);

#ifdef LAYERED
  float slope = isEdge() ? 1.0 : 0.0;
  float flatLand = 1.0 - slope;
  float onFlat = 1.0;
  float covered = flatLand;
  float growth = 1.0;
  vec2 chooser = p + (vec2(fine, medium) - 0.5) * 0.04;
  if (!wall) {
    roundFieldCorners(chooser);
  }
  bool atFarmland = isFarmland(chooser);
  vec4 field = vec4(0.0);
  if (atFarmland) {
    field = floor(getKind(chooser).r * 255.0 + 0.5) == FARMLAND_1 ? m_Field1 : m_Field2;
  }
  vec3 colour = wall ? getBoardColour(place.y) : getLayerColour(place.y, field, broad);
#else
  vec3 sand = m_Sand.rgb * (0.70 + 0.35 * broad + 0.22 * fine);

  // The floor of the sea: the water leaves little to see.
  if (place.y < -0.12 && !wall) {
    float net = 1.0 - abs(noise(p * 3.6 + g_Time * 0.35) + noise(p * 4.3 - g_Time * 0.3) - 1.0);
    float gathered = 1.0 + 0.9 * smoothstep(-0.7, -0.1, place.y) * pow(net, 9.0);
    float floorSun = max(dot(up, m_ToSun), 0.0) * cloudShadow(place.xz, g_Time);
    vec3 floorLight = m_SkyLight.rgb * skyLight * (0.62 + 0.38 * up.y) + m_SunLight.rgb * floorSun;
    gl_FragColor = vec4(sand * 0.5 * floorLight * gathered, 1.0);
    return;
  }

  // Slopes: packed earth in layers, with rock breaking through higher up.
  float layers = noise(vec2(place.y * 19.0 + 2.5 * medium, (across) * 0.8));
  vec3 earth = mix(m_Coast.rgb, m_Sand.rgb, 0.45) * (0.42 + 0.55 * layers + 0.25 * fine);
  float gully = layeredNoise(vec2(across * 2.6, place.y * 0.55 + 7.0) + 0.25 * medium);
  earth *= 0.62 + 0.72 * smoothstep(0.30, 0.62, gully);
  float rocky = smoothstep(0.42, 0.58, medium + 0.10 * place.y) * smoothstep(0.45, 0.75, place.y);
  vec3 rock = mix(m_Hill.rgb, vec3(0.10, 0.085, 0.075), 0.65)
      * (0.45 + 0.8 * layeredNoise(vec2(place.y * 9.0, across) * 1.7));
  float slope = smoothstep(0.13, 0.30, steepness + 0.10 * (medium - 0.5));
  // Stones that stick in the slope, pebbles on the beach. (Only where they can be seen: they take time.)
  if (slope > 0.0) {
    vec3 stone = getBlock((wall ? p : vec2(across, 1.4 * place.y + 0.7 * (p.x + p.y))) * vec2(5.0, 7.5) + 0.3 * fine, 0.9);
    float inEarth = slope * smoothstep(0.86, 0.93, stone.y) * smoothstep(0.10, 0.24, stone.x);
    earth = mix(earth, mix(m_Sand.rgb, m_Hill.rgb, 0.55) * (0.55 + 0.75 * fine), 0.75 * inEarth);
  }
  if (slope < 1.0 && place.y < 0.45 && medium > 0.35) {
    vec3 pebble = getBlock(p * 13.0, 0.9);
    float onBeach = smoothstep(0.80, 0.88, pebble.y) * smoothstep(0.16, 0.34, pebble.x) * smoothstep(0.35, 0.6, medium);
    sand = mix(sand, m_Sand.rgb * mix(0.45, 1.15, pebble.z), 0.7 * onBeach);
  }
  vec3 colour = mix(sand, mix(earth, rock, m_Rock * rocky), slope);

  // The cover: on flat land everywhere above the beach, on the slopes of the hills in bands along the slope.
  float flatLand = 1.0 - smoothstep(0.10, 0.27, steepness + 0.12 * (fine - 0.5));
  float onFlat = smoothstep(0.24, 0.36, place.y + 0.10 * (medium - 0.5));
  float bands = 0.6 * noise(vec2(place.y * 13.0 + 3.0 * medium, (across) * 0.9)) + 0.4 * medium;
  float slopeEdge = mix(0.9, 0.1, m_CoverForm.x) + 0.35 * max(steepness - 0.4, 0.0);
  float onSlope = smoothstep(slopeEdge - 0.09, slopeEdge + 0.09, bands + 0.12 * (fine - 0.5))
      * smoothstep(0.42, 0.62, place.y + 0.25 * (medium - 0.5));
  float covered = mix(onSlope, onFlat, flatLand);
  float grain = mix(0.5, layeredNoise(p * 24.0), min(m_CoverForm.z, 1.0));
  vec3 cover = mix(m_SlopeCover.rgb, m_Cover.rgb, flatLand)
      * mix(0.60 + 0.35 * medium + 0.55 * grain, 1.05, m_Evenness);
  float fleck = 0.75 * noise(vec2(p.x * 31.0 + 3.0 * medium, p.y * 15.0)) + 0.25 * fine;
  cover = mix(cover, m_Flecks.rgb * (0.75 + 0.5 * grain),
      m_Flecks.a * flatLand * smoothstep(m_CoverForm.w - 0.05, m_CoverForm.w + 0.05, fleck));
  // (meadows: dry and damp corners, clumps, single blades that stand upright on the picture, flowers)
  float damp = layeredNoise(p * 0.42 + 23.0) + 0.35 * (medium - 0.5);
  cover *= mix(m_Lush.rgb, m_Sunny.rgb, smoothstep(0.34, 0.68, damp));
  float clump = layeredNoise(p * 4.7 + 41.0);
  float growth = mix(1.0, mix(0.66, 1.22, smoothstep(0.32, 0.66, clump)), max(m_Meadow.x, 0.35));
  float blade = 0.6 * noise(vec2(across * 34.0 + 5.0 * clump, (p.x + p.y) * 9.0))
      + 0.4 * noise(vec2(across * 71.0, (p.x + p.y) * 17.0 + 3.0 * clump));
  growth *= mix(1.0, 0.42 + 1.16 * blade, m_Meadow.x);
  // (on even ground only single tufts stand out)
  float tuft = smoothstep(0.52, 0.66, layeredNoise(p * 6.5 + 83.0));
  growth = mix(growth, mix(0.95 + 0.10 * blade, 0.56 + 0.90 * blade, tuft), m_Evenness);
  cover *= growth;

  bool ownFields = m_Field1.a > 0.0;
  vec2 chooser = p + (vec2(fine, medium) - 0.5) * (ownFields ? 0.10 : 0.25);
  if (ownFields && !wall) {
    roundFieldCorners(chooser);
  }
  bool atFarmland = isFarmland(chooser);
  if (!ownFields) {
    // (farmland and meadow run into each other farther than other ground)
    vec2 farther = p + (vec2(fine, medium) - 0.5) * vec2(0.6, 0.9);
    if (isFarmland(farther) ? !isSpecial(chooser) : atFarmland && !isSpecial(farther)) {
      chooser = farther;
      atFarmland = !atFarmland;
    }
  } else if (atFarmland && !wall) {
    vec4 field = floor(getKind(chooser).r * 255.0 + 0.5) == FARMLAND_1 ? m_Field1 : m_Field2;
    cover = mix(cover, field.rgb * growth, field.a * flatLand);
  }
  if (m_Meadow.y > 0.0 && flatLand > 0.5) {
    float share = m_Meadow.y * 0.55 * smoothstep(0.54, 0.70, layeredNoise(p * 1.1 + 57.0));
    vec4 blossoms = getBlossoms(p, 15.0, share, vec3(0.62, 0.60, 0.50), vec3(0.62, 0.42, 0.05));
    cover = mix(cover, blossoms.rgb, blossoms.a);
  }
  colour = mix(colour, cover, 0.95 * covered);
#endif
  vec4 special = wall ? vec4(0.0) : getSpecialGround(place, chooser);
  // (on farmland grows the same grass; the original's picture gives it a colour of its own)
  if (atFarmland) {
    special.rgb *= mix(1.0, 1.12 * growth, m_Meadow.x);
    special.a *= mix(1.0, 0.62, m_Meadow.x) * (1.0 - m_Field1.a);
  }

  vec3 fontGlow = vec3(0.0);
  float fontWater = 0.0;
  vec4 font = wall || place.y < 0.0 ? vec4(0.0) : getFontGround(place.xz, medium, fine, g_Time, fontGlow, fontWater);
  colour = mix(colour, font.rgb, font.a);
  special.a *= 1.0 - font.a;

  float road = 0.0;
  vec4 path = wall ? vec4(0.0) : getPath(place.xz, medium, fine, road);
  path.a *= max(flatLand * onFlat, road);
  colour = mix(colour, path.rgb, path.a);
  special.a *= 1.0 - path.a;

  vec2 mireLean = vec2(0.0);
  float mireWet = 0.0;
  vec4 mire = wall || place.y < 0.0 ? vec4(0.0) : getMarshGround(place.xz, medium, fine, g_Time, mireLean, mireWet);
  mire.a *= flatLand * (1.0 - path.a);
  colour = mix(colour, mire.rgb, mire.a);
  special.a *= 1.0 - mire.a;

  // Damaged ground, and the rock of volcanoes: dark blocks with cracks between them, large ones and small ones.
  float sloping = 1.0;
  vec4 volcanic = getVolcanic(place.xz, sloping) * (wall ? 0.0 : 1.0);
  if (fault.y > 0.0) { // (the edge of a crack has burst and is hot)
    float rim = 1.0 - smoothstep(0.0, 0.05 + 0.13 * fault.y, -fault.x + 0.14 * (fine - 0.5) + 0.10 * (medium - 0.5));
    volcanic.r = max(volcanic.r, 0.9 * rim * smoothstep(0.62, 0.95, fault.y));
    // (the turf has come off along the joints of the plates, and some lie lower than others)
    float bare = plate.z * (1.0 - smoothstep(0.012, 0.050, -fault.x + 0.05 * (fine - 0.5)));
    colour = mix(colour, m_PathEarth.rgb * (0.40 + 0.45 * fine + 0.35 * medium), bare);
    colour *= 1.0 - 0.45 * plate.z * plate.x * plate.x;
    volcanic.b = max(volcanic.b, smoothstep(0.55, 0.95, fault.y) * 0.60 * exp(9.0 * fault.x));
  }
  float damaged = smoothstep(0.25, 0.60, volcanic.a * (0.75 + 0.5 * medium)) * (1.0 - special.a) * (1.0 - mire.a) * (1.0 - path.a);
  vec2 tilt = vec2(0.0);
  damaged *= step(0.0, place.y);
  if (damaged > 0.0) {
    colour = mix(colour, getDamagedGround(p, broad, medium, fine, tilt), damaged);
  }
  float rockHere = smoothstep(0.30, 0.55, volcanic.r + 0.35 * (fine - 0.5));
  vec2 scorched = wall || place.y < 0.0 ? vec2(0.0) : getScorched(place.xz);
  float burst = smoothstep(0.10, 0.24, scorched.x + 0.22 * (medium - 0.5) + 0.10 * (fine - 0.5)) * step(0.001, scorched.x);
  rockHere = max(rockHere, burst);
  special.a *= 1.0 - burst;
  float levelRock = 0.0;
  vec3 large = vec3(1.0, 0.5, 0.5);
  vec3 small = large;
  vec2 cragged = vec2(0.0);
  if (rockHere > 0.0) {
    vec2 bent = p + 0.22 * vec2(medium, fine);
    large = getBlock(bent * 2.1, 1.0);
    small = getBlock(bent * 6.3 + 17.0, 1.0);
    vec3 lavaStone = mix(vec3(0.050, 0.051, 0.058), vec3(0.098, 0.093, 0.095), 0.35 * large.y + 0.65 * small.y);
    lavaStone *= (0.65 + 0.70 * fine) * (0.55 + 0.45 * skyLight);
    lavaStone *= mix(0.22, 1.0, smoothstep(0.0, 0.16, large.x)) * mix(0.55, 1.0, smoothstep(0.0, 0.18, small.x));
    // (level rock is smooth and pale with ash: seen at once from above, however dark the slopes beside it are)
    levelRock = (1.0 - smoothstep(0.10, 0.55, sloping + 0.25 * (fine - 0.5))) * (1.0 - smoothstep(0.14, 0.32, steepness));
    vec3 ash = vec3(0.150, 0.143, 0.138) * (0.50 + 0.42 * broad + 0.26 * medium + 0.36 * fine);
    ash *= mix(0.62, 1.0, smoothstep(0.0, 0.07, large.x));
    if (levelRock < 1.0 && burst == 0.0) {
      vec3 crag = getCrags(place.xz, place.y, fine, cragged);
      vec3 stone = mix(vec3(0.074, 0.071, 0.074), vec3(0.150, 0.143, 0.144), 0.55 * crag.z + 0.45 * small.y);
      stone *= 1.0 + 0.55 * (1.0 - smoothstep(0.0, 0.07, crag.y));
      stone *= (0.80 + 0.40 * fine) * (0.45 + 0.55 * skyLight);
      stone *= mix(0.16, 1.0, smoothstep(0.0, 0.20, crag.x)) * mix(0.62, 1.0, smoothstep(0.0, 0.10, small.x));
      lavaStone = mix(stone, lavaStone, levelRock);
      cragged *= 1.0 - levelRock;
      large.x = mix(crag.x, large.x, levelRock);
    }
    lavaStone = mix(lavaStone, ash, levelRock);
    colour = mix(colour, lavaStone, rockHere);
  }

  // Under the fungus the ground rots; its threads run through it.
  float rotten = wall ? 0.0 : texture2D(m_Fungus, place.xz / CELLS).r;
  if (rotten > 0.0) {
    rotten = smoothstep(0.22, 0.48, rotten + 0.55 * (medium - 0.5) + 0.25 * (fine - 0.5)) * (1.0 - rockHere);
    float thread = 1.0 - abs(2.0 * layeredNoise(p * 5.5 + 0.8 * vec2(fine, medium)) - 1.0);
    vec3 rot = mix(vec3(0.052, 0.034, 0.036) * (0.55 + 0.9 * fine), vec3(0.30, 0.25, 0.21), 0.55 * smoothstep(0.88, 0.99, thread));
    colour = mix(colour, rot, 0.80 * rotten);
  }

  // Soil torn up by a whirlwind: dark, churned, without a clear edge.
  float torn = wall || place.y < 0.0 ? 0.0 : getTorn(place.xz);
  if (torn > 0.0) {
    float crumbled = layeredNoise(p * 4.6 + 0.5 * vec2(medium, fine));
    float sunny = crumbled - layeredNoise(p * 4.6 + 0.5 * vec2(medium, fine) + 0.10 * normalize(m_ToSun.xz));
    torn = smoothstep(0.12, 0.62, torn + 0.50 * (medium - 0.5) + 0.75 * (crumbled - 0.5)) * (1.0 - rockHere);
    vec3 soil = mix(m_Coast.rgb, vec3(0.15, 0.092, 0.052), 0.68) * (0.22 + 0.95 * crumbled);
    soil *= clamp(1.0 + 3.6 * sunny, 0.35, 1.7);
    colour = mix(colour, soil, 0.90 * torn);
    special.a *= 1.0 - torn;
  }

  // Earth and cracks around the rocks.
  vec2 broken = wall || place.y < 0.0 ? vec2(0.0) : getRockGround(place.xz, medium, fine) * (1.0 - rockHere);
  if (broken.x + broken.y > 0.0) {
    colour = mix(colour, m_PathEarth.rgb * (0.26 + 0.50 * medium + 0.50 * fine), 0.92 * broken.x);
    colour *= 1.0 - 0.82 * broken.y;
    special.a *= 1.0 - max(broken.x, broken.y);
  }

  vec3 struck = wall || place.y < 0.0 ? vec3(0.0) : getStruck(place.xz, medium, fine);
  colour = mix(colour, vec3(0.040, 0.030, 0.024) * (0.6 + 0.9 * fine), 0.88 * struck.x);
  colour *= 1.0 - 0.85 * struck.y;
  vec4 hollow = wall || place.y < 0.0 ? vec4(0.0) : getHollow(place.xz, fine);
  colour *= 1.0 - 0.70 * hollow.z;
  special.a *= 1.0 - max(struck.x, struck.y);

  // Wind: gusts run in waves through the grass, and what is loose blows close over the ground.
  vec2 storm = wall || place.y < 0.0 ? vec2(0.0) : windAt(place.xz);
  float force = length(storm);
  if (force > 0.0) {
    vec2 ahead = storm / force;
    vec2 q = vec2(dot(p, ahead), dot(p, vec2(-ahead.y, ahead.x)));
    float wave = 0.7 * layeredNoise(vec2(1.05 * q.x - 5.2 * g_Time, 0.34 * q.y)) + 0.3 * layeredNoise(vec2(2.6 * q.x - 12.0 * g_Time, 0.9 * q.y));
    colour *= 1.0 + force * covered * m_Meadow.x * (1.0 - special.a) * (0.85 * smoothstep(0.38, 0.62, wave) - 0.32);
    float drift = layeredNoise(vec2(0.45 * q.x - 3.4 * g_Time, 2.6 * q.y + 0.6 * wave));
    drift = smoothstep(0.46, 0.66, drift + 0.30 * (wave - 0.5));
    colour = mix(colour, m_Drift.rgb * 0.62, m_Drift.a * min(force, 1.0) * drift * (1.0 - rockHere));
  }

  // Fresh sand, darker where it is still running.
  float poured = smoothstep(0.0, 0.30, freshSand * 1.3 - 0.75 * medium * (1.0 - 0.5 * freshSand) - 0.05);
  poured *= 1.0 - max(broken.x, broken.y);
  float running = 0.5;
  if (poured > 0.0) {
    vec2 downhill = up.xz / max(steepness, 0.12);
    running = mix(fine, runningSand(p, downhill), smoothstep(0.3, 0.8, freshSand));
    vec3 pouring = mix(m_Sand.rgb * vec3(0.86, 0.78, 0.70), mix(vec3(0.085, 0.075, 0.070), vec3(0.150, 0.143, 0.138), levelRock), rockHere);
    colour = mix(colour, pouring * (0.55 + 0.75 * running), poured * (1.0 - rockHere * mix(0.85, 0.5, levelRock)));
  }

  // The beach is wet as far as the waves reach.
  float wet = 1.0 - smoothstep(0.02, 0.10 + 0.05 * medium, place.y);
#ifdef LAYERED
  if (place.y >= 0.0 && !wall) {
    wet *= getSpray();
  }
#endif
  vec2 flood = wall || place.y < 0.0 ? vec2(0.0) : getWaveTrail(place.xz);
  float soaked = smoothstep(0.10, 0.45, flood.y + 0.35 * (medium - 0.5));
  wet = max(wet, 0.85 * soaked);
  colour *= mix(1.0, 0.50, wet);

  const float STEP = 0.012;
  float ripples = mix(1.0 - slope, m_CoverForm.y, covered) * (1.0 - path.a) * (1.0 - mire.a) * (1.0 - 0.5 * special.a) * (1.0 - poured) * (1.0 - damaged) * (1.0 - rockHere);
  float crumbs = mix(1.0, m_CoverForm.z, covered * (1.0 - poured)) * (1.0 - mire.a * mireWet);
#ifdef LAYERED
  ripples = 0.0;
  crumbs *= wall ? 1.0 : 0.12;
#endif
  ripples *= 1.0 - font.a;
  crumbs *= 1.0 - fontWater;
  float here = smallShapes(p, ripples, crumbs);
  vec2 lean = vec2(
      smallShapes(p + vec2(STEP, 0.0), ripples, crumbs) - here,
      smallShapes(p + vec2(0.0, STEP), ripples, crumbs) - here);
  vec3 bumped = normalize(up - vec3(lean.x, 0.0, lean.y) / STEP * (0.75 + 0.8 * slope));
  float tilting = burst > 0.0 ? 1.15 : 0.25;
  bumped = normalize(bumped + rockHere * (1.0 - 0.88 * levelRock) * (0.7 * vec3(up.x, 0.0, up.z) + vec3(
      cragged.x + tilting * (large.y - 0.5) + 1.15 * (small.y - 0.5), 0.0,
      cragged.y + tilting * (large.z - 0.5) + 1.15 * (small.z - 0.5))));
  bumped = normalize(bumped + poured * 1.6 * vec3(dFdx(running) + dFdy(running), 0.0, dFdy(running) - dFdx(running)));

  bumped = normalize(bumped + damaged * (1.0 - rockHere) * (1.0 - poured) * vec3(tilt.x, 0.0, tilt.y));
  bumped = normalize(bumped + 1.1 * vec3(hollow.x, 0.0, hollow.y));
  bumped = normalize(bumped + 1.3 * plate.z * vec3(plate.x - 0.5, 0.0, plate.y - 0.5));

  float flatLight = dot(m_SkyLight.rgb + m_SunLight.rgb * m_ToSun.y, vec3(0.3, 0.6, 0.1));
  float sky = skyLight * (0.62 + 0.38 * bumped.y);
  float sun = max(dot(bumped, m_ToSun), 0.0) * cloudShadow(place.xz, g_Time);
  vec3 light = m_SkyLight.rgb * sky + m_SunLight.rgb * sun;
  light *= stormShade(place.xz);
  light += flashLight(place, bumped);
  if (wall) { // (the cut through the earth is no slope of the land: the sun does not matter much)
    light = mix(light, vec3(flatLight) * (normal.x > 0.5 ? 0.42 : 0.62), 0.75);
  }
#ifdef LAYERED
  if (!wall) {
    light *= getEdgeShade();
  }
#endif
  colour *= light;
  colour += fontGlow * stormShade(place.xz);
  if (mire.a > 0.0) { // (the sky in the water of a swamp)
    vec3 smoothWater = normalize(vec3(-0.30 * mireLean.x, 1.0, -0.30 * mireLean.y));
    float glint = pow(max(dot(smoothWater, normalize(m_ToSun + vec3(0.6124, 0.5, 0.6124))), 0.0), 60.0);
    colour += mire.a * mireWet * (0.055 * m_SkyLight.rgb + 0.10 * abs(mireLean.x + mireLean.y) * m_SkyLight.rgb
        + 0.20 * glint * m_SunLight.rgb) * stormShade(place.xz);
  }
  if (soaked > 0.0) {
    // (water that stands between the blades and runs back to the sea)
    float puddles = smoothstep(0.50, 0.62, layeredNoise(p * 1.9 + 71.0)) * (1.0 - slope);
    float glint = pow(max(dot(normalize(bumped + vec3(0.0, 1.5 * puddles, 0.0)), normalize(m_ToSun + vec3(0.6124, 0.5, 0.6124))), 0.0), 24.0);
    colour = mix(colour, 0.35 * colour + 0.42 * m_SkyLight.rgb, 0.55 * soaked * puddles);
    colour += m_SunLight.rgb * glint * 0.16 * soaked;
    // (and falls over the edges of the land)
    float falling = noise(vec2(across * 15.0 + 1.5 * medium, place.y * 2.2 + 1.5 * g_Time))
        * 0.6 + 0.4 * noise(vec2(across * 37.0 + 2.0 * fine, place.y * 6.0 + 2.6 * g_Time));
    float falls = slope * smoothstep(0.55, 0.95, flood.y) * smoothstep(0.50, 0.72, falling);
    float washed = max(getLace(p, flood.x, g_Time) * smoothstep(0.02, 0.2, flood.x), 0.60 * falls);
    colour = mix(colour, vec3(0.80, 0.82, 0.78) * light * 0.40, washed);
  }
  // (the pictures of special ground already show the light on flat land)
  vec3 specialColour = special.rgb * dot(light, vec3(0.3, 0.6, 0.1)) / flatLight * (0.86 + 0.28 * fine);
  colour = mix(colour, specialColour, 0.92 * special.a * (1.0 - poured));

  // Light that the waves gather on the shallow floor.
  float under = smoothstep(0.0, -0.10, place.y);
  float net = 1.0 - abs(noise(p * 3.6 + g_Time * 0.35) + noise(p * 4.3 - g_Time * 0.3) - 1.0);
  colour *= 1.0 + 0.9 * under * smoothstep(-0.7, -0.1, place.y) * pow(net, 9.0);

  colour += vec3(5.0, 0.95, 0.06) * struck.z;
  colour += vec3(1.5, 1.25, 0.85) * hollow.w;

  if (scorched.y > 0.0) {
    float flicker = 0.85 + 0.3 * noise(place.xz * 0.9 + g_Time * 1.3);
    float heat = scorched.y * flicker;
    colour *= 1.0 - 0.45 * burst;
    float crack = 1.0 - smoothstep(0.02, 0.04 + 0.17 * heat, large.x + 0.06 * (fine - 0.5));
    float thin = (1.0 - smoothstep(0.0, 0.10, small.x)) * smoothstep(0.35, 0.8, heat);
    colour = mix(colour, glowOf(0.32 + 0.75 * heat), burst * max(crack, 0.6 * thin) * smoothstep(0.03, 0.20, heat));
    // (the earth burns along the edge)
    float edge = 1.0 - abs(2.0 * burst - 1.0);
    colour += vec3(3.2, 0.62, 0.04) * edge * edge * smoothstep(0.10, 0.30, heat / max(scorched.x, 0.05)) * smoothstep(0.35, 0.65, medium);
    colour += vec3(0.8, 0.11, 0.008) * burst * heat * heat;
  }

  // Lava shines by itself: in its stream under a broken crust, in the cracks beside it, and on the rock around.
  if (volcanic.b > 0.0) {
    float flicker = 0.85 + 0.3 * noise(place.xz * 0.7 + g_Time * 0.9);
    // (on rock only close by, or the whole mountain would turn red)
    float near = mix(volcanic.b, volcanic.b * volcanic.b * volcanic.b, rockHere);
    colour += colour * mix(vec3(1.6, 0.35, 0.0), vec3(5.0, 1.05, 0.0), rockHere) * near * flicker + vec3(0.050, 0.006, 0.0) * near;
    float crack = rockHere * (1.0 - smoothstep(0.0, 0.10, large.x)) * smoothstep(0.18, 0.55, volcanic.b + 0.30 * (medium - 0.5));
    colour += vec3(3.4, 0.62, 0.04) * crack * flicker;
    if (volcanic.g > 0.0) {
      vec2 downhill = up.xz / max(steepness, 0.25);
      float pattern = runningLava(place.xz, downhill, g_Time);
      float heat = clamp(volcanic.g * 0.92 + 1.9 * (pattern - 0.5), 0.0, 1.0);
      // (where it stands it has a crust of plates, bright in the gaps)
      float standing = rockHere * (1.0 - smoothstep(0.10, 0.45, steepness));
      if (standing > 0.0) {
        vec3 plate = getBlock(place.xz * 2.3 + 0.35 * vec2(medium, fine) + 0.12 * sin(0.5 * g_Time + place.zx), 1.0);
        heat = mix(heat, 0.55 * heat + 0.12 * plate.y + 0.55 * (1.0 - smoothstep(0.0, 0.22, plate.x)), 0.85 * standing);
      }
      float covering = smoothstep(0.03, 0.14, volcanic.g + 0.25 * (fine - 0.5));
      colour = mix(colour, glowOf(heat), covering);
    }
  }

  gl_FragColor = vec4(colour, 1.0);
}
