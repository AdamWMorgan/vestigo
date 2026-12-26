#import "Common/ShaderLib/GLSLCompat.glsllib"

uniform mat4 g_WorldMatrix;
uniform mat4 g_ViewProjectionMatrix;
uniform vec3 g_CameraPosition;
uniform float g_Time;

attribute vec3 inPosition;
attribute vec4 inColor;
#ifndef GRASS
attribute vec3 inNormal;
#endif
#if defined(GRASS) || defined(FOLIAGE)
attribute vec2 inTexCoord; // x = height above root / sway weight, y = random phase
#endif

#ifdef GRASS
uniform sampler2D m_DigMap;
uniform vec4 m_DigBounds;
uniform vec3 m_Push;       // the detector coil parts the grass around it
#endif

varying vec3 vWorld;
varying vec3 vNormal;
varying vec4 vColor;

void main() {
    vec4 world = g_WorldMatrix * vec4(inPosition, 1.0);
    vColor = inColor;

#ifdef GRASS
    float h = inTexCoord.x;
    float phase = inTexCoord.y;

    float gust = sin(dot(world.xz, vec2(0.13, 0.09)) + g_Time * 1.25)
               + 0.5 * sin(dot(world.xz, vec2(-0.21, 0.31)) + g_Time * 2.1);
    float bend = h * h * 0.55 + h * 0.05;
    world.xz += vec2(0.8, 0.45) * bend * (0.35 + 0.42 * gust);
    world.xz += vec2(0.3, -0.5) * bend * 0.35 * sin(g_Time * 3.7 + phase * 6.283);

    vec2 away = world.xz - m_Push.xz;
    float d = length(away);
    float press = 1.0 - smoothstep(0.16, 0.62, d);
    world.xz += (away / max(d, 0.02)) * press * h * 0.7;
    world.y -= h * press * 0.72;

    float dist = distance(world.xz, g_CameraPosition.xz);
    float gone = smoothstep(44.0, 62.0, dist + phase * 8.0);
    vec4 spade = texture2D(m_DigMap, (world.xz - m_DigBounds.xy) * m_DigBounds.zw);
    float cut = smoothstep(0.04, 0.22, spade.r);
    float patted = smoothstep(0.30, 0.56, spade.a); // replaced turf: short, flattened, recovering
    world.y -= h * patted * (0.48 + 0.30 * phase);
    world.y -= h * 0.42 * smoothstep(0.012, 0.028, spade.r); // over an old trench it never grows so tall
    world.y -= h * 1.05 * max(gone, cut) + 1.6 * cut; // dug turf vanishes well below the floor of a crater, or of a trench

    vNormal = normalize(vec3(0.35 * sin(phase * 40.0), 1.0, 0.35 * cos(phase * 40.0)));
#else
    vNormal = mat3(g_WorldMatrix) * inNormal;
#endif

#ifdef FOLIAGE
    float sway = sin(g_Time * 1.1 + world.x * 0.35 + world.z * 0.27);
    float flutter = sin(g_Time * 3.9 + inTexCoord.y * 6.283);
    world.xyz += inTexCoord.x * vec3(0.10 * sway + 0.022 * flutter, 0.018 * flutter, 0.06 * sway);
#endif

    vWorld = world.xyz;
    gl_Position = g_ViewProjectionMatrix * world;
}
