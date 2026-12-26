#import "Common/ShaderLib/GLSLCompat.glsllib"

#define ENABLE_PBRLightingUtils_getWorldPosition 1
#define ENABLE_PBRLightingUtils_getLocalPosition 1
#define ENABLE_PBRLightingUtils_getWorldNormal 1
#define ENABLE_PBRLightingUtils_getWorldTangent 1
#define ENABLE_PBRLightingUtils_getTexCoord 1
#define ENABLE_PBRLightingUtils_readPBRSurface 1
#define ENABLE_PBRLightingUtils_computeDirectLightContribution 1
#define ENABLE_PBRLightingUtils_computeProbesContribution 1
#import "Common/ShaderLib/module/pbrlighting/PBRLightingUtils.glsllib"
#import "Shaders/Dirt.glsllib"

uniform vec4 g_LightData[NB_LIGHTS];
uniform vec3 g_CameraPosition;

uniform mat4 m_ToUnit;
uniform vec4 m_Cast;
uniform float m_CastMetallic;
uniform float m_CastLevel;
uniform vec4 m_Dulled;
uniform vec4 m_Growth;
uniform vec4 m_OldGrowth;
uniform vec4 m_Condition;
uniform vec3 m_Grain;

// Tilts the normal by a height field given per pixel, both in world units.
vec3 emboss(vec3 n, vec3 at, float height) {
    vec3 dx = dFdx(at);
    vec3 dy = dFdy(at);
    vec3 r1 = cross(dy, n);
    vec3 r2 = cross(n, dx);
    float area = dot(dx, r1);
    vec3 slope = sign(area) * (dFdx(height) * r1 + dFdy(height) * r2);
    return normalize(abs(area) * n - slope);
}

// Noise lives on a grid; turned off-axis, the grid no longer shows on flat faces.
const mat3 ASKEW = mat3(0.36, 0.48, -0.80, -0.80, 0.60, 0.0, 0.48, 0.64, 0.60);

// Round pits of varied size, scattered one or none to a cell: 0 on the surface, 1 at the bottom.
float pitted(vec3 p) {
    vec3 cell = floor(p);
    vec3 f = p - cell;
    float deepest = 0.0;
    for (int x = -1; x <= 1; x++) {
        for (int y = -1; y <= 1; y++) {
            for (int z = -1; z <= 1; z++) {
                vec3 c = vec3(float(x), float(y), float(z));
                float chance = hash31(cell + c);
                vec3 spot = c + 0.2 + 0.6 * vec3(fract(chance * 17.0), fract(chance * 113.0), fract(chance * 711.0));
                float size = 0.62 * fract(chance * 53.0);
                deepest = max(deepest, 1.0 - smoothstep(0.0, size + 0.001, length(f - spot)));
            }
        }
    }
    return deepest;
}

void weather(inout PBRSurface s) {
    // One model, several metals: keep the light and dark of its texture, change what it is made of.
    float shade = clamp(dot(s.albedo, vec3(0.2126, 0.7152, 0.0722)) / m_CastLevel, 0.25, 1.6);
    s.albedo = mix(s.albedo, m_Cast.rgb * shade, m_Cast.a);
    s.metallic = mix(s.metallic, m_CastMetallic, m_Cast.a);

    vec3 p = (m_ToUnit * vec4(lPosition, 1.0)).xyz;
    vec3 q = ASKEW * p + m_Grain;
    float broad = noise3(q * 4.6);
    float middle = noise3(q.zxy * 13.0 + broad * 1.6 + 7.0);
    float fine = noise3(ASKEW * q * 41.0 + 3.0);

    // The whole surface loses its colour and shine, a little unevenly.
    float worn = m_Condition.x * (0.70 + 0.60 * middle);
    s.albedo *= mix(vec3(1.0), m_Dulled.rgb, clamp(worn, 0.0, 1.0));
    s.roughness = clamp(s.roughness + m_Condition.z * (1.0 - s.roughness) * (0.75 + 0.5 * broad), 0.04, 1.0);

    // Growth spreads out from the places where noise runs high.
    float field = 0.52 * broad + 0.33 * middle + 0.15 * fine;
    float shore = mix(0.74, 0.30, m_Condition.y);
    float some = step(0.001, m_Condition.y);
    float grown = some * smoothstep(shore, shore + 0.055, field);
    float rim = some * smoothstep(shore - 0.07, shore, field) * (1.0 - grown);
    vec3 crust = mix(m_Growth.rgb, m_OldGrowth.rgb, smoothstep(0.40, 0.66, noise3(q * 9.0 + 23.0)));
    s.albedo = mix(s.albedo * (1.0 - 0.45 * rim), crust * (0.70 + 0.55 * fine), grown);
    s.metallic *= 1.0 - max(grown, 0.35 * rim);
    s.roughness = mix(s.roughness, 0.94, grown);
#ifdef SPECGLOSSPIPELINE
    s.specularColor = mix(s.specularColor, vec3(0.04), grown);
#endif

    // Crust stands proud of the metal, pits eat into it.
    float scale = length(fwidth(s.position)) / max(length(fwidth(p)), 1e-7);
    float pits = pitted(q * 19.0) * smoothstep(0.30, 0.62, middle);
    float height = grown * (0.005 + 0.007 * fine) - pits * 0.007 * m_Condition.w;
    s.normal = emboss(s.normal, s.position, height * scale);
    s.NdotV = clamp(abs(dot(s.normal, s.viewDir)), 0.001, 1.0);
    s.albedo *= 1.0 - 0.40 * pits * m_Condition.w;
}

