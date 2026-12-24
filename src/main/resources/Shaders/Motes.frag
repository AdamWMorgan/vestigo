#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Shaders/Daylight.glsllib"
uniform vec3 g_CameraPosition;
varying vec2 vCorner;
varying vec3 vWorld;
varying float vGlow;

void main() {
    float soft = smoothstep(1.0, 0.0, length(vCorner));
    vec3 look = normalize(vWorld - g_CameraPosition);
    float towardsSun = 0.35 + 1.3 * pow(max(dot(look, m_SunDir), 0.0), 2.0);
    gl_FragColor = vec4(vec3(1.25, 0.98, 0.58) * towardsSun, soft * vGlow * 0.75);
}
