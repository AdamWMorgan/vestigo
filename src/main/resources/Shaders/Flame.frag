#import "Common/ShaderLib/GLSLCompat.glsllib"
uniform float g_Time;
uniform float m_Past;
varying vec2 vCorner;
varying float vPhase;

void main() {
    float up = vCorner.y;
    float lick = 0.16 * sin(up * 9.0 - g_Time * 8.0 + vPhase) * up;
    float wide = 0.80 * sqrt(max(up + 0.04, 0.0)) * (1.0 - up);
    float body = 1.0 - smoothstep(0.0, wide * 1.9 + 0.02, abs(vCorner.x + lick));
    float heat = body * (1.0 - smoothstep(0.55, 1.0, up));
    vec3 col = mix(vec3(1.10, 0.26, 0.05), vec3(1.75, 1.10, 0.42), smoothstep(0.35, 0.95, heat));
    gl_FragColor = vec4(col, heat * 0.85 * smoothstep(0.55, 1.0, m_Past));
}
