#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Shaders/Daylight.glsllib"
uniform vec3 g_CameraPosition;
uniform float g_Time;
varying vec3 vWorld;
varying vec3 vFlow;
varying vec2 vStream;

float ripples(vec2 p, vec2 flow, float t) {
    return noise2(p * 1.7 - flow * t * 1.1) * 0.6
         + noise2(p * 4.3 - flow * t * 2.3 + 5.0) * 0.3
         + noise2(p * 9.0 - flow * t * 3.6 + 11.0) * 0.16;
}

void main() {
    vec2 flow = normalize(vFlow.xz + vec2(1e-5));
    float depth = vStream.y;
    float t = g_Time;
    vec2 p = vWorld.xz;

    float e = 0.06;
    float h = ripples(p, flow, t);
    float hx = ripples(p + vec2(e, 0.0), flow, t);
    float hz = ripples(p + vec2(0.0, e), flow, t);
    float chop = mix(0.075, 0.035, smoothstep(0.05, 0.5, depth)); // the ford chatters
    vec3 n = normalize(vec3((h - hx) * chop / e, 1.0, (h - hz) * chop / e));

    vec3 toEye = normalize(g_CameraPosition - vWorld);
    float fresnel = 0.04 + 0.96 * pow(1.0 - max(dot(n, toEye), 0.0), 5.0);
    vec3 bounce = reflect(-toEye, n);
    bounce.y = abs(bounce.y);
    vec3 mirror = skyGradient(bounce) * 0.92;

    vec3 bed = mix(vec3(0.30, 0.24, 0.12), vec3(0.045, 0.135, 0.115), smoothstep(0.02, 0.48, depth));
    vec3 body = bed * (m_SkyAmbient.rgb + m_SunColor.rgb * 0.40);
    vec3 col = mix(body, mirror, clamp(fresnel, 0.0, 0.9));

    float glint = pow(max(dot(bounce, m_SunDir), 0.0), 220.0);
    col += m_SunColor.rgb * glint * 2.2;

    float lace = noise2(vec2(vStream.x * 1.1 - t * 1.0, dot(p, vec2(flow.y, -flow.x)) * 3.2));
    float foam = smoothstep(0.60, 0.82, lace) * (1.0 - smoothstep(0.02, 0.22, depth));
    col = mix(col, vec3(1.0, 0.95, 0.84) * 0.95, foam * 0.55);

    float alpha = smoothstep(0.0, 0.05, depth) * mix(0.50, 0.92, smoothstep(0.04, 0.42, depth));
    gl_FragColor = vec4(col, clamp(max(alpha, fresnel * smoothstep(0.0, 0.04, depth)), 0.0, 1.0));
}
