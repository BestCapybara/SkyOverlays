#version 330
#extension GL_ARB_separate_shader_objects : require

#define READ(s, uv) texture(s, uv)
#define IS_HAND(depth) (depth > 0.0 ? 1.0 : 0.0)

#include <skyoverlays:hand_params.glsl>
#include <skyoverlays:paint.glsl>
#include <skyoverlays:hand.glsl>

uniform sampler2D Scene;
uniform sampler2D Hand;
uniform sampler2D HandDepth;
uniform sampler2D Field;
uniform sampler2D SkyPicture;

layout(location = 0) out vec4 fragColor;

void main() {
    ivec2 pixel = ivec2(gl_FragCoord.xy);
    vec2 field = Extra.x > 0.0 ? texture(Field, gl_FragCoord.xy / (Scan.x * vec2(textureSize(Field, 0)))).rg : vec2(FAR);
    float hand = IS_HAND(texelFetch(HandDepth, pixel, 0).r);
    fragColor = vec4(paintHand(gl_FragCoord.xy, hand, texelFetch(Scene, pixel, 0).rgb, texelFetch(Hand, pixel, 0).rgb, field, SkyPicture), 1.0);
}
