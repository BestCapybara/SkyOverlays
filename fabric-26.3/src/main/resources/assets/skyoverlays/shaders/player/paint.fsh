#version 330
#extension GL_ARB_separate_shader_objects : require

#include <minecraft:globals.glsl>
#include <minecraft:fog.glsl>
#include <minecraft:dynamictransforms.glsl>
#include <skyoverlays:paint.glsl>

uniform sampler2D Sampler0;
uniform sampler2D SkyPicture;

layout(location = 0) in float sphericalVertexDistance;
layout(location = 1) in float cylindricalVertexDistance;
layout(location = 2) in vec4 settings;
layout(location = 3) in vec3 light;
layout(location = 4) in vec4 overlayColor;
layout(location = 5) in vec2 texCoord0;
layout(location = 6) noperspective in vec2 onBody;

layout(location = 0) out vec4 fragColor;

void main() {
    vec4 own = texture(Sampler0, texCoord0);
    if (own.a < 0.1) {
        discard;
    }
    float scale = settings.g;
    vec2 at = settings.b > 0.5 ? fromScreen(gl_FragCoord.xy, ScreenSize, scale) : fromBody(onBody, scale);
    vec3 color = withDetail(texture(SkyPicture, at).rgb, own.rgb, settings.r) * light;
    color = mix(overlayColor.rgb, color, overlayColor.a);
    fragColor = apply_fog(vec4(color, 1.0) * ColorModulator, sphericalVertexDistance, cylindricalVertexDistance,
        FogEnvironmentalStart, FogEnvironmentalEnd, FogRenderDistanceStart, FogRenderDistanceEnd, FogColor);
}
