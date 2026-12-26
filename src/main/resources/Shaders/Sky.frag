#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Shaders/Daylight.glsllib"
uniform float g_Time;
varying vec3 vDir;

void main() {
    vec3 dir = normalize(vDir);
    vec3 col = skyGradient(dir);
    float toSun = max(dot(dir, m_SunDir), 0.0);
    vec3 gold = vec3(1.30, 0.92, 0.50);

    if (dir.y > 0.0) {
        // Soft brushed clouds on a gently curved ceiling, drifting very slowly.
        vec2 p = dir.xz / (dir.y + 0.16) * 1.15 + vec2(g_Time * 0.0045, g_Time * 0.002);
        vec2 warp = vec2(noise2(p * 1.9), noise2(p * 1.9 + 9.0));
        float body = fbm2(p * vec2(0.85, 1.25) + warp * 0.55);
        float lit = fbm2((p + m_SunDir.xz * 0.14) * vec2(0.85, 1.25) + warp * 0.55);
        float cover = smoothstep(0.50, 0.74, body) * smoothstep(0.015, 0.16, dir.y);
        float edge = clamp((body - lit) * 3.2 + 0.55, 0.0, 1.0);
        vec3 shade = mix(vec3(0.56, 0.58, 0.68), hazeTint(dir), 0.35);
        vec3 bright = mix(vec3(1.10, 1.02, 0.90), gold * 1.25, pow(toSun, 3.0));
        col = mix(col, mix(shade, bright, edge), cover * 0.86 * (1.0 - 0.85 * m_Past));
    } else {
        // Below the horizon only the reflection probe ever looks: warm grass bounce.
        col = mix(hazeTint(dir), vec3(0.16, 0.19, 0.08), smoothstep(0.0, 0.18, -dir.y));
    }

    float veil = 1.0 - 0.75 * m_Past;
    col += gold * (pow(toSun, 9.0) * 0.22 + pow(toSun, 90.0) * 0.55) * veil;
    col += vec3(6.0, 4.6, 2.8) * smoothstep(0.99925, 0.99965, toSun) * veil * veil;
    gl_FragColor = vec4(col, 1.0);
}
