#import "Common/ShaderLib/GLSLCompat.glsllib"
uniform mat4 g_WorldMatrix;
uniform mat4 g_ViewProjectionMatrix;
attribute vec3 inPosition;
attribute vec3 inNormal;   // unit flow direction, not a surface normal
attribute vec2 inTexCoord; // x = metres downstream, y = water depth
varying vec3 vWorld;
varying vec3 vFlow;
varying vec2 vStream;

void main() {
    vec4 world = g_WorldMatrix * vec4(inPosition, 1.0);
    vWorld = world.xyz;
    vFlow = inNormal;
    vStream = inTexCoord;
    gl_Position = g_ViewProjectionMatrix * world;
}