#ifdef GHOST
uniform vec4 m_Ghost;
uniform vec4 m_Span;
uniform float m_Past;
uniform vec4 m_PastMist;

/** How firmly it stands here, or less than 0 where there is nothing. */
float standing(vec3 at) {
    vec3 u = (m_ToUnit * vec4(lPosition, 1.0)).xyz / m_Span.xyz + 0.5;
    float up = clamp(u.y, 0.0, 1.0);
    float speck = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    float chunk = 0.62 * noise3(at * vec3(2.3, 3.6, 2.3)) + 0.26 * noise3(at * 8.0) + 0.12 * speck;

    // Never past the last spot anyone has seen, and crumbling towards it.
    float metres = m_Span.x * m_Span.w;
    float edge = min(u.x - m_Ghost.x, m_Ghost.y - u.x) * metres;
    float held = smoothstep(0.0, 0.55, edge);

    // Little seen: a line along the foot, a hint of the top, scraps between. Well seen: all of it.
    float outline = max(1.0 - up * 3.0, smoothstep(0.90, 0.97, up) * 0.75);
    float there = mix(1.0, m_Ghost.z * 1.45 + 0.42 * outline, m_Ghost.w) * held;
    // It rises from the ground as the present goes.
    float risen = smoothstep(0.0, 1.0, m_Past * 1.9 - 0.75 * up - 0.15);
    float nearby = smoothstep(0.35, 1.25, distance(at, g_CameraPosition));
    if (edge < 0.0 || chunk > there * 1.05 || speck >= risen * nearby) {
        return -1.0;
    }
    return smoothstep(0.12, 0.85, m_Ghost.z) * (0.55 + 0.45 * held) * risen;
}
#endif

void main() {
    vec3 at = PBRLightingUtils_getWorldPosition();
#ifdef GHOST
    float firm = standing(at);
#endif
    PBRSurface surface = PBRLightingUtils_createPBRSurface(normalize(g_CameraPosition - at));
    PBRLightingUtils_readPBRSurface(surface);
    weather(surface);
    PBRLightingUtils_calculatePreLightingValues(surface);
    for (int i = 0; i < NB_LIGHTS; i += 3) {
        PBRLightingUtils_computeDirectLightContribution(g_LightData[i], g_LightData[i + 1], g_LightData[i + 2], surface);
    }
    PBRLightingUtils_computeProbesContribution(surface);
    vec3 lit = surface.bakedLightContribution + surface.directLightContribution
            + surface.envLightContribution + surface.emission;
#ifdef GHOST
    if (firm < 0.0) {
        discard; // only now: pixels beside this one have been measuring slopes against it
    }
    float shape = 0.78 + 0.32 * surface.normal.y + 0.22 * dot(surface.normal, surface.viewDir);
    lit = mix(m_PastMist.rgb * shape * 1.12, lit, firm);
#endif
    gl_FragColor = vec4(lit, 1.0);
}
