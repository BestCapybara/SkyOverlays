// Must match SkyConfig.params (std140).
layout(std140) uniform SkyOverlay {
    vec4 Timing;      // animated time, wall-clock time, pattern scale, opacity
    vec4 Look;        // brightness, star amount, meteor amount, 1 = glow (additive) / 0 = cover
    vec4 Target;      // 1/width, 1/height, width, height of the image being drawn
    vec4 Haze;        // fog color, how strongly it covers the horizon
    vec4 Edge;        // corner radius of a preview, position of the image on the screen (1.8.9 only)
    vec4 ColorDeep;
    vec4 ColorMid;
    vec4 ColorLight;
    vec4 ColorAccent;
};
