#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Shaders/Daylight.glsllib"
#import "Shaders/Dirt.glsllib"

uniform vec3 g_CameraPosition;
uniform mat4 g_WorldMatrix;
uniform float m_Glint;
#ifdef LAMP
uniform vec4 m_Lamp;
uniform vec4 m_LampColor;
#endif

varying vec3 vWorld;
varying vec3 vNormal;
varying vec3 vPlace;

void main() {
    float left = soil(vPlace);
    float crumbs = noise3(vPlace * 46.0);
    float edge = left + (crumbs - 0.5) * 0.30 * (1.0 - left);
    float glint = noise3(vPlace * 7.0 + 19.0); // here and there the metal already winks through
    if (edge < 0.5 || glint > m_Glint) {
        discard;
    }

    vec3 n = normalize(vNormal);
    if (!gl_FrontFacing) {
        n = -n;
    }
    // Bend the normal by the slope of the relief so the soil looks thick and crumbly.
    float e = 0.010;
    float here = relief(vPlace);
    vec3 slope = vec3(relief(vPlace + vec3(e, 0.0, 0.0)), relief(vPlace + vec3(0.0, e, 0.0)),
            relief(vPlace + vec3(0.0, 0.0, e))) - here;
    slope = normalize(mat3(g_WorldMatrix) * vec3(1.0, 0.0, 0.0)) * slope.x
          + normalize(mat3(g_WorldMatrix) * vec3(0.0, 1.0, 0.0)) * slope.y
          + normalize(mat3(g_WorldMatrix) * vec3(0.0, 0.0, 1.0)) * slope.z;
    slope -= n * dot(slope, n);
    n = normalize(n - slope * 5.5);

    vec3 wet = vec3(0.085, 0.045, 0.022);
    vec3 clay = vec3(0.240, 0.140, 0.070);
    vec3 dry = vec3(0.400, 0.290, 0.175);
    vec3 albedo = mix(wet, clay, smoothstep(0.24, 0.58, here));
    albedo = mix(albedo, dry, smoothstep(0.55, 0.80, here) * 0.55);
    albedo = mix(dry * 0.85, albedo, smoothstep(0.50, 0.95, left)); // brushed soil dries to dust before it lets go
    albedo *= 0.80 + 0.40 * crumbs;
    albedo *= 0.55 + 0.45 * smoothstep(0.50, 0.62, edge); // dark lip where it breaks away

    vec3 toEye = normalize(g_CameraPosition - vWorld);
    vec3 lit = daylight(albedo, n, toEye, 0.12, 0.0);
#ifdef LAMP
    vec3 toLamp = m_Lamp.xyz - vWorld;
    float far = length(toLamp);
    float reach = clamp(1.0 - far / m_Lamp.w, 0.0, 1.0);
    lit += albedo * m_LampColor.rgb * reach * reach * clamp((dot(n, toLamp / far) + 0.15) / 1.15, 0.0, 1.0);
#endif
    gl_FragColor = vec4(lit, 1.0);
}
