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

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    sphericalVertexDistance = fog_spherical_distance(Position);
    cylindricalVertexDistance = fog_cylindrical_distance(Position);

    // PlayerPaint.settings: how much texture detail, the pattern's size, and two switches.
    settings = Color;
    float glow = mod(floor(Color.b * 3.0 + 0.5), 2.0);
    vec3 shade = minecraft_mix_light(Light0_Direction, Light1_Direction, Normal, vec4(1.0)).rgb;
    light = mix(shade * sample_lightmap(Sampler2, UV2).rgb, mix(shade, vec3(1.0), 0.6), glow);
    overlayColor = texelFetch(Sampler1, UV1, 0);
    texCoord0 = UV0;
}
