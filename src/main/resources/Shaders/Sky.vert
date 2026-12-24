#import "Common/ShaderLib/GLSLCompat.glsllib"
uniform mat4 g_ViewMatrix;
uniform mat4 g_ProjectionMatrix;
attribute vec3 inPosition;
varying vec3 vDir;

void main() {
    vDir = inPosition;
    vec4 view = vec4((g_ViewMatrix * vec4(inPosition, 0.0)).xyz, 1.0);
    gl_Position = (g_ProjectionMatrix * view).xyww; // always on the far plane
}
