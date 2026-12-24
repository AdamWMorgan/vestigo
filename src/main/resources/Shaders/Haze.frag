#import "Common/ShaderLib/GLSLCompat.glsllib"
#import "Common/ShaderLib/MultiSample.glsllib"
#import "Shaders/Daylight.glsllib"

uniform COLORTEXTURE m_Texture;
uniform DEPTHTEXTURE m_DepthTexture;
uniform mat4 m_ViewProjectionInverse;
uniform vec3 m_Eye;
uniform float m_Density;
varying vec2 texCoord;

vec3 worldAt(float depth) {
    vec4 p = m_ViewProjectionInverse * (vec4(texCoord, depth, 1.0) * 2.0 - 1.0);
    return p.xyz / p.w;
}

float hazeAt(float depth) {
    if (depth >= 1.0) {
        return 0.0; // the sky already carries its own haze
    }
    vec3 p = worldAt(depth);
    float dist = distance(p, m_Eye);
    float air = 1.0 - exp(-pow(dist * m_Density, 1.35));
    float mist = exp(-max(p.y, 0.0) * 0.75) * (1.0 - exp(-dist * 0.016)) * 0.42;
    return clamp(1.0 - (1.0 - air) * (1.0 - mist), 0.0, 0.97);
}

void main() {
    vec4 col = getColor(m_Texture, texCoord);
    float haze = 0.0;
#ifdef RESOLVE_DEPTH_MS
    for (int i = 0; i < m_NumSamplesDepth; i++) {
        haze += hazeAt(fetchTextureSample(m_DepthTexture, texCoord, i).r);
    }
    haze /= float(m_NumSamplesDepth);
#else
    haze = hazeAt(getDepth(m_DepthTexture, texCoord).r);
#endif
    vec3 dir = normalize(worldAt(0.9) - m_Eye);
    gl_FragColor = vec4(mix(col.rgb, hazeTint(dir), haze), col.a);
}
