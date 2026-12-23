#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:light.glsl>
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <minecraft:projection.glsl>
#include <minecraft:sample_lightmap.glsl>

layout(location = 0) in vec3 Position;
layout(location = 1) in vec4 Color;
layout(location = 2) in vec2 UV0;
layout(location = 3) in ivec2 UV1;
layout(location = 4) in ivec2 UV2;
layout(location = 5) in vec3 Normal;

uniform sampler2D Sampler1;
uniform sampler2D Sampler2;

layout(location = 0) out float sphericalVertexDistance;
layout(location = 1) out float cylindricalVertexDistance;
layout(location = 2) out vec4 settings;
layout(location = 3) out vec3 light;
layout(location = 4) out vec4 overlayColor;
layout(location = 5) out vec2 texCoord0;
// Straight across the screen, so that parts at different distances still fit together.
layout(location = 6) noperspective out vec2 onBody;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);

    // BodyMapping: the way from the chest to here, and PlayerPaint.settings in the first two colors.
    ivec4 bytes = ivec4(Color * 255.0 + 0.5);
    ivec3 steps = (ivec3(UV1, (bytes.g << 8) | bytes.b) << 16) >> 16;
    vec3 fromChest = vec3(steps) / 1024.0;
    int packed = (bytes.a << 8) | bytes.r;
    settings = vec4(float(packed >> 11) / 31.0, float((packed >> 4) & 127) / 127.0 * 3.0, float((packed >> 1) & 1), 0.0);
    float glow = float(packed & 1);

    vec4 away = ProjMat * ModelViewMat * vec4(fromChest, 0.0);
    vec2 zoom = abs(vec2(ProjMat[0][0], ProjMat[1][1]));
    if (ProjMat[3][3] > 0.5) {
        onBody = away.xy / zoom;
    } else {
        vec4 chest = gl_Position - away;
        onBody = (gl_Position.xy / gl_Position.w - chest.xy / chest.w) * chest.w / zoom;
    }

    vec3 shade = minecraft_mix_light(Light0_Direction, Light1_Direction, Normal, vec4(1.0)).rgb;
    light = mix(shade * sample_lightmap(Sampler2, UV2).rgb, mix(shade, vec3(1.0), 0.6), glow);
    overlayColor = texelFetch(Sampler1, ivec2(0, (packed & 4) != 0 ? 3 : 10), 0);
    texCoord0 = UV0;
}
