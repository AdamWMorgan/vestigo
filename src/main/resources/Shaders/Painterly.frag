#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Shaders/Daylight.glsllib"

uniform vec3 g_CameraPosition;

#ifdef TERRAIN
uniform sampler2D m_DigMap;
uniform vec4 m_DigBounds;
#endif

varying vec3 vWorld;
varying vec3 vNormal;
varying vec4 vColor;

void main() {
    vec3 n = normalize(vNormal);
    vec3 toEye = normalize(g_CameraPosition - vWorld);
    vec4 tint = clamp(vColor, 0.0, 1.0); // MSAA can extrapolate past 0, and pow() of that is NaN
    vec3 albedo = pow(tint.rgb, vec3(2.2)); // vertex tints are authored in sRGB
    float wrap = 0.18;
    float translucency = 0.0;

#ifdef TERRAIN
    float dig = texture2D(m_DigMap, (vWorld.xz - m_DigBounds.xy) * m_DigBounds.zw).r;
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
    mud = mix(mud, vec3(0.42, 0.37, 0.29), smoothstep(0.86, 0.93, noise2(p * 13.7)) * 0.55);
    float bare = smoothstep(0.38, 0.62, tint.a + (broad - 0.5) * 0.55 + (fine - 0.5) * 0.30);
    bare = max(bare, smoothstep(0.10, 0.34, dig + (fine - 0.5) * 0.14));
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

#ifdef FOLIAGE
    wrap = 0.45;
    translucency = 0.55;
#endif
#ifdef GRASS
    wrap = 0.40;
    translucency = 0.70 * tint.a;
#endif

    gl_FragColor = vec4(daylight(albedo, n, toEye, wrap, translucency), 1.0);
}
