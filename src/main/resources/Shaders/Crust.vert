#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Shaders/Dirt.glsllib"

uniform mat4 g_WorldMatrix;
uniform mat4 g_ViewProjectionMatrix;
uniform float m_Thickness;

attribute vec3 inPosition;
attribute vec3 inNormal;

varying vec3 vWorld;
varying vec3 vNormal;
varying vec3 vPlace; // on the bare find, before the soil swells it

void main() {
    vPlace = inPosition;
    float left = smoothstep(0.35, 1.0, soil(inPosition));
    float depth = m_Thickness * (0.10 + left * (0.35 + 1.0 * relief(inPosition)));
    vec4 world = g_WorldMatrix * vec4(inPosition + inNormal * depth, 1.0);
    vWorld = world.xyz;
    vNormal = mat3(g_WorldMatrix) * inNormal;
    gl_Position = g_ViewProjectionMatrix * world;
}
