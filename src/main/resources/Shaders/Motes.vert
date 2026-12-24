#import "Common/ShaderLib/GLSLCompat.glsllib"
uniform mat4 g_ViewMatrix;
uniform mat4 g_ViewProjectionMatrix;
uniform vec3 g_CameraPosition;
uniform float g_Time;
attribute vec3 inPosition; // random home inside a unit box
attribute vec2 inTexCoord; // billboard corner
varying vec2 vCorner;
varying vec3 vWorld;
varying float vGlow;

const vec3 BOX = vec3(22.0, 7.0, 22.0);

void main() {
    float seed = inPosition.x * 17.0 + inPosition.z * 31.0;
    vec3 home = inPosition * BOX;
    home += g_Time * vec3(0.32, 0.035, 0.18);
    home += vec3(sin(g_Time * 0.7 + seed), 0.7 * sin(g_Time * 0.9 + seed * 1.7), cos(g_Time * 0.6 + seed)) * 0.35;
    // Wrap the drifting cloud around the viewer so a few hundred motes fill the whole valley.
    vec3 rel = mod(home - g_CameraPosition, BOX) - BOX * 0.5;
    float far = length(rel);

    vec3 right = vec3(g_ViewMatrix[0][0], g_ViewMatrix[1][0], g_ViewMatrix[2][0]);
    vec3 up = vec3(g_ViewMatrix[0][1], g_ViewMatrix[1][1], g_ViewMatrix[2][1]);
    vec2 c = inTexCoord * 2.0 - 1.0;
    float size = 0.011 + 0.013 * fract(seed);
    vWorld = g_CameraPosition + rel + (right * c.x + up * c.y) * size;
    vCorner = c;
    vGlow = smoothstep(0.7, 2.2, far) * (1.0 - smoothstep(7.0, 11.0, far))
          * (0.55 + 0.45 * sin(g_Time * 1.3 + seed * 3.0));
    gl_Position = g_ViewProjectionMatrix * vec4(vWorld, 1.0);
}
