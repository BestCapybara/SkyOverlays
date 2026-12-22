#version 330
#extension GL_ARB_separate_shader_objects : require

#include <skyoverlays:params.glsl>
#include <skyoverlays:hash.glsl>
#include <skyoverlays:noise.glsl>
#include <skyoverlays:skies.glsl>

layout(location = 0) in vec3 viewDir;
layout(location = 0) out vec4 fragColor;

void main() {
    vec4 color = sky(normalize(viewDir), Timing.x, Timing.z);
    fragColor = vec4(max(color.rgb, 0.0), clamp(color.a, 0.0, 1.0));
}
