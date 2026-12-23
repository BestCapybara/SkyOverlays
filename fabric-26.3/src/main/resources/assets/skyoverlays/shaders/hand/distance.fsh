#version 330
#extension GL_ARB_separate_shader_objects : require

#define READ(s, uv) texture(s, uv)
// Depth runs from 1 at the camera to 0 far away.
#define IS_HAND(depth) (depth > 0.0 ? 1.0 : 0.0)

#include <skyoverlays:hand_params.glsl>
#include <skyoverlays:paint.glsl>
#include <skyoverlays:hand.glsl>

uniform sampler2D Source;

layout(location = 0) out vec4 fragColor;

void main() {
    vec2 uv = gl_FragCoord.xy / vec2(textureSize(Source, 0));
#ifdef ROWS
    uv = gl_FragCoord.xy * Scan.x / Screen.xy;
    fragColor = vec4(scanRow(Source, uv), 0.0, 1.0);
#else
    fragColor = vec4(scanColumn(Source, uv), 0.0, 1.0);
#endif
}
