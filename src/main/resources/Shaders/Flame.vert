#import "Common/ShaderLib/GLSLCompat.glsllib"
uniform mat4 g_WorldMatrix;
uniform mat4 g_ViewMatrix;
uniform mat4 g_ViewProjectionMatrix;
uniform float g_Time;
attribute vec3 inPosition; // foot of this leaf of flame
attribute vec4 inColor;    // red: its height, green: its phase
attribute vec2 inTexCoord; // corner: -1..1 across, 0..1 up
varying vec2 vCorner;
varying float vPhase;

void main() {
    vec4 foot = g_WorldMatrix * vec4(inPosition, 1.0);
    vec3 side = normalize(vec3(g_ViewMatrix[0][0], 0.0, g_ViewMatrix[2][0]));
    vPhase = inColor.g * 6.283 + foot.x * 3.1 + foot.z * 2.3;
    float tall = inColor.r * (0.80 + 0.22 * sin(g_Time * 5.3 + vPhase) + 0.12 * sin(g_Time * 11.7 + vPhase * 2.0));
    float sway = 0.07 * inTexCoord.y * sin(g_Time * 4.1 + vPhase * 1.7);
    foot.xyz += side * (inTexCoord.x * inColor.r * 0.34 + sway);
    foot.y += inTexCoord.y * tall;
    vCorner = inTexCoord;
    gl_Position = g_ViewProjectionMatrix * foot;
}
