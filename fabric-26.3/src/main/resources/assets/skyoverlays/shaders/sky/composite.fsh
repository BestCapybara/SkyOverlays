#version 330
#extension GL_ARB_separate_shader_objects : require

#include <skyoverlays:params.glsl>
#include <skyoverlays:hash.glsl>
#include <skyoverlays:noise.glsl>
#include <skyoverlays:night.glsl>

uniform sampler2D BaseSampler;

layout(location = 0) in vec3 viewDir;
layout(location = 0) out vec4 fragColor;

void main() {
    vec3 d = normalize(viewDir);
    float pixel = max(length(fwidth(d)) * 0.7, 0.0002);
    vec3 color = finish(d, texture(BaseSampler, gl_FragCoord.xy * Target.xy), pixel);
#ifdef PREVIEW
    fragColor = vec4(color, corners(gl_FragCoord.xy));
#else
    float opacity = Timing.w;
    fragColor = vec4(color * opacity, opacity * (1.0 - Look.w));
#endif
}
