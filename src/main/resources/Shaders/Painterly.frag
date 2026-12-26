#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Shaders/Daylight.glsllib"

uniform vec3 g_CameraPosition;

#if defined(TERRAIN) || (defined(CUT_AWAY) && !defined(GRASS))
uniform sampler2D m_DigMap;
uniform vec4 m_DigBounds;
#endif

#ifdef TERRAIN
uniform sampler2D m_Trodden; // where people of the past have worn the grass away
#endif

#ifdef DISSOLVE
uniform vec2 m_Fade; // how far along, and 1 to go or -1 to come
#endif

#ifdef COIL_GLOW
uniform vec4 m_Glow; // x, z, radius, intensity
uniform vec4 m_GlowTint;
#endif

#ifdef LAMP
uniform vec4 m_Lamp; // position, reach
uniform vec4 m_LampColor;
#endif

#ifdef TIMBER
uniform vec3 m_Grain; // unit direction the fibres run
#endif

varying vec3 vWorld;
varying vec3 vNormal;
varying vec4 vColor;

void main() {
#ifdef DISSOLVE
    float speck = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    if ((speck - m_Fade.x) * m_Fade.y < 0.0) {
        discard;
    }
#endif
    vec3 n = normalize(vNormal);
    vec3 toEye = normalize(g_CameraPosition - vWorld);
    vec4 tint = clamp(vColor, 0.0, 1.0); // MSAA can extrapolate past 0, and pow() of that is NaN
    vec3 albedo = pow(tint.rgb, vec3(2.2)); // vertex tints are authored in sRGB
    float wrap = 0.18;
    float translucency = 0.0;

#if defined(CUT_AWAY) && !defined(TERRAIN) && !defined(GRASS)
    if (texture2D(m_DigMap, (vWorld.xz - m_DigBounds.xy) * m_DigBounds.zw).r > 0.5) {
        discard; // it lay on turf that has since been lifted
    }
#endif

#ifdef TERRAIN
    vec4 spade = texture2D(m_DigMap, (vWorld.xz - m_DigBounds.xy) * m_DigBounds.zw);
    float lived = 0.0;
    if (m_Past > 0.0) { // the turf closes again over anything dug since
        spade *= 1.0 - m_Past;
        lived = m_Past * texture2D(m_Trodden, (vWorld.xz - m_DigBounds.xy) * m_DigBounds.zw).r;
    }
    float dig = spade.r;
    if (dig > 0.5) {
        discard; // a real hole: the crater mesh shows through
    }
    vec2 p = vWorld.xz;
    float broad = fbm2(p * 0.33);
    float fine = noise2(p * 3.7);
    float grit = noise2(p * 17.0);
    float strokes = noise2(vec2(p.x * 31.0 + p.y * 9.0, p.y * 9.0 - p.x * 3.0));
    float blades = noise2(vec2(p.x * 64.0 - p.y * 17.0, p.y * 21.0 + p.x * 6.0));

    albedo *= (0.78 + 0.44 * broad) * (0.74 + 0.28 * strokes + 0.24 * blades);
    albedo = mix(albedo, albedo * vec3(1.14, 1.05, 0.78), smoothstep(0.55, 0.85, broad) * 0.5);

    vec3 mud = mix(vec3(0.165, 0.085, 0.040), vec3(0.330, 0.190, 0.092), fine);
    mud *= 0.80 + 0.40 * grit;
    float pebbles = smoothstep(0.86, 0.93, noise2(p * 13.7)) * (1.0 - smoothstep(0.02, 0.20, max(dig, spade.a)));
    mud = mix(mud, vec3(0.42, 0.37, 0.29), pebbles * 0.55); // trodden paths only, not fresh earth
    float bare = smoothstep(0.38, 0.62, tint.a * (1.0 - 0.8 * m_Past) + (broad - 0.5) * 0.55 + (fine - 0.5) * 0.30);
    bare = max(bare, smoothstep(0.25, 0.75, lived + (fine - 0.5) * 0.4));
    bare = max(bare, smoothstep(0.10, 0.34, dig + (fine - 0.5) * 0.14));
    if (spade.a > 0.004) { // a refilled hole: bruised turf, a dark spade-cut seam, crumbs brushed about
        float q = 2.0 * (1.0 - spade.a); // 0 at the centre, 1 at the old rim
        float edge = q + (fine - 0.5) * 0.30 + (grit - 0.5) * 0.16;
        float plug = 1.0 - smoothstep(0.88, 1.02, edge);
        float seam = smoothstep(0.76, 0.93, edge) * (1.0 - smoothstep(1.00, 1.22, edge));
        float crumbs = smoothstep(0.60, 0.80, noise2(p * 24.0) * 0.7 + fine * 0.3) * (1.0 - smoothstep(0.9, 1.9, q));
        albedo = mix(albedo, albedo * vec3(1.22, 0.98, 0.66), plug * 0.75);
        bare = max(bare, max(seam * 0.72, crumbs * 0.62));
    }
    // Where a trench has grown over: younger, paler turf inside a line that never quite closed.
    float grown = smoothstep(0.004, 0.028, dig) * (1.0 - smoothstep(0.036, 0.075, dig));
    albedo = mix(albedo, albedo * vec3(1.26, 1.10, 0.80), grown * (0.55 + 0.35 * fine));
    float line = 4.0 * grown * (1.0 - grown) * (1.0 - smoothstep(0.024, 0.032, dig));
    bare = max(bare, line * 0.42 * smoothstep(0.25, 0.70, fine * 0.6 + grit * 0.4));
    albedo = mix(albedo, mud, bare);
    albedo *= mix(0.52, 1.0, smoothstep(-0.05, 0.28, vWorld.y)); // damp earth by the water
#endif

#ifdef HILLS
    // Patchwork of hedged fields and woods on the far valley sides.
    vec2 q = vWorld.xz + 26.0 * vec2(noise2(vWorld.zx * 0.011), noise2(vWorld.xz * 0.013));
    q = mat2(0.94, 0.34, -0.34, 0.94) * q / vec2(74.0, 52.0);
    q.x += 0.5 * mod(floor(q.y), 2.0);
    float id = hash21(floor(q) + 3.0);
    vec2 cell = fract(q);
    vec2 toEdge = min(cell, 1.0 - cell) * vec2(74.0, 52.0);
    vec3 field = mix(vec3(0.80, 0.98, 0.72), vec3(1.42, 1.18, 0.62), smoothstep(0.62, 0.95, id));
    field *= 0.84 + 0.34 * fract(id * 7.7);
    albedo *= field * (0.86 + 0.28 * fbm2(vWorld.xz * 0.09));
    float wood = smoothstep(0.60, 0.66, fbm2(vWorld.xz * 0.013 + 4.0));
    float hedge = 1.0 - smoothstep(1.2, 3.0, min(toEdge.x, toEdge.y) + 1.6 * noise2(vWorld.xz * 0.6));
    float canopy = 0.55 + 0.75 * noise2(vWorld.xz * 0.30);
    albedo = mix(albedo, vec3(0.050, 0.098, 0.032) * canopy * 1.5, max(wood, hedge * 0.85));
#endif

#ifdef MOSS
    float speckle = noise2(vWorld.xz * 9.0 + vWorld.y * 7.0);
    float patches = fbm2(vWorld.xz * 1.3 + vWorld.y * 1.9);
    albedo *= 0.80 + 0.40 * speckle;
    float moss = smoothstep(0.35, 0.80, n.y * 0.75 + (patches - 0.42) * 1.5);
    albedo = mix(albedo, vec3(0.135, 0.205, 0.045) * (0.75 + 0.6 * speckle), moss * 0.85);
    float lichen = smoothstep(0.80, 0.88, noise2(vWorld.xz * 4.1 - vWorld.y * 5.3));
    albedo = mix(albedo, vec3(0.62, 0.55, 0.28), lichen * 0.45);
#endif

#ifdef SOIL
    // Freshly cut earth: crumbs, scrape marks and the odd small stone.
    vec2 cutAt = vWorld.xz + vWorld.y * vec2(0.9, -0.7);
    float clump = fbm2(cutAt * 6.0);
    float crumb = noise2(cutAt * 38.0);
    float scrape = noise2(vec2(cutAt.x * 7.0 + cutAt.y * 3.0, cutAt.y * 46.0 - cutAt.x * 20.0));
    albedo *= 0.55 + 0.38 * clump + 0.36 * crumb + 0.20 * scrape;
    float stone = smoothstep(0.90, 0.95, noise2(cutAt * 23.0 + 5.0));
    albedo = mix(albedo, vec3(0.27, 0.235, 0.185) * (0.7 + 0.5 * crumb), stone * 0.6);
#endif

#ifdef TIMBER
    float along = dot(vWorld, m_Grain);
    vec3 side = vWorld - m_Grain * along;
    vec3 level = normalize(cross(m_Grain, vec3(0.0, 1.0, 0.0)) + vec3(0.0, 1e-4, 0.0));
    float across = dot(side, level);
#ifdef CLOTH
    // Sun-bleached canvas: a visible weave up close, old stains everywhere.
    float down = across + vWorld.y;
    float near = clamp(1.7 - distance(vWorld, g_CameraPosition) * 1.3, 0.0, 1.0);
    albedo *= 1.0 + near * 0.13 * sin(along * 2300.0) * sin(down * 2300.0);
    albedo *= 0.86 + 0.24 * fbm2(vec2(along, down) * 5.0);
    float stain = smoothstep(0.56, 0.74, fbm2(vec2(along, down) * 3.1 + 11.0));
    albedo = mix(albedo, albedo * vec3(0.78, 0.62, 0.44), stain * 0.55);
    wrap = 0.35;
#else
    across += side.y;
    float streak = noise2(vec2(along * 2.1, across * 46.0));
    float fibre = noise2(vec2(along * 9.0, across * 210.0));
    float crack = 1.0 - smoothstep(0.04, 0.16, noise2(vec2(along * 1.3 + 7.0, across * 74.0)));
    albedo *= (0.70 + 0.38 * streak + 0.20 * fibre) * (1.0 - 0.55 * crack);
    float bleached = max(n.y, 0.0) * smoothstep(0.30, 0.75, fbm2(vec2(along * 2.0, across * 9.0)));
    albedo = mix(albedo, vec3(dot(albedo, vec3(0.36, 0.48, 0.16))) * vec3(1.12, 1.04, 0.92), bleached * 0.45);
#endif
#endif

#ifdef FOLIAGE
    wrap = 0.45;
    translucency = 0.55;
#endif
#ifdef GRASS
    wrap = 0.40;
    translucency = 0.70 * tint.a;
#endif

    vec3 lit = daylight(albedo, n, toEye, wrap, translucency);
#ifdef LAMP
    vec3 toLamp = m_Lamp.xyz - vWorld;
    float far = length(toLamp);
    float reach = clamp(1.0 - far / m_Lamp.w, 0.0, 1.0);
    lit += albedo * m_LampColor.rgb * reach * reach * clamp((dot(n, toLamp / far) + 0.25) / 1.25, 0.0, 1.0);
#endif
#ifdef COIL_GLOW
    float r = distance(vWorld.xz, m_Glow.xy) / m_Glow.z;
    if (r < 2.2) {
        float ring = exp(-pow((r - 1.0) / 0.13, 2.0));
        float halo = exp(-pow((r - 1.0) / 0.42, 2.0));
        float disc = 1.0 - smoothstep(0.0, 1.0, r);
        float glow = m_Glow.w * (0.55 * ring + 0.26 * halo + 0.16 * disc);
        lit = mix(lit, m_GlowTint.rgb, glow * 0.65) + m_GlowTint.rgb * glow * 0.50; // part stain, part light: keeps its hue on pale grass
    }
#endif
    gl_FragColor = vec4(lit, 1.0);
}
