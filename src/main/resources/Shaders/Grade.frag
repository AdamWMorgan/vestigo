#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Common/ShaderLib/MultiSample.glsllib"
uniform COLORTEXTURE m_Texture;
uniform float m_Colour; // saturation
uniform float m_Past;
varying vec2 texCoord;

void main() {
    vec3 c = getColor(m_Texture, texCoord).rgb;
    c = 1.0 - exp(-c * 1.22);                                  // soft filmic shoulder
    float l = dot(c, vec3(0.2126, 0.7152, 0.0722));
    c = max(mix(vec3(l), c, m_Colour), 0.0);                   // storybook saturation
    c = mix(c, c * 0.90 + 0.065, m_Past);                      // memory has no true black
    c = mix(c * vec3(0.97, 0.99, 1.05), c * vec3(1.05, 1.0, 0.92), smoothstep(0.03, 0.55, l));
    vec2 v = texCoord - 0.5;
    float edge = smoothstep(0.28, 0.86, dot(v, v) * 1.7);
    c = mix(c, c * vec3(0.52, 0.42, 0.34), edge * 0.75);       // warm umber vignette
    gl_FragColor = vec4(c, 1.0);
}
